-- Optional 1.5 column: checklist steps (JSON list of {t, d}).
-- The app works without this (it falls back to the base columns on push),
-- but running it lets checklist steps sync between phones.
alter table public.homework_tasks add column if not exists checklist text not null default '';
