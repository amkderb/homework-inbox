package com.ace.homeworkinbox

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class Egg(val id: String, val name: String, val hint: String, val fx: String, val quip: String)

object EggCatalog {
    private fun e(id: String, name: String, hint: String, quip: String, fx: String = "pop") =
        Egg(id, name, hint, fx, quip)

    val ALL: List<Egg> = listOf(
        // Badge and title
        e("logo_1", "First Touch", "Something hides behind the title...", "hi. you found me.", "pop"),
        e("logo_3", "Triple Tap", "Three little knocks on the badge", "knock knock. who's there? homework.", "pop"),
        e("logo_5", "High Five", "Five taps, one burst", "five taps and the badge throws confetti.", "confetti"),
        e("logo_7", "Lucky Seven", "Seven knocks, the badge spins", "seven taps. the badge is dizzy now.", "spin"),
        e("logo_10", "Badge Boss", "Ten taps open a door", "ten taps. secret room unlocked.", "levelup"),
        e("logo_13", "Unlucky Thirteen", "Count to thirteen on the badge", "thirteen? bold. the badge respects it.", "pop"),
        e("logo_17", "Persistent", "Seventeen taps, who is counting?", "seventeen taps. the title is next.", "pop"),
        e("logo_21", "Blackjack", "Twenty-one on the badge", "twenty-one. hit me with another egg.", "confetti"),
        e("logo_28", "Birthday Badge", "The badge knows your birthday month", "28 August. the badge never forgets.", "birthday"),
        e("logo_42", "The Answer", "The badge answers everything at forty-two", "42. life, the universe, and homework.", "levelup"),
        e("logo_50", "Half Century", "Fifty taps on the little icon", "fifty taps. certified egg hunter.", "arise"),
        e("logo_long", "Badge Secret", "Hold the badge and don't let go", "you held the badge. it held back.", "arise"),
        e("title_3", "Title Tapper", "Three taps on the name", "the title noticed you.", "pop"),
        e("title_5", "Name Game", "Five taps on the words up top", "Homework Inbox says hi.", "pop"),
        e("title_10", "Title Ten", "Ten taps on the title", "ten taps on the title. it is flattered.", "confetti"),
        e("title_long", "Title Feelings", "Long-press the title, gently", "the title has feelings too.", "levelup"),

        // Bottom tabs
        e("tab_inbox_5", "Inbox Drummer", "Tap Inbox five times like a drum", "five beats on Inbox.", "pop"),
        e("tab_inbox_10", "Double Drummer", "Inbox, ten beats", "ten beats. encore.", "pop"),
        e("tab_today_5", "Today Tapper", "Five taps on Today", "today is feeling popular.", "pop"),
        e("tab_today_10", "Today Ten", "Ten taps on Today", "ten taps on Today. tomorrow is jealous.", "pop"),
        e("tab_stats_5", "Stats Tapper", "Five taps on Stats", "numbers love a good tap.", "pop"),
        e("tab_stats_10", "Number Nerd", "Ten taps on Stats", "ten taps. certified number nerd.", "levelup"),
        e("tab_settings_5", "Settings Tapper", "Five taps on Settings", "five taps on the gear.", "pop"),
        e("tab_settings_10", "Gear Grinder", "Ten taps on Settings", "the gear is spinning.", "pop"),
        e("tab_long_inbox", "Long Inbox", "Press and hold the Inbox tab", "Inbox held its breath.", "pop"),
        e("tab_long_today", "Long Today", "Hold Today still", "you held Today. it stayed.", "pop"),
        e("tab_long_stats", "Long Stats", "Hold the Stats tab", "stats held. chart stays.", "pop"),
        e("tab_long_settings", "Long Settings", "Hold the gear tab", "the gear has a secret handshake.", "pop"),
        e("tab_konami", "Tab Dance", "A little dance: Inbox, Today, Stats, Settings, Stats, Today, Inbox", "up, up, down, down... tab edition.", "arise"),
        e("tab_all_fast", "Grand Tour", "Visit all four tabs in four quick breaths", "grand tour complete. no ticket needed.", "confetti"),

        // Header extras
        e("subtitle_3", "Tagline Tap", "The small line under the title listens", "every task, one place. every egg, one tap.", "pop"),
        e("subtitle_10", "Tagline Ten", "Ten taps under the name", "the tagline is out of breath.", "pop"),
        e("sync_long", "Sync Secret", "Hold Sync a little longer", "sync has a secret and it is not the cloud.", "pop"),
        e("sync_10", "Sync Ten", "Ten taps on Sync", "ten syncs. still synced.", "pop"),
        e("hint_card_7", "Hint Hunter", "Tap today's hint seven times", "the hint taps back.", "pop"),
        e("hint_card_long", "Hint Hug", "Hold the hint card", "you hugged the hint. it helped.", "pop"),
        e("week_10", "Week Walker", "Tap the day strip ten times", "ten steps across the week.", "play"),
        e("week_25", "Calendar Kid", "Twenty-five taps on the week", "calendar kid. twenty-five and counting.", "pop"),
        e("week_50", "Day Dreamer", "Fifty taps across the week", "fifty taps. the week is yours.", "confetti"),
        e("counter_3", "Counter Tap", "The egg count likes a triple tap", "the counter counts you too.", "pop"),

        // Empty states
        e("empty_inbox_5", "Empty Zen", "The empty inbox needs five taps", "empty inbox. full zen.", "pop"),
        e("empty_tap_7", "First Timer", "Tap the 'first one' line seven times", "your first one is still waiting.", "pop"),
        e("empty_today_5", "Quiet Day", "Five taps on a quiet Today", "nothing due. peace unlocked.", "play"),
        e("empty_archive_5", "Empty Archive", "Five taps on an empty archive", "the archive is a clean slate.", "pop"),

        // Sections
        e("section_10", "Section Tapper", "Ten taps on section headings", "section headings tapped ten times.", "pop"),
        e("section_long_3", "Section Hold", "Hold a section heading three times", "the heading held on.", "pop"),
        e("section_nodate_5", "No Date", "Five taps on 'No due date'", "no due date, no problem.", "pop"),

        // Milestones
        e("done_1", "First Done", "Finish one thing", "first blood. one task down.", "pop"),
        e("done_5", "Five Done", "Finish five tasks", "five down. warm-up over.", "pop"),
        e("done_10", "Ten Done", "Finish ten tasks", "ten tasks. level up.", "levelup"),
        e("done_25", "Quarter Century", "Finish twenty-five tasks", "25 done. quarter century club.", "confetti"),
        e("done_50", "Fifty Done", "Finish fifty tasks", "fifty done. half a hundred flex.", "levelup"),
        e("done_100", "Century", "Finish a hundred tasks", "100 done. ARISE, completionist.", "arise"),
        e("done_200", "Two Hundred", "Finish two hundred tasks", "200 done. the dungeon fears you.", "arise"),
        e("done_365", "Year of Done", "Finish 365 tasks", "365 done. a full year of ticking.", "levelup"),
        e("done_500", "Five Hundred", "Finish five hundred tasks", "500 done. shadow monarch energy.", "arise"),
        e("done_1000", "Legend", "Finish a thousand tasks", "1000 done. legend status.", "arise"),
        e("streak_3", "Three in a Row", "Keep a three-day streak", "three days in a row. hat-trick.", "goal"),
        e("streak_7", "Week Streak", "A seven-day streak", "seven-day streak. golden boot.", "levelup"),
        e("streak_14", "Fortnight", "A fourteen-day streak", "fourteen days. work rate 99.", "play"),
        e("streak_30", "Month Streak", "A thirty-day streak", "thirty-day streak. unbeaten month.", "arise"),
        e("streak_100", "Hundred Streak", "A hundred-day streak", "100-day streak. hall of fame.", "arise"),
        e("added_1", "Hello Task", "Add your very first task", "first task in the inbox. let's go.", "pop"),
        e("added_10", "Task Maker", "Add ten tasks in total", "ten tasks added. inbox growing.", "pop"),
        e("added_25", "Quarter Hundred", "Add twenty-five tasks", "25 tasks added. busy season.", "levelup"),
        e("added_50", "Half Hundred", "Add fifty tasks", "50 tasks added. organised chaos.", "confetti"),
        e("added_100", "Task Factory", "Add a hundred tasks", "100 tasks added. task factory online.", "levelup"),
        e("all_done", "Inbox Zero", "Clear every open task at once", "every task done. GOAL.", "goal"),
        e("checklist_all", "Step Master", "Tick every step on a checklist", "all steps ticked. clean sweep.", "pop"),
        e("add_sheet_3", "Addict", "Open the add sheet three times", "three trips to the add sheet.", "pop"),
        e("add_sheet_10", "Add Sheet Ten", "Open the add sheet ten times", "ten times. the sheet knows your name.", "pop"),
        e("bulk_3", "List Lover", "Open the paste-list sheet three times", "paste it like a boss.", "pop"),

        // Time and date
        e("time_midnight", "Midnight Oil", "Open the app in the first hour of the day", "midnight oil. respect the grind.", "pop"),
        e("time_3am", "Three AM", "Still awake at three?", "3 AM. even the shadows are asleep.", "arise"),
        e("time_6am", "Early Bird", "Catch the app before seven in the morning", "early bird. the pitch is empty.", "pop"),
        e("time_1111", "Make a Wish", "Look at the clock at 11:11", "11:11. make a wish.", "wish"),
        e("time_1212", "Double Twelve", "12:12 is a good time", "12:12. double digits, double eggs.", "pop"),
        e("time_1234", "One Two Three Four", "Catch 12:34", "12:34. counting in order, like a legend.", "pop"),
        e("time_1337", "Leet", "1337 o'clock on a 24-hour clock", "13:37. leet mode engaged.", "levelup"),
        e("time_420", "Four Twenty", "4:20 on the clock", "4:20. snack break approved.", "pop"),
        e("time_fri13", "Friday the 13th", "An unlucky Friday", "Friday the 13th. unlucky for homework.", "glitch"),
        e("time_birthday", "Birthday", "Open the app on a very special day in August", "28 August. birthday mode: ON.", "birthday"),
        e("time_newyear", "New Year", "The first day of the year", "new year, new inbox.", "confetti"),
        e("time_leap", "Leap Day", "The day that only exists every four years", "29 February. bonus day, bonus egg.", "pop"),
        e("time_weekend", "Weekend Vibe", "Open the app on a Friday or Saturday", "weekend. no offside flag here.", "goal"),
        e("time_examday", "Exam Morning", "Open the app on an exam day", "exam day. you trained for this.", "levelup"),
        e("time_2359", "Last Minute", "23:59, the last minute of the day", "23:59. last minute, clutch.", "pop"),
        e("time_941", "9:41", "The classic phone time", "9:41. the classic reveal time.", "pop"),

        // Settings headings
        e("set_sync_5", "Sync Settings", "Five taps on the Sync heading", "sync heading tapped five times.", "pop"),
        e("set_reminders_5", "Reminder Tap", "Five taps on the Reminders heading", "reminders heading, five taps.", "pop"),
        e("set_log_5", "Log Tapper", "Five taps on the Reminder log heading", "the log noticed you.", "pop"),
        e("set_look_5", "Look Tapper", "Five taps on Look", "look five taps. looking good.", "spin"),
        e("set_exams_5", "Exam Tapper", "Five taps on Exams", "exams heading tapped. no panic.", "pop"),
        e("set_subjects_5", "Subject Tapper", "Five taps on Subjects", "subjects tapped five times.", "pop"),
        e("set_data_5", "Data Tapper", "Five taps on Data", "data heading tap party.", "pop"),
        e("set_about_5", "About Tapper", "Five taps on About", "about tapped five times.", "pop"),
        e("set_misc_5", "Misc Tapper", "Five taps on Egg log", "misc? more like egg central.", "pop"),

        // About
        e("about_3", "About Three", "Three taps on the About card", "about three. the app says thanks.", "pop"),
        e("about_7", "About Seven", "Seven taps in the About card", "seven taps in About. curious.", "pop"),
        e("about_13", "About Thirteen", "Thirteen taps in About", "thirteen taps. you read the fine print.", "pop"),
        e("about_28", "About Birthday", "Twenty-eight taps in About, for August 28", "twenty-eight taps. birthday energy.", "birthday"),
        e("about_long", "About Hold", "Hold the About card", "about has a secret handshake.", "pop"),
        e("version_5", "Version Tap", "Five taps on the version line", "version tapped. it is still 2.3.", "pop"),

        // Special codes
        e("code_egg", "Code Egg", "Enter the word egg as the shared list code", "egg is not a sync code, but it is an egg.", "pop"),
        e("code_secret", "Code Secret", "Try secret as the shared list code", "secret code? not so secret anymore.", "spin"),
        e("code_konami", "Code Konami", "Konami is not a sync code", "up up down down left right... wrong box.", "pop"),
        e("code_42", "Code 42", "42 as a sync code", "42 as a sync code? tempting.", "pop"),
        e("code_pineapple", "Code Pineapple", "Pineapple belongs in the sync code box", "pineapple. bold choice.", "spin"),
        e("key_pally", "Key Pally", "Type pally as the checklist key", "pally is not a checklist key. nice try.", "pop"),
        e("key_egg", "Key Egg", "Type egg as the checklist key", "egg key? the vault stays shut.", "pop"),

        // Look controls
        e("dark_5", "Dark Five", "Tap Dark five times", "dark mode, five taps deep.", "pop"),
        e("amoled_5", "AMOLED Five", "Tap AMOLED five times", "pure black, five taps pure.", "pop"),
        e("text_normal_5", "Normal Five", "Tap Normal five times", "normal text, five taps.", "pop"),
        e("text_large_5", "Large Five", "Tap Large five times", "large text, large taps.", "pop"),
        e("text_xl_5", "XL Five", "Tap Extra large five times", "extra large taps for extra large text.", "pop"),
        e("hex_black", "Void Hex", "Apply #000000", "#000000. the void approves.", "spin"),
        e("hex_red", "Red Alert", "Apply #FF0000", "#FF0000. red alert.", "glitch"),
        e("hex_green", "Hacker Green", "Apply #00FF00", "#00FF00. hacker mode loading.", "spin"),
        e("hex_default", "Default Gang", "Apply #7C8CFF", "#7C8CFF. default gang forever.", "pop"),
        e("eve_zero", "Midnight Reminder", "Set Evening before to 00:00", "evening before at midnight? chaotic.", "pop"),
        e("eve_noon", "Noon Reminder", "Set Evening before to 12:00", "evening before at noon. time is fake.", "pop"),
        e("morn_zero", "Morning Zero", "Set Morning of to 00:00", "morning of at 00:00. technically morning.", "pop"),

        // Setting labels
        e("auto_sync_7", "Sync Seven", "Tap the words Auto sync seven times", "auto sync tapped seven times. synced.", "pop"),
        e("sound_5", "Sound Five", "Tap Notification sound five times", "sound label tapped. beep.", "pop"),
        e("examrem_5", "Exam Bell", "Tap Exam reminders five times", "exam reminders tapped. focus.", "pop"),
        e("weekly_5", "Weekly Five", "Tap Weekly recap five times", "weekly recap tapped five times.", "pop"),
        e("digest_5", "Summary Five", "Tap Daily summary five times", "daily summary tapped five times.", "pop"),
        e("evening_5", "Evening Five", "Tap Evening check five times", "evening check tapped five times.", "pop"),

        // Settings buttons
        e("log_clear_3", "Log Clearer", "Clear the reminder log three times", "clear log x3. clean.", "pop"),
        e("log_refresh_5", "Log Refresher", "Refresh the reminder log five times", "refresh x5. still fresh.", "pop"),
        e("test_notif_5", "Test Tester", "Send a test reminder five times", "test reminder x5. it works.", "pop"),
        e("share_3", "Share Three", "Share open tasks three times", "share x3. tell the world.", "pop"),
        e("backup_5", "Backup Five", "Back up to Supabase five times", "backup x5. your data is safe.", "pop"),
        e("export_3", "Export Three", "Export a backup three times", "export x3. paper trail.", "pop"),
        e("import_3", "Import Three", "Tap Import backup three times", "import x3. feeding the inbox.", "pop"),

        // Exams and subjects
        e("exam_egg", "Egg Exam", "Add an exam called Egg", "an exam called Egg. good luck.", "pop"),
        e("exam_lunch", "Lunch Exam", "Add an exam called Lunch", "lunch exam. finally, a tasty test.", "pop"),
        e("subject_sleep", "Sleep Subject", "Add a subject called Sleep", "Sleep added as a subject. important one.", "pop"),
        e("subject_meme", "Meme Subject", "Add a subject called Meme", "Meme studies added. easy A.", "pop"),
        e("subject_recess", "Recess Subject", "Add a subject called Recess", "Recess added. best subject.", "play"),

        // Quick add magic words
        e("qa_egg", "Quick Egg", "Quick add the word egg", "quick egg. sunny side up.", "pop"),
        e("qa_easter", "Easter Quick", "Quick add 'easter egg'", "easter egg added to the pantry.", "confetti"),
        e("qa_secret", "Quick Secret", "Quick add the word secret", "secret? not anymore.", "arise"),
        e("qa_konami", "Quick Konami", "Quick add konami", "konami quick add. legend.", "arise"),
        e("qa_42", "Quick 42", "Quick add 42", "42 quick-added. the answer.", "levelup"),
        e("qa_pineapple", "Quick Pineapple", "Quick add pineapple", "pineapple quick add. sweet.", "spin"),
        e("qa_hello", "Quick Hello", "Quick add hello world", "hello world. classic.", "pop"),
        e("qa_homework", "Quick Homework", "Quick add the word homework", "you quick-added homework. brave.", "pop"),
        e("qa_nothing", "Quick Nothing", "Quick add nothing", "nothing added. zen.", "spin"),
        e("qa_sleep", "Quick Sleep", "Quick add sleep", "sleep quick-added. priority high.", "pop"),
        e("qa_pizza", "Quick Pizza", "Quick add pizza", "pizza quick-added. extra cheese.", "pop"),
        e("qa_banana", "Quick Banana", "Quick add banana", "banana quick-added. potassium.", "pop"),
        e("qa_pally", "Quick Pally", "Quick add pally", "pally says hi.", "levelup"),
        e("qa_kotlin", "Quick Kotlin", "Quick add kotlin", "Kotlin quick add. fun fact: it is fun.", "levelup"),
        e("qa_android", "Quick Android", "Quick add android", "android quick add. robot approved.", "levelup"),
        e("qa_giza", "Quick Giza", "Quick add giza", "Giza quick add. pyramids nod.", "pop"),
        e("qa_cairo", "Quick Cairo", "Quick add cairo", "Cairo quick add. traffic included.", "pop"),
        e("qa_westconnect", "Quick WestConnect", "Quick add westconnect", "WestConnect squad. respect.", "levelup"),
        e("qa_ace", "Quick Ace", "Quick add ace", "Ace quick add. ace serve.", "levelup"),

        // Search magic words
        e("search_egg", "Search Egg", "Search for egg", "the search bar hides eggs too.", "pop"),
        e("search_secret", "Search Secret", "Search for secret", "secret search. nothing is hidden.", "pop"),
        e("search_konami", "Search Konami", "Search for konami", "konami search. almost a cheat code.", "pop"),
        e("search_42", "Search 42", "Search for 42", "searching 42. answer pending.", "pop"),
        e("search_pineapple", "Search Pineapple", "Search for pineapple", "pineapple search. tropical.", "spin"),
        e("search_pally", "Search Pally", "Search for pally", "pally search. hello.", "pop"),
        e("search_q", "Search ???", "Search for ???", "question marks everywhere.", "glitch"),

        // Task titles
        e("title_egg", "Egg Task", "Save a task called Egg", "a task called Egg. what came first?", "pop"),
        e("title_test", "Test Task", "Save a task called Test", "test task saved. it passed.", "pop"),
        e("title_q", "Question Task", "Save a task called ???", "task named ???. mysterious.", "glitch"),
        e("title_pizza", "Pizza Task", "Save a task called Pizza", "pizza task saved. due: now.", "pop"),

        // Egg log
        e("egglog_count_3", "Counter Three", "Tap the egg counter in Egg log three times", "the counter counted three taps.", "pop"),
        e("egglog_hint_5", "Hint Hint", "Five taps on today's hint in Egg log", "hint hint. another hint.", "pop"),
        e("egglog_hidden_7", "Curiosity", "Seven taps on a ??? slot", "curiosity: 100. patience: pending.", "spin"),
        e("egglog_found_10", "Collector", "Ten taps on a found egg row", "collector mode: engaged.", "levelup"),

        // Misc
        e("fab_long", "Plus Hold", "Hold the + button", "the plus has a secret.", "arise"),
        e("splash_3", "Splash Tap", "Tap the splash three times fast", "you tapped the splash. built different.", "arise")
    )

