# Homework Inbox

A homework inbox for Ace: every task by subject with due dates, a home-screen
widget, evening-before and morning-of reminders, and sync with the WestConnect
Supabase project so Pally can add and tick tasks directly.

- Package: com.ace.homeworkinbox
- Stack: Kotlin + Compose, SQLite (SQLiteOpenHelper), AlarmManager, RemoteViews widget, HttpURLConnection + org.json for Supabase REST
- minSdk 26, compileSdk/targetSdk 35, Gradle 8.9, AGP 8.7.3, Kotlin 1.9.24, Compose compiler 1.5.14

## What is in it

- Task list grouped by due date (Overdue in red, Today, Tomorrow, dated sections, No due date), subject chips with a colour each (Arabic, English, Maths, Physics, Biology, Chemistry, Social studies, Religion, French, Other), priority, optional note, optional photo (camera or gallery, stored on the phone).
- Custom subjects: add your own subject with a colour from Settings or from the add sheet; remove custom ones with the x.
- Add / edit / delete with a spring tick animation, undo snackbar, archive of done items.
- Week strip with dots for days that have tasks; tap a day to filter.
- Today screen: overdue, today, tomorrow with counts, and a This week progress bar.
- Quick add from the share sheet (share text into the app) and live date detection while you type: "due Monday", "due tomorrow", "due 20/12", "due dec 20", "due friday at 5pm", "next week", "in 3 days", "on sunday at 6pm". The date phrase is stripped from the title when saved.
- Home screen header shows the last sync result (Synced 9:41 PM, or the error in red).
- Home-screen widget listing upcoming tasks, resizable down to 2 rows (shows as many as fit), a + button to add a task, tap a row to tick it done; updates on every change.
- Reminders: evening-before, morning-of and due-in-1-hour notifications (times editable in Settings), a due-now fallback for a task added for later today, Mark done and Snooze 1h buttons on the notification, boot restore, silent option.
- Per-task reminder: Default (global times), 30m / 1h / 3h before, Evening before, Morning of, Custom (pick any date, hour and minute), or Off. Shown as a small badge on the card.
- Reminder log in Settings: the last reminders actually sent and any missed (a task whose due time passed while the app was closed), with kind and time, and a Clear button.
- Repeating tasks (Once / Daily / Weekdays / Weekly / Every 2 weeks / Monthly): ticking one done adds the next copy, from the app, the widget or the notification. Skip to next bumps a repeating task to its next date without marking it done.
- Bulk select in the Inbox: Select, tick several tasks (or All), then Mark done, To today, To tomorrow, Next week, or Delete.
- Long-press a task card for Quick actions; daily summary notification at a time you pick; repeats can pick any weekdays; text size Normal / Large / Extra large.
- Checklists: add steps to any task in the add/edit sheet, tick them on the card (4 shown plus a count), stored in SQLite, backups and sync.
- Voice input: Voice input chip in the add sheet speaks into the title (Android speech recognizer; says plainly when the phone has none).
- Sort by Due, Priority or Subject; search matches titles, notes, subjects and checklist steps. Subject filter, done archive (the search field becomes "Search archive" inside the archive, and an empty open-task search offers a Search archive chip).
- Looks: Dark theme (default) and AMOLED (pure black), accent colour swatches + hex.
- Backup: export every task (done ones included) as a JSON file and share it; import a backup JSON file back (merges by id, keeps photos).
- App long-press shortcuts: New task and Today.
- Overdue section: one-tap "Move to today" on both Inbox and Today.
- Deleting a task deletes its photo file; replacing or removing a photo deletes the old file. Archive has a Clear archive chip.
- Sync button and auto sync on open. Optional SQL in supabase-homework-v2.sql adds repeat_mode, remind_mode and remind_at columns so repeat and reminder settings sync; without it the app pushes the base columns and keeps those settings on the phone.
- Settings: sync code (default ace-homework), reminder times, sound switch, accent colour, theme, subjects, reminder log, share the open task list, JSON backup export/import.
- Offline-first sync with Supabase (last write wins by updated_at, deletes as tombstones).

## Version notes

### 2.2
- Shared homework list, personal ticks: every phone reads the same homework from sync code ace-homework while each phone keeps its own done / not-done list under a Checklist key. Ticks live in Supabase table homework_done (task_id, user_key, done, updated_at). Key ace is Ace's phone and keeps reading and writing homework_tasks.done as before; any other key (yumna, talya, hala, or a fresh install's own generated user-xxxxx key) starts empty and only ever writes homework_done, so nobody else's ticks can change Ace's.
- Settings > Sync gained a Checklist key field with a Save checklist key button and quick keys ace / yumna / talya / hala (Talya spelled with a y). Tap a name or type any key (2 to 24 letters, numbers, - or _) and save; the app re-syncs and shows that key's ticks. A fresh install starts on its own private key, is read-only on the shared tasks: it can tick its own list and add private local tasks, but cannot edit, move or delete shared tasks or change homework_tasks. The shared list code stays ace-homework.
- supabase-homework-v4.sql creates the homework_done table and its RLS policies.
- Version 2.2 / versionCode 13.

