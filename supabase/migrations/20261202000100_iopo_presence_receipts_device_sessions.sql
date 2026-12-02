-- IOPO: online status, read receipts, and protected device sessions
alter table public.device_sessions
  add column if not exists is_active boolean not null default true;

-- Preserve the earliest registered device as the account's primary device.
with users_without_primary as (
  select distinct user_id from public.device_sessions where is_primary = false
  except
  select distinct user_id from public.device_sessions where is_primary = true
), earliest_device as (
  select d.device_id,
         row_number() over (partition by d.user_id order by d.created_at, d.device_id) as rn
    from public.device_sessions d
    join users_without_primary u on u.user_id = d.user_id
)
update public.device_sessions d
   set is_primary = true
  from earliest_device e
 where d.device_id = e.device_id and e.rn = 1;

create unique index if not exists device_sessions_single_primary_per_user_idx
  on public.device_sessions(user_id) where is_primary = true;

-- Privileged implementation stays in the non-exposed private schema.
create or replace function private._register_iopo_device(p_device_id uuid, p_device_name text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_uid uuid := auth.uid();
  v_is_primary boolean;
begin
  if v_uid is null then raise exception 'احراز هویت لازم است'; end if;
  if p_device_id is null then raise exception 'شناسه دستگاه معتبر نیست'; end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(v_uid::text, 0));
  insert into public.device_sessions(device_id,user_id,device_name,is_primary,is_active,last_seen_at)
  values (
    p_device_id, v_uid,
    pg_catalog.left(pg_catalog.coalesce(p_device_name,'Android'),100),
    not exists(select 1 from public.device_sessions d where d.user_id=v_uid and d.is_primary=true),
    true, pg_catalog.now()
  )
  on conflict(device_id) do update
    set device_name=excluded.device_name,
        last_seen_at=pg_catalog.now(),
        is_active=true
    where public.device_sessions.user_id=v_uid
      and public.device_sessions.revoked_at is null
  returning is_primary into v_is_primary;
  if not found then
    return pg_catalog.jsonb_build_object('allowed',false,'reason','revoked','is_primary',false);
  end if;
  return pg_catalog.jsonb_build_object('allowed',true,'is_primary',v_is_primary);
end;
$$;

create or replace function private._touch_iopo_device(p_device_id uuid)
returns boolean language plpgsql security definer set search_path = ''
as $$
declare v_uid uuid := auth.uid();
begin
  if v_uid is null then return false; end if;
  update public.device_sessions
     set last_seen_at=pg_catalog.now(), is_active=true
   where device_id=p_device_id and user_id=v_uid and revoked_at is null;
  return found;
end;
$$;

create or replace function private._logout_iopo_device(p_device_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
declare v_uid uuid := auth.uid();
begin
  if v_uid is null then raise exception 'احراز هویت لازم است'; end if;
  update public.device_sessions
     set is_active=false, last_seen_at=pg_catalog.now()
   where device_id=p_device_id and user_id=v_uid and revoked_at is null;
end;
$$;

create or replace function private._revoke_iopo_device(p_current_device uuid, p_target_device uuid)
returns boolean language plpgsql security definer set search_path = ''
as $$
declare
  v_uid uuid := auth.uid();
  v_current public.device_sessions%rowtype;
  v_target public.device_sessions%rowtype;
begin
  if v_uid is null then raise exception 'احراز هویت لازم است'; end if;
  if p_current_device=p_target_device then raise exception 'نمی‌توانی همین دستگاه را خارج کنی'; end if;
  select * into v_current
    from public.device_sessions
   where device_id=p_current_device and user_id=v_uid and revoked_at is null
   for update;
  if not found or not v_current.is_active then raise exception 'نشست این دستگاه فعال نیست'; end if;
  if not v_current.is_primary
     and v_current.created_at > pg_catalog.now()-interval '10 days' then
    raise exception 'این دستگاه باید ۱۰ روز از زمان ورودش گذشته باشد';
  end if;
  select * into v_target
    from public.device_sessions
   where device_id=p_target_device and user_id=v_uid and revoked_at is null and is_active=true
   for update;
  if not found then raise exception 'دستگاه موردنظر فعال نیست'; end if;
  if v_target.is_primary then raise exception 'دستگاه اصلی حساب قابل خارج‌کردن نیست'; end if;
  update public.device_sessions
     set revoked_at=pg_catalog.now(), is_active=false, last_seen_at=pg_catalog.now()
   where device_id=p_target_device and user_id=v_uid;
  return true;
end;
$$;

grant usage on schema private to authenticated;
revoke all on function private._register_iopo_device(uuid,text) from public, anon;
revoke all on function private._touch_iopo_device(uuid) from public, anon;
revoke all on function private._logout_iopo_device(uuid) from public, anon;
revoke all on function private._revoke_iopo_device(uuid,uuid) from public, anon;
grant execute on function private._register_iopo_device(uuid,text) to authenticated;
grant execute on function private._touch_iopo_device(uuid) to authenticated;
grant execute on function private._logout_iopo_device(uuid) to authenticated;
grant execute on function private._revoke_iopo_device(uuid,uuid) to authenticated;

-- Public RPC wrappers are SECURITY INVOKER; their guarded implementation is private.
create or replace function public.register_iopo_device(p_device_id uuid, p_device_name text)
returns jsonb language sql security invoker set search_path = ''
as $$ select private._register_iopo_device(p_device_id,p_device_name); $$;

create or replace function public.touch_iopo_device(p_device_id uuid)
returns boolean language sql security invoker set search_path = ''
as $$ select private._touch_iopo_device(p_device_id); $$;

create or replace function public.logout_iopo_device(p_device_id uuid)
returns void language sql security invoker set search_path = ''
as $$ select private._logout_iopo_device(p_device_id); $$;

create or replace function public.revoke_iopo_device(p_current_device uuid, p_target_device uuid)
returns boolean language sql security invoker set search_path = ''
as $$ select private._revoke_iopo_device(p_current_device,p_target_device); $$;

revoke all on function public.register_iopo_device(uuid,text) from public, anon;
revoke all on function public.touch_iopo_device(uuid) from public, anon;
revoke all on function public.logout_iopo_device(uuid) from public, anon;
revoke all on function public.revoke_iopo_device(uuid,uuid) from public, anon;
grant execute on function public.register_iopo_device(uuid,text) to authenticated;
grant execute on function public.touch_iopo_device(uuid) to authenticated;
grant execute on function public.logout_iopo_device(uuid) to authenticated;
grant execute on function public.revoke_iopo_device(uuid,uuid) to authenticated;
