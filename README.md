# Homework Inbox

A homework inbox for Ace: every task by subject with due dates, a home-screen
widget, evening-before and morning-of reminders, and sync with the WestConnect
Supabase project so Pally can add and tick tasks directly.

- Package: com.ace.homeworkinbox
- Stack: Kotlin + Compose, SQLite (SQLiteOpenHelper), AlarmManager, RemoteViews widget, HttpURLConnection + org.json for Supabase REST
- minSdk 26, compileSdk/targetSdk 35, Gradle 8.9, AGP 8.7.3, Kotlin 1.9.24, Compose compiler 1.5.14

## What is in it

- Task list grouped by due date (Overdue in red, Today, Tomorrow, dated sections, No due date), subject chips with a colour each (Arabic, English, Maths, Physics, Biology, Chemistry, Social studies, Religion, French, Other), priority, optional note, optional photo (camera or gallery, stored on the phone).
- Add / edit / delete with a spring tick animation, undo snackbar, archive of done items.
- Week strip with dots for days that have tasks; tap a day to filter.
- Today screen: overdue, today, tomorrow with counts.
- Quick add from the share sheet (share text into the app) and live date detection while you type: "due Monday", "due tomorrow", "due 20/12", "due dec 20", "due friday at 5pm", "next week", "in 3 days", "on sunday at 6pm". The date phrase is stripped from the title when saved.
- Home screen header shows the last sync result (Synced 9:41 PM, or the error in red).
- Today screen shows a This week progress bar.
- Home-screen widget listing upcoming tasks, resizable down to 2 rows (shows as many as fit), a + button to add a task, tap a row to tick it done; updates on every change.
- Reminders: evening-before, morning-of and due-in-1-hour notifications (times editable in Settings), a due-now fallback for a task added for later today, Mark done and Snooze 1h buttons on the notification, boot restore, silent option.
- Repeating tasks (Once / Daily / Weekly / Monthly): ticking one done adds the next copy, from the app, the widget or the notification.
- App long-press shortcuts: New task and Today.
- Overdue section: one-tap "Move to today" on both Inbox and Today.
- Deleting a task deletes its photo file; replacing or removing a photo deletes the old file. Archive has a Clear archive chip.
- Search, subject filter, done archive, manual Sync button and auto sync on open.
- Settings: sync code (default ace-homework), reminder times, sound switch, accent colour swatches + hex, sync status, share the open task list.
- Offline-first sync with Supabase (last write wins by updated_at, deletes as tombstones). Repeat rule is kept on the phone only.

## Version notes

### 1.2
- Tick animation, subject auto-detect, +-15 minute time steppers, tap a photo to open it large, Later this week section on Today, Send test reminder button, clear search button.
- Live date detection now covers on sunday at 6pm, in 3 days, next week; the date phrase is stripped from the title when saved.
- Home screen header shows the last sync result; Today screen shows a This week progress bar.

### 1.3
- App long-press shortcuts: New task (opens the add sheet) and Today.
- One-tap Move to today on the Overdue section header (Inbox and Today): keeps each task's time, or sets 11:59 PM if that time has passed.
- Repeating tasks: Once / Daily / Weekly / Monthly in the add and edit sheet, badge on the card, next copy spawned when ticked done (also from widget and notification); undo removes the spawned copy too.
- Deleting a task deletes its photo file; editing away a photo deletes the old one; Clear archive chip in the archive.
- Widget resizes down to 2 rows (about 110dp tall) and shows as many tasks as fit, with a + button that opens the add sheet.
- Fixed the Due summary spacing under the Due chips in the add sheet.

## Files

- `supabase-homework.sql` - table + RLS policies to run once in Supabase.
- `README-PALLY.md` - REST calls Pally uses.
- `.github/workflows/build.yml` - builds the debug APK, signs with the fixed key homeworkinbox.p12 (created on first run), publishes homeworkinbox-<sha>.apk on the release `latest`.
- `.github/workflows/gauntlet.yml` - boots a virtual Android phone, installs the APK, adds a task, ticks it, takes screenshots and fails on a crash in logcat.

## Build

Push to main (or run the Build APK workflow). The newest APK is on the release
tag `latest`, named `homeworkinbox-<7char sha>.apk`.
