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
- Quick add from the share sheet (share text into the app) and date detection in typed text such as "due Monday", "due tomorrow", "due 20/12", "due dec 20", "due friday at 5pm".
- Home-screen widget listing up to 5 upcoming tasks; tap a row to tick it done; updates on every change.
- Reminders: evening-before and morning-of notifications (times editable in Settings), boot restore, silent option.
- Search, subject filter, done archive, manual Sync button and auto sync on open.
- Settings: sync code (default ace-homework), reminder times, sound switch, accent colour swatches + hex, sync status.
- Offline-first sync with Supabase (last write wins by updated_at, deletes as tombstones).

## Files

- `supabase-homework.sql` - table + RLS policies to run once in Supabase.
- `README-PALLY.md` - REST calls Pally uses.
- `.github/workflows/build.yml` - builds the debug APK, signs with the fixed key homeworkinbox.p12 (created on first run), publishes homeworkinbox-<sha>.apk on the release `latest`.
- `.github/workflows/gauntlet.yml` - boots a virtual Android phone, installs the APK, adds a task, ticks it, takes screenshots and fails on a crash in logcat.

## Build

Push to main (or run the Build APK workflow). The newest APK is on the release
tag `latest`, named `homeworkinbox-<7char sha>.apk`.
