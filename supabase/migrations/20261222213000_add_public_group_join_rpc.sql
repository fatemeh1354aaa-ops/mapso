create or replace function public.join_public_group(p_chat_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := auth.uid();
begin
  if v_uid is null then
    raise exception 'احراز هویت لازم است';
  end if;
  if not exists (
    select 1 from public.chats c
    where c.id = p_chat_id
      and c.chat_type = 'group'
      and c.visibility = 'public'
  ) then
    raise exception 'این گروه عمومی نیست یا وجود ندارد';
  end if;
  insert into public.chat_members(chat_id,user_id,role)
  values (p_chat_id,v_uid,'member')
  on conflict (chat_id,user_id) do nothing;
end;
$$;

revoke all on function public.join_public_group(uuid) from public, anon;
grant execute on function public.join_public_group(uuid) to authenticated;