### 2.1
- Auto sync: a few seconds after any add, tick, edit, delete or move the app pushes the change by itself, so Pally and the other phone see it without reopening; switch in Settings, Sync (on by default).
- Backup now carries exams, custom subjects and stats (done counts, focus per day, streak, total done, done days) alongside every task; import merges them, and older backups still load.
- Weekly recap notification on Sunday at a time you pick (default 19:00, switch in Settings, Reminders): homework done this week, focus minutes, what is due in the week ahead and exams in the next 7 days; tapping it opens Stats.
- Stats fixes: Done all time counts done tasks from before 2.0 too, Best streak reads "1 day" not "1 days", plus new Done this week by subject bars and a Best day this week line.
- Quick add understands "urgent" and "important" as high priority, stripped from the title like !!.
- Daily summary and Evening check mention exams 2 to 3 days away, not only today and tomorrow.
- Version 2.1 / versionCode 12.

### 2.0
- Stats tab: today's done count and focus minutes, the current streak, a 7-day bar chart of homework ticked done, focus minutes this week and today, best streak, open tasks by subject with bars, and totals (open, done this week, done all time). Recorded from now on, and past done tasks count on the chart from their last-updated date.
- Focus timer gain durations in the Quick actions menu: 15, 25, 45 and 60 minutes; focus minutes are also totalled per day ("25 min focus today" on Today).
- Exam reminders: a notification at 20:00 the evening before and 07:00 the morning of each exam in the Exams list, with a switch in Settings, Reminders. Tapping it opens the Today tab.
- Quick add understands a subject tag (#maths, #english, ...) and high priority (!!), both stripped from the title; the live hint under the field shows the subject, date and high.
- Quick actions gained Move to date with the in-app calendar, and the focus durations above.
- Tonight's/done tasks in the archive show the day they were finished ("Done 20 Dec").
- Version 2.0 / versionCode 11.

### 1.9
- Quick add bar on the Inbox: type one line such as "Maths page 42 due tomorrow" and tap Add (or the keyboard Done key). The date phrase is detected, the subject guessed, and a live hint under the field shows what will be saved. Adds straight to the list without opening the sheet.
- Focus timer: long-press a task, tap Focus 25 min, and a timer bar sits at the top of the app with Pause, Resume and Stop. When it reaches zero a notification says the session is done; minutes are logged per task and shown on the card ("25m focus").
- Today shows Open by subject at a glance, up to five subjects with counts.
- Daily summary and Evening check now include exams: "Exam today / Exam tomorrow" lines from the Exams list, and the notification fires for an exam day even with no homework.
- Recently deleted in Settings: the last 20 deleted tasks can be restored with one tap (undo now survives longer than the snackbar).
- Quick actions gained Move to next week.
- Gauntlet checks quick add and the focus timer, and keeps the new shots (01b, 01c, 04d).

### 1.8
- Bulk add: "Paste list" on the Inbox opens a sheet where one task per line is read at once (bullets and numbers stripped, date phrases like "due tomorrow" detected, subject guessed) with a preview and one Add button. Sharing a multi-line text into the app opens the same sheet prefilled.
- Exams: add exams (name, subject, date from an in-app calendar) in Settings; the Today screen shows a countdown card with days left (red within 3 days, amber within 7).
- Evening check: an optional second notification at a time you pick (default 6:00 PM) listing what is still open today and overdue; toggle and time in Settings, Reminders.
- Streak: a "N-day streak" line on Today counts consecutive days with at least one task ticked done (from the app, the widget or a notification).
- Notification actions now include Tomorrow beside Mark done and Snooze 1h; it moves the task to tomorrow keeping its time.
- Today tab shows the count of tasks due today or overdue; the home-screen widget header shows "N overdue · M today".
- Fixed the 1.7 Gauntlet typing flake (clear the field, wait for the keyboard, verify the exact title, retry), the long press now holds with motionevent DOWN/UP, and system error dialogs are hidden during the run.

### 1.7
- Long-press any task card for Quick actions: mark done / not done, edit, duplicate, share, move to today or tomorrow, skip to next (repeating tasks) and delete.
- Daily summary notification: one notification each morning (time set in Settings, default 07:30) listing what is overdue and due today with the first few titles, plus how many are due tomorrow; tap opens the Today tab. Toggle and time in Settings, Reminders. Does not fire on a free day.
- Repeat "Pick days": choose any set of weekdays (e.g. Sun, Tue, Thu) for a repeating task; the next copy lands on the next chosen day. Shown on the card as the day names and synced as repeat_mode days:1,3,5.
- Undo now covers bulk actions too (mark done, move to today/tomorrow/next week, delete, clear archive, overdue reschedule) and a batch undo removes any repeating copies it spawned.
- Bulk select gained Next week.
- Text size setting in Settings, Look: Normal, Large, Extra large.
- Fixed the About line showing 1.4; it now reads the real version 1.7.
- Gauntlet: typing in the add sheet is verified and retried if it did not land, and a new step long-presses a task to check the Quick actions menu.

### 1.3
- App long-press shortcuts: New task (opens the add sheet) and Today.
- One-tap Move to today on the Overdue section header (Inbox and Today): keeps each task's time, or sets 11:59 PM if that time has passed.
- Repeating tasks: Once / Daily / Weekly / Monthly in the add and edit sheet, badge on the card, next copy spawned when ticked done (also from widget and notification); undo removes the spawned copy too.
- Deleting a task deletes its photo file; editing away a photo deletes the old one; Clear archive chip in the archive.
- Widget resizes down to 2 rows (about 110dp tall) and shows as many tasks as fit, with a + button that opens the add sheet.
- Fixed the Due summary spacing under the Due chips in the add sheet.

### 1.6
- Sort chips on the Inbox: Due (default), Priority or Subject, applied to open and archived lists; the choice is remembered.
- Search now matches checklist step text too.
- Duplicate and Share buttons on the edit sheet (Share opens the phone's share sheet with the task as text).
- A short "All steps done" message when the last checklist step is ticked.
- Home-screen widget shows each task's checklist progress (1/3 steps), turns green when every step is done.
- Drag-to-reorder checklist steps in the add/edit sheet with the handle on the left of each step, plus a Clear done chip.
- Gauntlet now runs on its own sync key (gauntlet-test), never ace-homework, and deletes its test rows from Supabase before and after each run.

### 1.5
- Checklists on tasks: steps with their own ticks, added in the add/edit sheet, shown on the card with a done count (tap a step on the card to tick it), kept through SQLite v4, backup export/import and sync.
- Repeats gained Weekdays (skips Saturday and Sunday) and Every 2 weeks.
- Skip to next on a repeating task (edit sheet): moves it to the next date without marking it done.
- Bulk select gained To tomorrow beside To today.
- Optional SQL in supabase-homework-v3.sql adds the checklist column for sync.

### 1.4
- Per-task reminder time: Default, 30m before, 1h before, 3h before, Evening before, Morning of, Custom date+hour+minute, Off. Stored in SQLite (remind_mode, remind_at) and scheduled exactly.
- Reminder log: every notification that fires is logged; overdue tasks that were never reminded (missed while the phone was off or the app closed) get a Missed reminder entry once per due time. Shown in Settings with Clear and Refresh.
- Bulk select in Inbox: Select -> tap tasks or All -> Mark done, To today, Delete.
- Voice input in the add sheet (RECORD_AUDIO, Android speech recognizer, graceful message when no recognizer exists).
- Custom subjects: add/remove subjects with their own colour from Settings or the add sheet; they appear in filters, chips, auto-detect and the widget.
- Archive search made explicit: placeholder switches to "Search archive"; searching open tasks with no match offers a Search archive chip.
- AMOLED theme (pure black) beside Dark, switchable in Settings Look.
- Export backup (JSON file, share sheet) and Import backup (file picker, merge by id).
- Repeat and reminder settings now push to Supabase when supabase-homework-v2.sql has been run, and fall back to the base columns automatically when it has not.
- Version 1.4 / versionCode 5.

## Files

- `supabase-homework.sql` - table + RLS policies to run once in Supabase.
- `supabase-homework-v2.sql` - optional 1.4 columns for synced repeat/reminder.
- `supabase-homework-v3.sql` - optional 1.5 column for synced checklists.
- `supabase-homework-v4.sql` - homework_done table: a separate done / not-done list per phone (checklist key).
- `README-PALLY.md` - REST calls Pally uses.
- `.github/workflows/build.yml` - builds the debug APK, signs with the fixed key homeworkinbox.p12 (created on first run), publishes homeworkinbox-<sha>.apk on the release `latest`.
- `.github/workflows/gauntlet.yml` - boots a virtual Android phone, installs the APK, adds a task, ticks it, takes screenshots and fails on a crash in logcat.

## Build

Push to main (or run the Build APK workflow). The newest APK is on the release
tag `latest`, named `homeworkinbox-<7char sha>.apk`.
