package app.hod.core

import app.hod.data.Lang
import app.hod.data.Settings
import app.hod.domain.HabitState
import app.hod.domain.HabitType
import app.hod.domain.Quote
import app.hod.domain.Rank
import app.hod.domain.Recovery
import app.hod.domain.Reward
import app.hod.domain.Shamsi
import app.hod.domain.Template
import app.hod.domain.weekIndex
import java.time.LocalDate
import java.time.LocalTime

/**
 * Every line of text in the app, in both languages side by side.
 *
 * Widgets, notifications and the UI follow the language chosen inside the app
 * rather than the phone's, so this is plain Kotlin instead of string resources.
 */
class Strings(val lang: Lang, private val localDigits: Boolean = true, private val shamsi: Boolean = true) {
    constructor(s: Settings) : this(s.lang, s.localDigits, s.shamsi)

    val rtl = lang == Lang.PS
    private fun t(ps: String, en: String) = if (lang == Lang.PS) ps else en

    // region Numbers and dates

    fun num(text: String): String {
        if (!rtl || !localDigits) return text
        return buildString(text.length) {
            for (ch in text) append(if (ch in '0'..'9') '۰' + (ch - '0') else ch)
        }
    }

    fun num(n: Int): String = num(n.toString())
    fun percent(fraction: Float): String = num((fraction * 100).toInt().toString()) + if (rtl && localDigits) "٪" else "%"
    fun money(amount: Double): String = num("%,d".format(java.util.Locale.ROOT, amount.toLong()))

    fun clock(minuteOfDay: Int): String = num("%02d:%02d".format(java.util.Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60))
    fun hms(seconds: Long): String =
        num("%02d:%02d:%02d".format(java.util.Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60))

    /** Pashto takes the singular after one only; everything else is plural. */
    fun daysWord(n: Int) = if (n == 1) t("ورځ", "day") else t("ورځې", "days")
    fun days(n: Int) = "${num(n)} ${daysWord(n)}"
    fun daysLeft(n: Int) = t("${days(n)} پاتې", "${days(n)} left")
    fun ofDays(n: Int) = t("له ${num(n)} ورځو څخه", "of ${num(n)} days")
    fun dayN(n: Int) = t("${num(n)}مه ورځ", "Day ${num(n)}")

