-- Homework Inbox - Supabase schema
-- Run once in the Supabase project (westconnect: wwomsattpwhyddvweutj) SQL editor.
-- The app and Pally both use this table, keyed by sync_key (default 'ace-homework').

create table if not exists public.homework_tasks (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  subject text not null default 'Other',
  due_at timestamptz,
  note text,
  done boolean not null default false,
  priority int not null default 1,
  updated_at timestamptz not null default now(),
  deleted boolean not null default false,
  source text,
  sync_key text not null default 'ace-homework'
);

create index if not exists homework_tasks_sync_key_idx on public.homework_tasks (sync_key);
create index if not exists homework_tasks_updated_at_idx on public.homework_tasks (updated_at);

alter table public.homework_tasks enable row level security;

-- Rows carry the owner's sync code in sync_key. Rows with a code of 3+ characters
-- can be read and written with the publishable/anon key; rows without a code cannot.
drop policy if exists homework_tasks_select on public.homework_tasks;
create policy homework_tasks_select on public.homework_tasks
  for select to anon, authenticated
  using (char_length(sync_key) >= 3);

drop policy if exists homework_tasks_insert on public.homework_tasks;
create policy homework_tasks_insert on public.homework_tasks
  for insert to anon, authenticated
  with check (char_length(sync_key) >= 3);

drop policy if exists homework_tasks_update on public.homework_tasks;
create policy homework_tasks_update on public.homework_tasks
  for update to anon, authenticated
  using (char_length(sync_key) >= 3)
  with check (char_length(sync_key) >= 3);

drop policy if exists homework_tasks_delete on public.homework_tasks;
create policy homework_tasks_delete on public.homework_tasks
  for delete to anon, authenticated
  using (char_length(sync_key) >= 3);

grant select, insert, update, delete on public.homework_tasks to anon, authenticated;

-- Optional tighter variant for the single default code: replace the four policies
-- above with sync_key = 'ace-homework' in both USING and WITH CHECK.
-- No seed rows are inserted.
