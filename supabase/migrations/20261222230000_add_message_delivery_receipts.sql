-- Telegram-style delivery receipts for direct chats.
alter table public.messages
  add column if not exists delivered_at timestamptz;

create index if not exists messages_chat_delivered_idx
  on public.messages(chat_id, delivered_at)
  where delivered_at is null;

create or replace function public.mark_chat_delivered(p_chat_id uuid)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := auth.uid();
  v_count integer := 0;
begin
  if v_uid is null then
    raise exception 'احراز هویت لازم است';
  end if;

  if not exists (
    select 1
      from public.chat_members cm
     where cm.chat_id = p_chat_id
       and cm.user_id = v_uid
  ) then
    raise exception 'عضویت در گفتگو لازم است';
  end if;

  update public.messages m
     set delivered_at = pg_catalog.now()
   where m.chat_id = p_chat_id
     and m.sender_id <> v_uid
     and m.delivered_at is null;

  get diagnostics v_count = row_count;
  return v_count;
end;
$$;

revoke all on function public.mark_chat_delivered(uuid) from public, anon;
grant execute on function public.mark_chat_delivered(uuid) to authenticated;