    private val shamsiMonths = listOf("وری", "غویی", "غبرګولی", "چنګاښ", "زمری", "وږی", "تله", "لړم", "لیندۍ", "مرغومی", "سلواغه", "کب")
    private val shamsiMonthsEn = listOf("Hamal", "Sawr", "Jawza", "Saratan", "Asad", "Sunbula", "Mizan", "Aqrab", "Qaws", "Jadi", "Dalw", "Hut")
    private val months = listOf("جنوري", "فبروري", "مارچ", "اپرېل", "مۍ", "جون", "جولای", "اګست", "سپتمبر", "اکتوبر", "نومبر", "دسمبر")
    private val monthsEn = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val weekdays = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    private val weekdaysEn = listOf("Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

    fun weekday(day: Long) = weekday(weekIndex(day))
    fun weekday(index: Int) = if (rtl) weekdays[index] else weekdaysEn[index]
    fun weekdayShort(index: Int) = if (rtl) listOf("ش", "ی", "د", "س", "چ", "پ", "ج")[index] else weekdaysEn[index].take(1)

    fun dayOfMonth(day: Long): String =
        num(if (shamsi) Shamsi.fromEpochDay(day).day else LocalDate.ofEpochDay(day).dayOfMonth)

    fun date(day: Long, year: Boolean = true): String {
        val (d, m, y) = if (shamsi) Shamsi.fromEpochDay(day).let { Triple(it.day, monthName(it.month), it.year) }
        else LocalDate.ofEpochDay(day).let { Triple(it.dayOfMonth, monthName(it.monthValue), it.year) }
        return num(if (year) "$d $m $y" else "$d $m")
    }

    private fun monthName(m: Int) = when {
        shamsi -> if (rtl) shamsiMonths[m - 1] else shamsiMonthsEn[m - 1]
        else -> if (rtl) months[m - 1] else monthsEn[m - 1]
    }

    fun fullDate(day: Long) = weekday(day) + t("، ", ", ") + date(day)

    /** First day, title and length of the calendar month [offset] months away from [today]. */
    fun month(today: Long, offset: Int): Triple<Long, String, Int> {
        if (shamsi) {
            val s = Shamsi.fromEpochDay(today)
            val index = s.year * 12 + s.month - 1 + offset
            val y = Math.floorDiv(index, 12)
            val m = Math.floorMod(index, 12) + 1
            return Triple(Shamsi.toEpochDay(y, m, 1), "${monthName(m)} ${num(y)}", Shamsi.monthLength(y, m))
        }
        val first = LocalDate.ofEpochDay(today).withDayOfMonth(1).plusMonths(offset.toLong())
        return Triple(first.toEpochDay(), "${monthName(first.monthValue)} ${num(first.year)}", first.lengthOfMonth())
    }

    // endregion
    // region Content helpers

    fun quote(q: Quote) = t(q.ps, q.en)
    fun source(q: Quote) = t(q.sourcePs.orEmpty(), q.sourceEn.orEmpty()).ifEmpty { null }
    fun name(x: Template) = t(x.ps, x.en)
    fun unit(x: Template) = t(x.unitPs, x.unitEn)
    fun text(x: Recovery) = t(x.ps, x.en)

    fun milestone(days: Int): String = when (days) {
        1 -> t("لومړی ګام", "First step")
        3 -> t("ټینګ پیل", "Strong start")
        7 -> t("یوه اوونۍ", "One week")
        14 -> t("دوه اوونۍ", "Two weeks")
        21 -> t("درې اوونۍ", "Three weeks")
        30 -> t("یوه میاشت", "One month")
        40 -> t("چله پوره شوه", "The forty")
        60 -> t("دوه میاشتې", "Two months")
        90 -> t("درې میاشتې", "Three months")
        100 -> t("سل ورځې", "One hundred")
        180 -> t("نیم کال", "Half a year")
        270 -> t("نهه میاشتې", "Nine months")
        365 -> t("یو کال", "One year")
        500 -> t("پنځه سوه", "Five hundred")
        730 -> t("دوه کاله", "Two years")
        1000 -> t("زر ورځې", "One thousand")
        else -> days(days)
    }

    // endregion

    val app = t("هوډ", "Hod")
    val tagline = t("خپل عادت بدل کړه، خپل ژوند بدل کړه", "Change your habit, change your life")

    // Tabs
    val today = t("نن", "Today")
    val progress = t("پرمختګ", "Progress")
    val courage = t("روحیه", "Courage")
    val widgets = t("ویجټونه", "Widgets")
    val settings = t("ترتیبات", "Settings")

    // Common
    val done = t("سمه ده", "Done")
    val save = t("خوندي کول", "Save")
    val cancel = t("لغوه", "Cancel")
    val delete = t("ړنګول", "Delete")
    val edit = t("سمول", "Edit")
    val archive = t("ارشیف ته لېږل", "Archive")
    val unarchive = t("له ارشیفه راویستل", "Restore")
    val archived = t("ارشیف", "Archived")
    val share = t("شریکول", "Share")
    val back = t("شاته", "Back")
    val next = t("دوام", "Continue")
    val close = t("تړل", "Close")
    val add = t("نوی عادت", "New habit")
    val more = t("نور", "More")
    val on = t("فعال", "On")
    val off = t("بند", "Off")

    // Today
    fun hello(name: String, hour: Int): String {
        val base = when (hour) {
            in 4..10 -> t("سهار دې پخیر", "Good morning")
            in 11..15 -> t("ورځ دې پخیر", "Good day")
            in 16..19 -> t("ماښام دې پخیر", "Good evening")
            else -> t("شپه دې پخیر", "Good night")
        }
        return if (name.isBlank()) base else base + t("، ", ", ") + name
    }

    val quitting = t("پرېښودل", "Letting go")
    val building = t("خپلول", "Building")
    val emptyTitle = t("مزل دې له همدې ځایه پیلېږي", "Your journey starts here")
    val emptyBody = t("یو بد عادت پرېږده یا یو ښه عادت خپل کړه. هوډ به ورځې درسره شمېري.", "Let go of a bad habit or build a good one. Hod will count the days with you.")
    val addFirst = t("لومړی عادت جوړ کړه", "Create your first habit")
    fun streak(n: Int) = t("${days(n)} پرله‌پسې", "${days(n)} in a row")
    val noStreak = t("نن یې پیل کړه", "Start it today")
    fun nextStop(days: Int) = t("بل پړاو: ${milestone(days)}", "Next: ${milestone(days)}")
    fun countOf(n: Int, target: Int, unit: String) =
        t("${num(n)} له ${num(target)} $unit", "${num(n)} of ${num(target)} $unit").trim()
    val restDay = t("نن د دمې ورځ ده", "Rest day today")
    val allDone = t("نن دې ټول کارونه وکړل. شاباس!", "Everything is done today. Well done!")
    fun doneOf(a: Int, b: Int) = t("${num(a)} له ${num(b)} څخه بشپړ", "${num(a)} of ${num(b)} done")
    val sos = t("بېړنۍ مرسته", "Urge help")
    val markDone = t("وشو", "Done")
    val undo = t("بېرته اخیستل", "Undo")

    // Detail
    val cleanFor = t("پاک یې له", "Clean for")
    val journey = t("د مزل نقشه", "Journey map")
    val milestones = t("پړاوونه", "Milestones")
    val calendar = t("جنتري", "Calendar")
    val history = t("تېرې هڅې", "Past attempts")
    val myWhy = t("ولې دا کار کوم؟", "Why I am doing this")
    val current = t("اوسنی مزل", "Current run")
    val best = t("تر ټولو ښه", "Best")
    val goal = t("موخه", "Goal")
    val saved = t("سپما شوي پیسې", "Money saved")
    val winsLabel = t("ماتې شوي هوسونه", "Urges beaten")
    val totalDays = t("ټولې بریالۍ ورځې", "Total winning days")
    val attemptsLabel = t("هڅې", "Attempts")
    val streakLabel = t("پرله‌پسې", "Streak")
    fun started(day: Long) = t("پیل: ${date(day)}", "Started ${date(day)}")
    fun ends(day: Long) = t("پای: ${date(day)}", "Ends ${date(day)}")
    val islipped = t("ونه توانېدم، له سره پیلوم", "I slipped, start again")
    val recovery = t("بدن دې رغېږي", "Your body is healing")
    val recoverySource = t("سرچینه: د روغتیا نړیوال سازمان", "Source: World Health Organization")
    val changeGoal = t("موخه بدله کړه", "Change the goal")
    val deleteTitle = t("دا عادت ړنګ شي؟", "Delete this habit?")
    val deleteBody = t("ټولې ورځې، پړاوونه او تاریخ به د تل لپاره ړنګ شي.", "All its days, milestones and history will be gone for good.")
    val legendDone = t("بریالۍ", "Done")
    val legendMissed = t("پاتې شوې", "Missed")
    val legendToday = t("نن", "Today")
    val legendFuture = t("راتلونکې", "Ahead")
    val missedNote = t("پاتې شوې ورځ هېڅ نه پاکوي؛ یوازې مزل یوه ورځ اوږدوي.", "A missed day erases nothing. The road just grows by one day.")

    // Stages: what comes after a goal
    fun rank(r: Rank) = when (r) {
        Rank.NEW -> t("نوی مزل", "New journey")
        Rank.WAYFARER -> t("لاروی", "Wayfarer")
        Rank.STEADY -> t("ټینګ", "Steady")
        Rank.RESOLUTE -> t("هوډمن", "Resolute")
        Rank.BRAVE -> t("زړور", "Brave")
        Rank.STRONG -> t("پیاوړی", "Strong")
        Rank.VALIANT -> t("باتور", "Valiant")
        Rank.CHAMPION -> t("اتل", "Champion")
        Rank.HONOURED -> t("ویاړلی", "Honoured")
        Rank.PEERLESS -> t("بېساری", "Peerless")
        Rank.EVERLASTING -> t("تلپاتې", "Everlasting")
    }

    fun reward(r: Reward) = when (r) {
        Reward.SUNSET -> t("لمر پرېواته", "Sunset")
        Reward.AURORA -> t("شمالي رڼا", "Aurora")
        Reward.GOLD -> t("زرین", "Gold")
        Reward.STARS -> t("ستوري", "Stars")
    }

    fun stageN(n: Int) = when (n) {
        1 -> t("لومړۍ مرحله", "Stage 1")
        2 -> t("دوهمه مرحله", "Stage 2")
        3 -> t("درېیمه مرحله", "Stage 3")
        else -> t("${num(n)}مه مرحله", "Stage ${num(n)}")
    }

    val stageTitle = t("موخه دې بشپړه کړه!", "You met your goal!")
    fun stageBody(name: String, days: Int) = t("«$name» — ${days(days)}. دا پای نه دی؛ له دې ځایه نوی مزل پیلېږي.", "“$name” — ${days(days)}. This is not the end. A new road starts here.")
    val nextQuestion = t("بلې مرحلې ته دوام ورکړو؟", "Shall we go on to the next stage?")
    val nextStage = t("بله مرحله", "Next stage")
    val pickNext = t("بله مرحله وټاکه", "Pick the next stage")
    fun goFor(goal: Int) = t("${milestone(goal)}${if (milestone(goal) == days(goal)) "" else " (${days(goal)})"}", "${milestone(goal)}${if (milestone(goal) == days(goal)) "" else " (${days(goal)})"}")
    fun goForWhy(left: Int, rank: Rank) = t("${days(left)} نورې • د «${rank(rank)}» مرتبه", "${days(left)} more • the rank of ${rank(rank)}")
    fun aLittle(n: Int) = t("${days(n)} نورې", "${days(n)} more")
    fun aLittleWhy(goal: Int) = t("تر ${num(goal)} پورې، ورو خو ټینګ", "Up to ${num(goal)}, slow but steady")
    val endless = t("بې‌پایه مزل", "Endless road")
    val endlessWhy = t("موخه نشته؛ یوازې د خپل ریکارډ ماتول", "No goal, only your own record to beat")
    val otherWays = t("نورې لارې", "Other ways")
    val chooseOwn = t("خپله یې وټاکم", "Let me choose")
    val decideLater = t("وروسته پرېکړه کوم", "I'll decide later")
    val stillCounting = t("که څه ونه ټاکې هم، ورځې دې لا شمېرل کېږي.", "Your days keep counting even if you choose nothing.")
    fun past(n: Int) = t("له موخې ${days(n)} وړاندې", "${days(n)} past the goal")
    fun accept(goal: Int) = t("${num(goal)} ورځو ته ځم", "Go for ${num(goal)} days")
    fun accepted(goal: Int, left: Int) = t("نوې مرحله پیل شوه: ${days(goal)}. ${daysLeft(left)}.", "A new stage has begun: ${days(goal)}. ${daysLeft(left)}.")

    val newRecord = t("نوی ریکارډ!", "New record!")
    fun recordIn(n: Int) = t("ریکارډ ته ${days(n)}", "${days(n)} to your record")
    val rankLabel = t("مرتبه", "Rank")
    fun rankUp(r: Rank) = t("نوې مرتبه: ${rank(r)}", "New rank: ${rank(r)}")
    fun toRank(n: Int, r: Rank) = t("«${rank(r)}» ته ${days(n)}", "${days(n)} to ${rank(r)}")
    val ladder = t("د هوډ غر", "The mountain")
    val ladderBody = t("هره مرتبه د تل لپاره ستا ده؛ لغزش یې نه شي اخیستلای.", "Every rank is yours for good. A slip cannot take it away.")
    val youAreHere = t("دلته یې", "You are here")
    val start0 = t("له دې ځایه پیل", "Where it starts")
    val stagesBehind = t("بشپړې شوې مرحلې", "Stages completed")
    val summit = t("څوکه", "Summit")
    fun rewardOpens(r: Reward) = t("د «${reward(r)}» ویجټ بڼه", "The ${reward(r)} widget look")
    fun rewardOpen(r: Reward) = t("نوې بڼه خلاصه شوه: «${reward(r)}» ویجټ", "New look unlocked: ${reward(r)} widgets")
    fun rewardLocked(r: Reward) = t("«${reward(r)}» بڼه په ${num(r.days)} ورځو خلاصېږي", "${reward(r)} unlocks at ${num(r.days)} days")

    /** What lies just ahead: the record when it is closer than the next milestone. */
    fun lead(x: HabitState): String {
        val gap = x.toRecord
        return when {
            x.onRecord -> t("$newRecord بل: ${milestone(x.nextMilestone)}", "$newRecord Next: ${milestone(x.nextMilestone)}")
            gap != null && gap <= x.nextMilestone - x.run -> recordIn(gap)
            else -> nextStop(x.nextMilestone)
        }
    }

    /** How far the target is, or the question that waits for an answer. */
    fun ahead(x: HabitState) = if (x.choosing) pickNext else daysLeft(x.remaining)

    val weekGoal = t("د دې اوونۍ ننګونه", "This week's challenge")
    fun fullDays(n: Int) = if (n == 1) t("یوه بشپړه ورځ", "1 full day") else t("${num(n)} بشپړې ورځې", "${num(n)} full days")
    fun weekTarget(n: Int) = t("موخه: ${fullDays(n)}", "Target: ${fullDays(n)}")
    fun weekBefore(n: Int) = t("تېره اوونۍ: ${fullDays(n)}", "Last week: ${fullDays(n)}")
    val weekHow = t("هغه ورځ بشپړه ده چې ټول کارونه پکې وشي.", "A day is full when everything in it is done.")
    val weekMet = t("ننګونه دې وګټله!", "Challenge won!")
    fun weeksWon(n: Int) = t("${num(n)} اوونۍ پرله‌پسې", "${num(n)} weeks in a row")

    // Relapse
    val slipTitle = t("پروا نه کوي. بیا پاڅېږه.", "It's alright. Rise again.")
    fun slipBody(n: Int) = if (n > 0) t("${days(n)} دې وګټلې. هغه لا هم ستا دي او په تاریخ کې پاتې کېږي.", "You won ${days(n)}. They are still yours and stay in your history.")
    else t("هره هڅه یو درس دی. له سره یې پیل کړه.", "Every attempt is a lesson. Begin again.")
    val whatHappened = t("څه شي وهڅولې؟", "What set it off?")
    val triggers = if (rtl) listOf("فشار", "غوسه", "بېکاري", "ملګري", "خپګان", "ستړیا", "یوازېتوب", "عادت")
    else listOf("Stress", "Anger", "Boredom", "Friends", "Sadness", "Tiredness", "Loneliness", "Routine")
    val restart = t("له سره پیل", "Start again")
    val keepGoing = t("نه، دوام ورکوم", "No, I'm still going")
    val slipWhen = t("کله؟", "When?")
    val now = t("همدا اوس", "Just now")

    // SOS
    val breatheIn = t("ساه دننه", "Breathe in")
    val hold = t("ودرېږه", "Hold")
    val breatheOut = t("ساه بهر", "Breathe out")
    val sosTitle = t("دا څپه به تېره شي", "This wave will pass")
    val iWon = t("ما هوس مات کړ", "I beat the urge")
    val wonTitle = t("شاباس، زړوره!", "Well done, brave one!")
    fun wonBody(n: Int) = t("دا دې ${num(n)}مه بریا وه. هر ځل چې ټینګېږې، هوس کمزوری کېږي.", "That was victory number ${num(n)}. Each time you hold, the urge grows weaker.")
    val pickHabit = t("د کوم عادت پر وړاندې؟", "Which habit are you facing?")

    // Editor
    val newHabit = t("نوی عادت", "New habit")
    val editHabit = t("عادت سمول", "Edit habit")
    val quitType = t("بد عادت پرېږدم", "Quit a bad one")
    val buildType = t("ښه عادت خپلوم", "Build a good one")
    val chooseOne = t("یو یې وټاکه", "Pick one")
    val habitName = t("د عادت نوم", "Habit name")
    val look = t("بڼه", "Look")
    val howLong = t("څومره ورځې؟", "For how many days?")
    val goalHint = t("څېړنې ښيي چې نوی عادت په منځنۍ توګه په ۶۶ ورځو کې ځای نیسي.", "Research puts the average time to form a habit at about 66 days.")
    val startedAt = t("د پیل وخت", "Started")
    val startDate = t("نېټه", "Date")
    val startTime = t("ساعت", "Time")
    val whichDays = t("په کومو ورځو؟", "On which days?")
    val timesADay = t("په ورځ کې څو ځله؟", "How many times a day?")
    val unitLabel = t("واحد (لکه ګیلاس)", "Unit (e.g. glasses)")
    val reminders = t("یادونې", "Reminders")
    val addReminder = t("یادونه ورزیاته کړه", "Add a reminder")
    val whyHint = t("د خپلې کورنۍ، روغتیا یا ایمان لپاره…", "For my family, my health, my faith…")
    val costLabel = t("په ورځ کې لګښت", "Cost per day")
    val custom = t("بل", "Other")
    val everyDay = t("هره ورځ", "Every day")

    // Progress
    val thisWeek = t("دا اوونۍ", "This week")
    val consistency = t("ثبات", "Consistency")
    val last17 = t("وروستۍ ۱۷ اوونۍ", "Last 17 weeks")
    val badges = t("نښانونه", "Badges")
    val perHabit = t("هر عادت", "By habit")
    val less = t("لږ", "Less")
    val moreWord = t("ډېر", "More")
    val rate30 = t("د ۳۰ ورځو سلنه", "30-day rate")
    val noData = t("لا تر اوسه څه نشته. لومړی عادت جوړ کړه.", "Nothing here yet. Create your first habit.")
    val average = t("منځنی", "Average")

    // Courage
    val allQuotes = t("ټولې", "All")
    val favorites = t("خوښې", "Favorites")
    val faith = t("ایمان", "Faith")
    val noFavorites = t("لا دې کومه خبره نه ده خوښه کړې", "You have not liked a line yet")
    val swipe = t("پورته یې کش کړه", "Swipe up")

    // Widgets
    val addToHome = t("کور پاڼې ته یې ورزیاته کړه", "Add to Home Screen")
    val pinUnsupported = t("ستا لانچر دا نه مني. پر کور پاڼه ګوته ونیسه او «ویجټونه» وټاکه.", "Your launcher does not support this. Long-press the home screen and choose Widgets.")
    val widgetHabit = t("عادت", "Habit")
    val widgetStyle = t("بڼه", "Style")
    val widgetSizes = t("پر کور پاڼه یې وڅنډوه او کوچنی یا لوی یې کړه؛ ویجټ له هرې کچې سره خپله بڼه جوړوي.", "Resize any widget on the home screen, small or large. It redraws itself for the space it has.")
    val auto = t("خپلکار", "Automatic")
    val vivid = t("رنګین", "Vivid")
    val clear = t("شیشه", "Glass")
    val light = t("روښانه", "Light")
    val dark = t("تیاره", "Dark")
    val wCounter = t("د ورځو شمېرونکی", "Day counter")
    val wLive = t("ژوندی ساعت", "Live clock")
    val wCourage = t("د زړورتیا خبره", "Words of courage")
    val wToday = t("نننی لېست", "Today's list")
    val wJourney = t("د مزل نقشه", "Journey map")
    val wRings = t("د ورځې کړۍ", "Daily rings")
    val wWeek = t("اوونۍ", "Week")
    val wPill = t("کوچنی ساعت", "Mini clock")
    val wCounterD = t("ستا د ورځو شمېر په یوه کړۍ کې", "Your day count inside a ring")
    val wLiveD = t("ورځې، ساعتونه او ثانیې ژوندۍ حرکت کوي", "Days, hours and seconds, ticking live")
    val wCourageD = t("هر څو ساعته نوې خبره؛ په ګوته یې بدله کړه", "A new line every few hours; tap to change")
    val wTodayD = t("کارونه له کور پاڼې په نښه کړه", "Check things off from the home screen")
    val wJourneyD = t("له لومړۍ ورځې تر پایه هره ورځ یو مربع", "Every day from start to finish, one square each")
    val wRingsD = t("د ټولو عادتونو نننی پرمختګ", "Today's progress across your habits")
    val wWeekD = t("د اوونۍ اوه ورځې او د «وشو» تڼۍ", "Seven days and a done button")
    val wPillD = t("کوچنی، خو تل ژوندی", "Small, but always alive")
    val noHabitWidget = t("یو عادت جوړ کړه", "Create a habit")
    val widgetReady = t("ویجټ ورزیات شو", "Widget added")

    // Always active
    val always = t("تل فعال", "Always active")
    val alwaysOk = t("هر څه سم دي. ویجټونه دې نه ویدېږي.", "All good. Your widgets will not fall asleep.")
    fun alwaysFix(n: Int) = t("${num(n)} شیان سمول غواړي", "${num(n)} things need attention")
    val alwaysIntro = t("ځینې ټیلیفونونه د بټرۍ د سپما لپاره اپونه ویده کوي. دا څو ګامونه ډاډ درکوي چې ویجټونه، شمېرونکی او یادونې تل کار کوي.", "Some phones put apps to sleep to save battery. These steps make sure your widgets, counter and reminders never stop.")
    val pNotif = t("خبرتیاوې", "Notifications")
    val pNotifD = t("د یادونو او زړورتیا خبرو لپاره", "For reminders and words of courage")
    val pBattery = t("د بټرۍ محدودیت لرې کول", "Unrestricted battery")
    val pBatteryD = t("چې سیستم اپ ویده نه کړي", "So the system does not put the app to sleep")
    val pExact = t("دقیق وخت", "Exact timing")
    val pExactD = t("چې ورځ پر خپل وخت واوړي", "So the day turns over on time")
    val pGuard = t("ژوندۍ خبرتیا", "Live notification")
    val pGuardD = t("د ورځو شمېر تل په خبرتیاوو کې ښکاري او اپ ویښ ساتي", "Keeps your count in the notification shade and the app awake")
    val pAutostart = t("خپلکار پیل", "Autostart")
    fun pAutostartD(brand: String) = t("په $brand ټیلیفونونو کې دا هم فعال کړه", "Turn this on too on $brand phones")
    val pBackground = t("د شالید محدودیت", "Background limits")
    val pBackgroundD = t("اپ باید په شالید کې بند نه وي", "The app must not be restricted in the background")
    val fix = t("سمول", "Fix")
    val open = t("پرانیستل", "Open")
    fun lastBeat(min: Int) = if (min < 1) t("ویجټونه همدا اوس تازه شول", "Widgets refreshed just now")
    else t("ویجټونه ${num(min)} دقیقې مخکې تازه شول", "Widgets refreshed ${num(min)} min ago")
    val refreshNow = t("ټول ویجټونه تازه کړه", "Refresh all widgets")

    // Settings
    val yourName = t("ستا نوم", "Your name")
    val language = t("ژبه", "Language")
    val appearance = t("بڼه", "Appearance")
    val theme = t("رنګ", "Theme")
    val system = t("سیستم", "System")
    val glassLevel = t("د شیشې روڼوالی", "Liquid Glass")
    val glassClear = t("روڼ", "Clear")
    val glassTinted = t("رنګه", "Tinted")
    val digits = t("پښتو شمېرې (۱۲۳)", "Local digits")
    val shamsiCalendar = t("هجري شمسي جنتري", "Solar Hijri calendar")
    val haptics = t("لړزېدنه", "Haptics")
    val currency = t("د پیسو نښه", "Currency symbol")
    val messages = t("خبرې او یادونې", "Messages")
    val courageMessages = t("د زړورتیا خبرې", "Words of courage")
    val courageTimes = t("وختونه", "Times")
    val coach = t("هڅونې او ننګونې", "Encouragement and challenges")
    val coachD = t("بله مرحله، ریکارډ او د اوونۍ لنډیز؛ په ورځ کې تر یوې زیاته نه", "Next stage, records and a weekly recap, at most one a day")
    val eveningCheck = t("د ماښام یادونه", "Evening check-in")
    val eveningCheckD = t("که د ورځې کار پاتې وي", "If something is still undone")
    val quoteEvery = t("په ویجټ کې نوې خبره", "New line on widgets")
    fun everyHours(n: Int) = t("هر ${num(n)} ساعته", "Every ${num(n)} h")
    val data = t("معلومات", "Your data")
    val exportData = t("د معلوماتو بېک‌اپ", "Export a backup")
    val importData = t("بېک‌اپ بېرته راوستل", "Restore a backup")
    val exported = t("بېک‌اپ خوندي شو", "Backup saved")
    val imported = t("معلومات بېرته راغلل", "Backup restored")
    val importFailed = t("دا فایل د هوډ بېک‌اپ نه دی", "This file is not a Hod backup")
    val importTitle = t("بېک‌اپ راوستل شي؟", "Restore this backup?")
    val importBody = t("اوسني عادتونه به د بېک‌اپ پر عادتونو بدل شي.", "Your current habits will be replaced by the ones in the backup.")
    val restore = t("راوستل", "Restore")
    val about = t("د هوډ په اړه", "About Hod")
    val privacy = t("ستا ټول معلومات یوازې ستا په ټیلیفون کې دي. هېڅ انټرنیټ ته اړتیا نشته.", "Everything stays on your phone. Hod never uses the internet.")
    val version = t("نسخه", "Version")

    // Onboarding
    val ob1Title = t("ښه راغلې", "Welcome")
    val ob1Body = t("هوډ درسره ورځې شمېري، روحیه درکوي او تر پایه درسره روان وي.", "Hod counts your days, gives you courage, and walks with you to the end.")
    val ob1a = t("ورځې شمېري", "Counts the days")
    val ob1aD = t("له لومړۍ ثانیې تر وروستۍ ورځې", "From the first second to the last day")
    val ob1b = t("روحیه درکوي", "Gives you courage")
    val ob1bD = t("هره ورځ زړورې خبرې، او په سخته شېبه کې مرسته", "Brave words daily, and help in the hard moments")
    val ob1c = t("ژوندي ویجټونه", "Living widgets")
    val ob1cD = t("اته ښکلي ویجټونه چې نه ویدېږي", "Eight beautiful widgets that never sleep")
    val obNameTitle = t("څه دې بولم؟", "What should I call you?")
    val obNameBody = t("غواړم په نوم درسره خبرې وکړم. که نه غواړې، پرېږده یې.", "I'd like to speak to you by name. Leave it empty if you prefer.")
    val obPickTitle = t("له څه شي پیل کوې؟", "What will you start with?")
    val obPickBody = t("یو یا څو یې وټاکه. وروسته یې بدلولای شې.", "Pick one or more. You can change them later.")
    val obReadyTitle = t("ویجټونه دې ویښ وساته", "Keep your widgets awake")
    val start = t("هوډ مې وکړ", "I am resolved")

    // Celebration
    val celebrate = t("مبارک شه!", "Congratulations!")
    fun celebrateBody(name: String, days: Int) = t("«$name» — ${days(days)}. دا ستا د هوډ ګټه ده.", "“$name” — ${days(days)}. Your resolve earned this.")
    val goOn = t("مخ پر وړاندې", "Onward")

    // Notifications
    val chReminders = t("د عادتونو یادونې", "Habit reminders")
    val chCourage = t("د زړورتیا خبرې", "Words of courage")
    val chMilestones = t("پړاوونه", "Milestones")
    val chGuard = t("ژوندی شمېرونکی", "Live counter")
    val snooze = t("وروسته", "Later")
    fun remindBuild(name: String) = t("د «$name» وخت دی", "Time for “$name”")
    fun remindQuit(name: String, days: Int) = t("$name — ${days(days)}", "$name — ${days(days)}")
    fun milestoneTitle(days: Int) = t("${milestone(days)} — مبارک شه!", "${milestone(days)} — congratulations!")
    fun chooseTitle(name: String, days: Int) = t("$name — ${days(days)} بشپړې", "$name — ${days(days)} done")
    fun chooseBody(goal: Int) = t("$nextQuestion بل ځای: ${goFor(goal)}. ورځې دې لا شمېرل کېږي.", "$nextQuestion Next: ${goFor(goal)}. Your days are still counting.")
    fun recordTitle(left: Int) = t("خپل ریکارډ ته دې ${days(left)} پاتې دي", "${days(left)} to beat your record")
    fun recordBody(name: String, best: Int) = t("«$name»: تر ټولو ښه دې ${days(best)} وې. دا ځل ترې اوړې.", "“$name”: your best was ${days(best)}. This time you go past it.")
    fun recordDone(name: String, days: Int) = t("«$name» — ${days(days)}. تر نن مخکې دې دومره اوږد مزل نه و کړی.", "“$name” — ${days(days)}. You have never come this far before.")
    fun nearTitle(left: Int, target: Int) = t("«${milestone(target)}» ته یوازې ${days(left)}", "Only ${days(left)} to ${milestone(target)}")
    fun nearBody(name: String) = t("«$name» — نېږدې شوې. مه یې پرېږده.", "“$name” — you are close. Hold on.")
    val returnTitle = t("نن بیا پیل کړه", "Begin again today")
    fun returnBody(name: String) = t("«$name» تېر ځل پاتې شو. یو ځل پاتې کېدل عادت نه ماتوي؛ دوهم ځل یې مه پرېږده.", "“$name” was missed last time. One miss does not break a habit. Do not miss twice.")
    val weekTitle = t("ستا اوونۍ", "Your week")
    fun weekWonBody(done: Int, next: Int) = t("${fullDays(done)}. $weekMet د راتلونکې اوونۍ موخه: ${num(next)}.", "${fullDays(done)}. $weekMet Next week: ${num(next)}.")
    fun weekBody(done: Int, target: Int) = t("${num(done)} له ${num(target)} بشپړو ورځو. سبا نوې اوونۍ ده؛ له سره یې پیل کړه.", "${num(done)} of ${num(target)} full days. Tomorrow a new week begins.")
    val eveningTitle = t("ورځ لا پای ته نه ده رسېدلې", "The day is not over yet")
    fun eveningBody(names: String) = t("دا دې پاتې دي: $names", "Still to do: $names")
    fun guardTitle(name: String, days: Int) = "$name • ${days(days)}"
    val guardIdle = t("هوډ درسره دی", "Hod is with you")
    fun type(x: HabitType) = if (x == HabitType.QUIT) quitting else building

    fun time(t: LocalTime) = clock(t.hour * 60 + t.minute)
}
