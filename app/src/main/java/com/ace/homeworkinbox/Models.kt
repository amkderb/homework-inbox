package com.ace.homeworkinbox

import androidx.compose.ui.graphics.Color

data class Task(
    val id: String,
    val title: String,
    val subject: String,
    val dueAt: Long?,
    val note: String,
    val done: Boolean,
    val priority: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    val source: String?,
    val photo: String?,
    val dirty: Boolean,
    val syncKey: String,
    val repeat: String = "none"
)

data class SubjectInfo(val name: String, val color: Color)

val SUBJECTS: List<SubjectInfo> = listOf(
    SubjectInfo("Arabic", Color(0xFFF6A96B)),
    SubjectInfo("English", Color(0xFF6C8CFF)),
    SubjectInfo("Maths", Color(0xFF4FC3F7)),
    SubjectInfo("Physics", Color(0xFFFF8A5B)),
    SubjectInfo("Biology", Color(0xFF3DDC97)),
    SubjectInfo("Chemistry", Color(0xFFB388FF)),
    SubjectInfo("Social studies", Color(0xFFFFB454)),
    SubjectInfo("Religion", Color(0xFF5ED6C0)),
    SubjectInfo("French", Color(0xFFFF6B9A)),
    SubjectInfo("Other", Color(0xFF9AA4BC))
)

fun subjectColor(name: String): Color {
    for (s in SUBJECTS) {
        if (s.name.equals(name, ignoreCase = true)) return s.color
    }
    return Color(0xFF9AA4BC)
}

fun guessSubject(title: String): String {
    val t = title.lowercase()
    return when {
        t.contains("math") || t.contains("algebra") || t.contains("geometry") -> "Maths"
        t.contains("phys") -> "Physics"
        t.contains("bio") -> "Biology"
        t.contains("chem") -> "Chemistry"
        t.contains("arab") || t.contains("\u0639\u0631\u0628") -> "Arabic"
        t.contains("english") || t.contains("eng ") || t.endsWith(" eng") -> "English"
        t.contains("french") || t.contains("fran") -> "French"
        t.contains("social") || t.contains("history") || (t.contains("geo") && !t.contains("geometry")) -> "Social studies"
        t.contains("relig") || t.contains("islam") -> "Religion"
        else -> "Other"
    }
}
