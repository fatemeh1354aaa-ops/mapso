create or replace function public.create_public_group(p_title text)
returns table(id uuid, title text, chat_type text)
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_uid uuid := auth.uid();
  v_chat_id uuid;
  v_title text := btrim(coalesce(p_title, ''));
begin
  if v_uid is null then
    raise exception 'احراز هویت لازم است';
  end if;
  if char_length(v_title) not between 2 and 60 then
    raise exception 'نام گروه باید بین ۲ تا ۶۰ نویسه باشد';
  end if;

  insert into public.chats(chat_type, created_by, title, visibility)
  values ('group', v_uid, v_title, 'public')
  returning chats.id into v_chat_id;

  insert into public.chat_members(chat_id, user_id, role)
  values (v_chat_id, v_uid, 'owner');

  return query select c.id, c.title, c.chat_type
    from public.chats c where c.id = v_chat_id;
end;
$function$;

revoke all on function public.create_public_group(text) from public;
grant execute on function public.create_public_group(text) to authenticated;
