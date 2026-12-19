-- Optional 1.4 columns: repeat rule and per-task reminder.
-- The app works without this (it falls back to the base columns on push),
-- but running it lets repeat and reminder settings sync between phones.
alter table public.homework_tasks add column if not exists repeat_mode text not null default 'none';
alter table public.homework_tasks add column if not exists remind_mode text not null default 'default';
alter table public.homework_tasks add column if not exists remind_at timestamptz;
