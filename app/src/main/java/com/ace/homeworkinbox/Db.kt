package com.ace.homeworkinbox

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class HomeworkDb(context: Context) : SQLiteOpenHelper(context, "homework.db", null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tasks (" +
                "id TEXT PRIMARY KEY, " +
                "title TEXT NOT NULL, " +
                "subject TEXT NOT NULL, " +
                "due_at INTEGER, " +
                "note TEXT NOT NULL DEFAULT '', " +
                "done INTEGER NOT NULL DEFAULT 0, " +
                "priority INTEGER NOT NULL DEFAULT 1, " +
                "updated_at INTEGER NOT NULL, " +
                "deleted INTEGER NOT NULL DEFAULT 0, " +
                "source TEXT, " +
                "photo TEXT, " +
                "dirty INTEGER NOT NULL DEFAULT 0, " +
                "sync_key TEXT NOT NULL DEFAULT 'ace-homework', " +
                "repeat_mode TEXT NOT NULL DEFAULT 'none', " +
                "remind_mode TEXT NOT NULL DEFAULT 'default', " +
                "remind_at INTEGER, " +
                "checklist TEXT NOT NULL DEFAULT '')"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeat_mode TEXT NOT NULL DEFAULT 'none'")
            } catch (e: Exception) {
            }
        }
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE tasks ADD COLUMN remind_mode TEXT NOT NULL DEFAULT 'default'")
            } catch (e: Exception) {
            }
            try {
                db.execSQL("ALTER TABLE tasks ADD COLUMN remind_at INTEGER")
            } catch (e: Exception) {
            }
        }
        if (oldVersion < 4) {
            try {
                db.execSQL("ALTER TABLE tasks ADD COLUMN checklist TEXT NOT NULL DEFAULT ''")
            } catch (e: Exception) {
            }
        }
    }
}

class TaskRepository(context: Context) {
    private val helper = HomeworkDb(context.applicationContext)

    private fun read(c: Cursor): Task {
        val iId = c.getColumnIndexOrThrow("id")
        val iTitle = c.getColumnIndexOrThrow("title")
        val iSubject = c.getColumnIndexOrThrow("subject")
        val iDue = c.getColumnIndexOrThrow("due_at")
        val iNote = c.getColumnIndexOrThrow("note")
        val iDone = c.getColumnIndexOrThrow("done")
        val iPri = c.getColumnIndexOrThrow("priority")
        val iUpd = c.getColumnIndexOrThrow("updated_at")
        val iDel = c.getColumnIndexOrThrow("deleted")
        val iSrc = c.getColumnIndexOrThrow("source")
        val iPhoto = c.getColumnIndexOrThrow("photo")
        val iDirty = c.getColumnIndexOrThrow("dirty")
        val iKey = c.getColumnIndexOrThrow("sync_key")
        val iRepeat = c.getColumnIndex("repeat_mode")
        val iRemind = c.getColumnIndex("remind_mode")
        val iRemindAt = c.getColumnIndex("remind_at")
        val iChecklist = c.getColumnIndex("checklist")
        return Task(
            id = c.getString(iId),
            title = c.getString(iTitle),
            subject = c.getString(iSubject),
            dueAt = if (c.isNull(iDue)) null else c.getLong(iDue),
            note = c.getString(iNote) ?: "",
            done = c.getInt(iDone) != 0,
            priority = c.getInt(iPri),
            updatedAt = c.getLong(iUpd),
            deleted = c.getInt(iDel) != 0,
            source = if (c.isNull(iSrc)) null else c.getString(iSrc),
            photo = if (c.isNull(iPhoto)) null else c.getString(iPhoto),
            dirty = c.getInt(iDirty) != 0,
            syncKey = c.getString(iKey) ?: "ace-homework",
            repeat = if (iRepeat >= 0) (c.getString(iRepeat) ?: "none") else "none",
            remindMode = if (iRemind >= 0) (c.getString(iRemind) ?: "default") else "default",
            remindAt = if (iRemindAt >= 0 && !c.isNull(iRemindAt)) c.getLong(iRemindAt) else null,
            checklist = if (iChecklist >= 0) decodeChecklist(c.getString(iChecklist)) else emptyList()
        )
    }

    fun all(): List<Task> {
        val out = ArrayList<Task>()
        helper.readableDatabase.rawQuery(
            "SELECT * FROM tasks WHERE deleted = 0 ORDER BY CASE WHEN due_at IS NULL THEN 1 ELSE 0 END, due_at ASC, priority DESC, updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun deleted(): List<Task> {
        val out = ArrayList<Task>()
        helper.readableDatabase.rawQuery(
            "SELECT * FROM tasks WHERE deleted = 1 ORDER BY updated_at DESC LIMIT 20",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun allRaw(): List<Task> {
        val out = ArrayList<Task>()
        helper.readableDatabase.rawQuery("SELECT * FROM tasks", null).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun findById(id: String): Task? {
        helper.readableDatabase.rawQuery("SELECT * FROM tasks WHERE id = ?", arrayOf(id)).use { c ->
            if (c.moveToFirst()) return read(c)
        }
        return null
    }

    fun upsert(t: Task) {
        val v = ContentValues()
        v.put("id", t.id)
        v.put("title", t.title)
        v.put("subject", t.subject)
        if (t.dueAt == null) v.putNull("due_at") else v.put("due_at", t.dueAt)
        v.put("note", t.note)
        v.put("done", if (t.done) 1 else 0)
        v.put("priority", t.priority)
        v.put("updated_at", t.updatedAt)
        v.put("deleted", if (t.deleted) 1 else 0)
        if (t.source == null) v.putNull("source") else v.put("source", t.source)
        if (t.photo == null) v.putNull("photo") else v.put("photo", t.photo)
        v.put("dirty", if (t.dirty) 1 else 0)
        v.put("sync_key", t.syncKey)
        v.put("repeat_mode", t.repeat)
        v.put("remind_mode", t.remindMode)
        if (t.remindAt == null) v.putNull("remind_at") else v.put("remind_at", t.remindAt)
        v.put("checklist", encodeChecklist(t.checklist))
        helper.writableDatabase.insertWithOnConflict("tasks", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteHard(id: String) {
        helper.writableDatabase.delete("tasks", "id = ?", arrayOf(id))
    }

    fun markClean(id: String) {
        val v = ContentValues()
        v.put("dirty", 0)
        helper.writableDatabase.update("tasks", v, "id = ?", arrayOf(id))
    }

    fun markAllDirty() {
        helper.writableDatabase.execSQL("UPDATE tasks SET dirty = 1")
    }

    fun markAllClean() {
        helper.writableDatabase.execSQL("UPDATE tasks SET dirty = 0")
    }
}
