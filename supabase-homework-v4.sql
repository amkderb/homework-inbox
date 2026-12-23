-- Homework Inbox 2.2 - shared homework list with a personal checklist per phone.
-- Run once in the Supabase project (westconnect: wwomsattpwhyddvweutj) SQL editor.
-- homework_tasks stays the shared list (sync_key = ace-homework); each phone's
-- ticked / not-ticked state lives in homework_done under its own user_key.
-- Ace's key is 'ace' and keeps using homework_tasks.done; other keys
-- (yumna, talya, hala, ...) start empty and only read and write their own rows.

create table if not exists public.homework_done (
  task_id uuid not null,
  user_key text not null,
  done boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (task_id, user_key)
);

create index if not exists homework_done_user_key_idx on public.homework_done (user_key);

alter table public.homework_done enable row level security;

drop policy if exists homework_done_select on public.homework_done;
create policy homework_done_select on public.homework_done
  for select to anon, authenticated
  using (char_length(user_key) >= 2);

drop policy if exists homework_done_insert on public.homework_done;
create policy homework_done_insert on public.homework_done
  for insert to anon, authenticated
  with check (char_length(user_key) >= 2);

drop policy if exists homework_done_update on public.homework_done;
create policy homework_done_update on public.homework_done
  for update to anon, authenticated
  using (char_length(user_key) >= 2)
  with check (char_length(user_key) >= 2);

drop policy if exists homework_done_delete on public.homework_done;
create policy homework_done_delete on public.homework_done
  for delete to anon, authenticated
  using (char_length(user_key) >= 2);

grant select, insert, update, delete on public.homework_done to anon, authenticated;