    private val map: Map<String, Egg> = ALL.associateBy { it.id }
    fun byId(id: String): Egg? = map[id]
    val TOTAL: Int get() = ALL.size
}

object EggStore {
    private fun sp(c: Context) = c.getSharedPreferences("homework_eggs", Context.MODE_PRIVATE)

    fun foundMap(c: Context): Map<String, String> {
        val raw = sp(c).getString("found", "") ?: ""
        val out = LinkedHashMap<String, String>()
        if (raw.isBlank()) return out
        try {
            val o = JSONObject(raw)
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = o.optString(k, "")
                if (v.isNotEmpty()) out[k] = v
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun foundIds(c: Context): Set<String> = foundMap(c).keys

    fun foundCount(c: Context): Int = foundIds(c).count { EggCatalog.byId(it) != null }

    fun mark(c: Context, id: String, now: Long = System.currentTimeMillis()): Boolean {
        if (EggCatalog.byId(id) == null) return false
        val map = foundMap(c).toMutableMap()
        if (map.containsKey(id)) return false
        map[id] = dayStamp(now)
        val o = JSONObject()
        for ((k, v) in map) o.put(k, v)
        sp(c).edit().putString("found", o.toString()).apply()
        return true
    }

    fun bump(c: Context, counter: String): Int {
        val s = sp(c)
        val n = s.getInt("c_" + counter, 0) + 1
        s.edit().putInt("c_" + counter, n).apply()
        return n
    }

    fun maxCounter(c: Context, counter: String, value: Int): Int {
        val s = sp(c)
        val cur = s.getInt("c_" + counter, 0)
        if (value > cur) {
            s.edit().putInt("c_" + counter, value).apply()
            return value
        }
        return cur
    }

    fun todayHint(c: Context, now: Long = System.currentTimeMillis()): Egg? {
        val found = foundIds(c)
        val pool = EggCatalog.ALL.filter { it.id !in found }
        if (pool.isEmpty()) return null
        val today = dayStamp(now)
        val s = sp(c)
        val savedDay = s.getString("hint_day", "") ?: ""
        val savedId = s.getString("hint_id", "") ?: ""
        val savedEgg = EggCatalog.byId(savedId)
        if (savedDay == today && savedEgg != null && savedId !in found) return savedEgg
        val hinted = s.getStringSet("hinted", emptySet()) ?: emptySet()
        val fresh = pool.filter { it.id !in hinted }
        val candidates = if (fresh.isEmpty()) pool else fresh
        val dayNum = (startOfDay(now) / 86400000L).toInt()
        val idx = ((dayNum % candidates.size) + candidates.size) % candidates.size
        val pick = candidates[idx]
        s.edit()
            .putString("hint_day", today)
            .putString("hint_id", pick.id)
            .putStringSet("hinted", hinted + pick.id)
            .apply()
        return pick
    }
}

data class EggBanner(val text: String, val id: Long)
data class FxEvent(val kind: String, val title: String, val sub: String, val id: Long = System.nanoTime())
data class EggDialog(val title: String, val body: String, val id: Long = System.nanoTime())

object EggFx {
    var rev by mutableStateOf(0)
    var banner by mutableStateOf<EggBanner?>(null)
    var fx by mutableStateOf<FxEvent?>(null)
    var dialog by mutableStateOf<EggDialog?>(null)

    fun say(text: String) {
        banner = EggBanner(text, System.nanoTime())
    }
}

object EggHub {
    fun collect(ctx: Context, id: String, msg: String? = null): Boolean {
        val e = EggCatalog.byId(id) ?: return false
        if (!EggStore.mark(ctx, id)) return false
        EggFx.rev++
        val n = EggStore.foundCount(ctx)
        EggFx.say("\uD83E\uDD5A " + e.name + "  \u00b7  " + n + "/" + EggCatalog.TOTAL + (if (msg != null) "  \u2014  " + msg else ""))
        play(ctx, e.fx, fxTitle(e.fx), msg ?: e.quip)
        return true
    }

    fun play(ctx: Context, kind: String, title: String, sub: String) {
        EggFx.fx = FxEvent(kind, title, sub)
        if (Prefs.sound(ctx)) eggSound(kind)
        eggVibrate(ctx, kind)
    }

    private fun fxTitle(kind: String): String = when (kind) {
        "arise" -> "ARISE"
        "levelup" -> "LEVEL UP"
        "goal" -> "GOAL!"
        "play" -> "RALLY!"
        "wish" -> "MAKE A WISH"
        "birthday" -> "HAPPY BIRTHDAY"
        "spin" -> "WHOOSH"
        "confetti" -> "EGG FOUND"
        "glitch" -> "?!?"
        else -> "+1 EGG"
    }

    fun tap(ctx: Context, counter: String, thresholds: List<Pair<Int, String>>): Int {
        val n = EggStore.bump(ctx, counter)
        for ((th, id) in thresholds) if (n >= th) collect(ctx, id)
        return n
    }

    fun logoTap(ctx: Context) {
        val n = EggStore.bump(ctx, "logo_tap")
        when (n) {
            1 -> collect(ctx, "logo_1")
            3 -> collect(ctx, "logo_3")
            5 -> collect(ctx, "logo_5")
            7 -> collect(ctx, "logo_7")
            10 -> if (collect(ctx, "logo_10")) EggFx.dialog = EggDialog("SECRET BASE", "Welcome to the badge's secret room.\n\nHouse rules:\n1. Homework first.\n2. Eggs second.\n3. There is no rule 3.")
            13 -> collect(ctx, "logo_13")
            17 -> collect(ctx, "logo_17")
            21 -> collect(ctx, "logo_21")
            28 -> if (collect(ctx, "logo_28")) EggFx.dialog = EggDialog("28 AUGUST", "The badge remembers.\n\nA very important date.\nBirthday mode: unlocked.")
            42 -> if (collect(ctx, "logo_42")) EggFx.dialog = EggDialog("42", "The answer to life, the universe and homework.")
            50 -> collect(ctx, "logo_50")
        }
        if (n > 50 && n % 50 == 0) EggFx.say("Still tapping? Legend.")
    }

    fun logoLong(ctx: Context) {
        if (collect(ctx, "logo_long")) {
            EggFx.dialog = EggDialog("BADGE SECRET", "You held the badge.\n\nSecret dev note:\nThis app was built one version at a time, late at night.\nThe badge respects that.")
        }
    }

    fun titleTap(ctx: Context) {
        val n = EggStore.bump(ctx, "title_tap")
        when (n) {
            3 -> collect(ctx, "title_3")
            5 -> collect(ctx, "title_5")
            10 -> if (collect(ctx, "title_10")) EggFx.dialog = EggDialog("THE TITLE", "Homework Inbox says hi.\n\nPlease keep tapping gently.")
        }
    }

    fun titleLong(ctx: Context) {
        if (collect(ctx, "title_long")) {
            EggFx.dialog = EggDialog("THE TITLE SPEAKS", "Homework Inbox has feelings too.\n\nIt has carried every task since day one.\nBe nice to it.")
        }
    }

    fun subtitleTap(ctx: Context) {
        val n = EggStore.bump(ctx, "subtitle_tap")
        when (n) {
            3 -> collect(ctx, "subtitle_3")
            10 -> collect(ctx, "subtitle_10")
        }
    }

    fun syncTap(ctx: Context) {
        val n = EggStore.bump(ctx, "sync_tap")
        if (n == 10) collect(ctx, "sync_10")
    }

    fun syncLong(ctx: Context) {
        collect(ctx, "sync_long", "Sync holds a secret: it works best when you let it finish.")
    }

    fun hintTap(ctx: Context) {
        val n = EggStore.bump(ctx, "hint_tap")
        if (n == 7) collect(ctx, "hint_card_7")
    }

    fun hintLong(ctx: Context) {
        collect(ctx, "hint_card_long")
    }

    fun weekTap(ctx: Context) {
        val n = EggStore.bump(ctx, "week_tap")
        when (n) {
            10 -> collect(ctx, "week_10")
            25 -> collect(ctx, "week_25")
            50 -> collect(ctx, "week_50")
        }
    }

    fun counterTap(ctx: Context) {
        val n = EggStore.bump(ctx, "counter_tap")
        if (n == 3) collect(ctx, "counter_3")
    }

    fun emptyInbox(ctx: Context) {
        if (EggStore.bump(ctx, "empty_inbox") == 5) collect(ctx, "empty_inbox_5")
    }

    fun emptyTap(ctx: Context) {
        if (EggStore.bump(ctx, "empty_tap") == 7) collect(ctx, "empty_tap_7")
    }

    fun emptyToday(ctx: Context) {
        if (EggStore.bump(ctx, "empty_today") == 5) collect(ctx, "empty_today_5")
    }

    fun emptyArchive(ctx: Context) {
        if (EggStore.bump(ctx, "empty_archive") == 5) collect(ctx, "empty_archive_5")
    }

    fun sectionTap(ctx: Context) {
        if (EggStore.bump(ctx, "section_tap") == 10) collect(ctx, "section_10")
    }

    fun sectionLong(ctx: Context) {
        if (EggStore.bump(ctx, "section_long") == 3) collect(ctx, "section_long_3")
    }

    fun noDateTap(ctx: Context) {
        if (EggStore.bump(ctx, "nodate_tap") == 5) collect(ctx, "section_nodate_5")
    }

    fun tabTap(ctx: Context, index: Int) {
        val id = when (index) {
            0 -> "tab_inbox"
            1 -> "tab_today"
            2 -> "tab_stats"
            else -> "tab_settings"
        }
        val n = EggStore.bump(ctx, "tab_tap_" + index)
        if (n == 5) collect(ctx, id + "_5")
        if (n == 10) collect(ctx, id + "_10")
    }

    fun tabLong(ctx: Context, index: Int) {
        val id = when (index) {
            0 -> "tab_long_inbox"
            1 -> "tab_long_today"
            2 -> "tab_long_stats"
            else -> "tab_long_settings"
        }
        collect(ctx, id)
    }

    fun searchWord(ctx: Context, raw: String) {
        val w = raw.trim().lowercase(Locale.US)
        val id = when (w) {
            "egg" -> "search_egg"
            "secret" -> "search_secret"
            "konami" -> "search_konami"
            "42" -> "search_42"
            "pineapple" -> "search_pineapple"
            "pally" -> "search_pally"
            "???" -> "search_q"
            else -> null
        }
        if (id != null) collect(ctx, id)
    }

    fun quickWord(ctx: Context, raw: String): Boolean {
        val w = raw.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        val id = when (w) {
            "egg" -> "qa_egg"
            "easter egg" -> "qa_easter"
            "secret" -> "qa_secret"
            "konami" -> "qa_konami"
            "42" -> "qa_42"
            "pineapple" -> "qa_pineapple"
            "hello world" -> "qa_hello"
            "homework" -> "qa_homework"
            "nothing" -> "qa_nothing"
            "sleep" -> "qa_sleep"
            "pizza" -> "qa_pizza"
            "banana" -> "qa_banana"
            "pally" -> "qa_pally"
            "kotlin" -> "qa_kotlin"
            "android" -> "qa_android"
            "giza" -> "qa_giza"
            "cairo" -> "qa_cairo"
            "westconnect" -> "qa_westconnect"
            "ace" -> "qa_ace"
            else -> null
        }
        if (id == null) return false
        if (!collect(ctx, id)) EggFx.say("That one is already in your egg log")
        return true
    }

    fun taskTitle(ctx: Context, raw: String) {
        val w = raw.trim().lowercase(Locale.US)
        val id = when (w) {
            "egg" -> "title_egg"
            "test" -> "title_test"
            "???" -> "title_q"
            "pizza" -> "title_pizza"
            else -> null
        }
        if (id != null) collect(ctx, id)
    }

    fun taskCount(ctx: Context, count: Int) {
        val mx = EggStore.maxCounter(ctx, "tasks_max", count)
        if (mx >= 1) collect(ctx, "added_1")
        if (mx >= 10) collect(ctx, "added_10")
        if (mx >= 25) collect(ctx, "added_25")
        if (mx >= 50) collect(ctx, "added_50")
        if (mx >= 100) collect(ctx, "added_100")
    }

    fun doneMilestones(ctx: Context) {
        val total = Prefs.totalDone(ctx)
        if (total >= 1) collect(ctx, "done_1")
        if (total >= 5) collect(ctx, "done_5")
        if (total >= 10) collect(ctx, "done_10")
        if (total >= 25) collect(ctx, "done_25")
        if (total >= 50) collect(ctx, "done_50")
        if (total >= 100) collect(ctx, "done_100")
        if (total >= 200) collect(ctx, "done_200")
        if (total >= 365) collect(ctx, "done_365")
        if (total >= 500) collect(ctx, "done_500")
        if (total >= 1000) collect(ctx, "done_1000")
        val st = streakDays(ctx, System.currentTimeMillis())
        if (st >= 3) collect(ctx, "streak_3")
        if (st >= 7) collect(ctx, "streak_7")
        if (st >= 14) collect(ctx, "streak_14")
        if (st >= 30) collect(ctx, "streak_30")
        if (st >= 100) collect(ctx, "streak_100")
    }

    fun timeEggs(ctx: Context, exams: List<Exam>) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val mon = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        if (h == 0) collect(ctx, "time_midnight")
        if (h == 3) collect(ctx, "time_3am")
        if (h == 6) collect(ctx, "time_6am")
        if (h == 11 && m == 11) collect(ctx, "time_1111")
        if (h == 12 && m == 12) collect(ctx, "time_1212")
        if (h == 12 && m == 34) collect(ctx, "time_1234")
        if (h == 13 && m == 37) collect(ctx, "time_1337")
        if (h == 4 && m == 20) collect(ctx, "time_420")
        if (dow == Calendar.FRIDAY && day == 13) collect(ctx, "time_fri13")
        if (mon == Calendar.AUGUST && day == 28) collect(ctx, "time_birthday")
        if (mon == Calendar.JANUARY && day == 1) collect(ctx, "time_newyear")
        if (mon == Calendar.FEBRUARY && day == 29) collect(ctx, "time_leap")
        if (dow == Calendar.FRIDAY || dow == Calendar.SATURDAY) collect(ctx, "time_weekend")
        if (h == 23 && m == 59) collect(ctx, "time_2359")
        if (h == 9 && m == 41) collect(ctx, "time_941")
        val todayStart = startOfDay(now)
        if (exams.any { startOfDay(it.at) == todayStart }) collect(ctx, "time_examday")
    }

    private fun eggSound(kind: String) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 75)
            val tones: List<Pair<Int, Int>> = when (kind) {
                "levelup" -> listOf(ToneGenerator.TONE_PROP_ACK to 90, ToneGenerator.TONE_PROP_BEEP2 to 140)
                "arise" -> listOf(ToneGenerator.TONE_PROP_BEEP to 120, ToneGenerator.TONE_PROP_ACK to 260)
                "goal" -> listOf(ToneGenerator.TONE_PROP_BEEP2 to 80, ToneGenerator.TONE_PROP_BEEP2 to 80, ToneGenerator.TONE_PROP_PROMPT to 220)
                "play" -> listOf(ToneGenerator.TONE_PROP_BEEP to 55, ToneGenerator.TONE_PROP_BEEP to 55, ToneGenerator.TONE_PROP_BEEP to 55, ToneGenerator.TONE_PROP_ACK to 120)
                "birthday" -> listOf(ToneGenerator.TONE_PROP_ACK to 100, ToneGenerator.TONE_PROP_ACK to 100, ToneGenerator.TONE_PROP_BEEP2 to 220)
                else -> listOf(ToneGenerator.TONE_PROP_BEEP to 60)
            }
            val h = Handler(Looper.getMainLooper())
            var at = 0L
            for ((tone, dur) in tones) {
                h.postDelayed({ try { tg.startTone(tone, dur) } catch (e: Exception) {} }, at)
                at += dur.toLong() + 30L
            }
            h.postDelayed({ try { tg.release() } catch (e: Exception) {} }, at + 250L)
        } catch (e: Exception) {
        }
    }

    private fun eggVibrate(ctx: Context, kind: String) {
        try {
            val pat = when (kind) {
                "arise" -> longArrayOf(0, 40, 60, 40, 60, 140)
                "levelup" -> longArrayOf(0, 30, 40, 70)
                "goal" -> longArrayOf(0, 30, 30, 30, 30, 90)
                "play" -> longArrayOf(0, 20, 50, 20)
                "birthday" -> longArrayOf(0, 35, 50, 35, 50, 110)
                else -> longArrayOf(0, 25)
            }
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
            }
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createWaveform(pat, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(pat, -1)
                }
            }
        } catch (e: Exception) {
        }
    }
}
