create or replace function public.enforce_group_membership_limit()
returns trigger
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare
  target_chat_type text;
  current_group_count integer;
begin
  if tg_op = 'UPDATE'
     and new.user_id = old.user_id
     and new.chat_id = old.chat_id then
    return new;
  end if;

  select c.chat_type
    into target_chat_type
    from public.chats c
   where c.id = new.chat_id;

  if target_chat_type is distinct from 'group' then
    return new;
  end if;

  perform pg_advisory_xact_lock(hashtextextended(new.user_id::text, 0));

  select count(*)
    into current_group_count
    from public.chat_members cm
    join public.chats c on c.id = cm.chat_id
   where cm.user_id = new.user_id
     and c.chat_type = 'group'
     and (tg_op <> 'UPDATE' or (cm.chat_id <> old.chat_id or cm.user_id <> old.user_id));

  if current_group_count >= 150 then
    raise exception 'GROUP_MEMBERSHIP_LIMIT: هر کاربر حداکثر می‌تواند عضو ۱۵۰ گروه باشد.'
      using errcode = '23514';
  end if;

  return new;
end;
$$;

drop trigger if exists enforce_group_membership_limit on public.chat_members;

create trigger enforce_group_membership_limit
before insert or update of chat_id, user_id
on public.chat_members
for each row
execute function public.enforce_group_membership_limit();
