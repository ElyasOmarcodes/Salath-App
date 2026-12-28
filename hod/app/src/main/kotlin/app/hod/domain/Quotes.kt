package app.hod.domain

enum class Mood { COURAGE, QUIT, BUILD, FAITH, SLIP, URGE, MORNING, EVENING }

class Quote(
    val mood: Mood,
    val ps: String,
    val en: String,
    val sourcePs: String? = null,
    val sourceEn: String? = null,
)

object Quotes {
    private fun c(ps: String, en: String) = Quote(Mood.COURAGE, ps, en)
    private fun q(ps: String, en: String) = Quote(Mood.QUIT, ps, en)
    private fun b(ps: String, en: String) = Quote(Mood.BUILD, ps, en)
    private fun proverb(ps: String, en: String) = Quote(Mood.COURAGE, ps, en, "پښتو متل", "Pashto proverb")
    private fun f(ps: String, en: String, sPs: String, sEn: String) = Quote(Mood.FAITH, ps, en, sPs, sEn)

    val all: List<Quote> = listOf(
        proverb("غر که لوړ دی، په سر یې لار ده.", "However high the mountain, there is a path to its top."),
        c("هره لویه لار له یوه کوچني ګام پیلېږي. نن دې هغه ګام واخله.", "Every long road begins with one small step. Take it today."),
        q("دا هوس د څپې په څېر دی: راځي، لوړېږي او بېرته تېرېږي. ته غر یې.", "This craving is a wave: it comes, it rises, it passes. You are the mountain."),
        b("نن یې وکړه، که لږ هم وي. لږ له هېڅ نه ډېر دی.", "Do it today, even a little. A little is more than nothing."),
        f("بېشکه له سختۍ سره اساني ده.", "Indeed, with hardship comes ease.", "قرآن کریم ۹۴:۶", "Quran 94:6"),
        c("ته هغه څوک نه یې چې پرون وې؛ ته هغه څوک یې چې نن یې ټاکې.", "You are not who you were yesterday. You are who you choose to be today."),
        q("هر ځل چې بد عادت ته «نه» وايې، خپل ژوند ته «هو» وايې.", "Every time you say no to a bad habit, you say yes to your life."),
        c("زړورتیا دا نه ده چې ونه ډار شې؛ زړورتیا دا ده چې سره له ډاره مخکې لاړ شې.", "Courage is not the absence of fear. It is moving forward in spite of it."),
        b("زنځیر مه ماتوه؛ هره کړۍ یې ستا د زیار نښه ده.", "Don't break the chain. Every link is a mark of your effort."),
        proverb("څاڅکی څاڅکی سیند جوړېږي.", "Drop by drop, a river is made."),
        f("د الله په وړاندې تر ټولو غوره عمل هغه دی چې دوام ولري، که څه هم لږ وي.", "The deeds most beloved to Allah are the most consistent, even if they are few.", "حدیث — بخاري او مسلم", "Hadith — Bukhari & Muslim"),
        c("ستا اراده له هر عادت څخه غښتلې ده.", "Your will is stronger than any habit."),
        q("ته څه له لاسه نه ورکوې؛ ته خپله ازادي بېرته ګټې.", "You are not giving something up. You are winning your freedom back."),
        b("انګېزه دې پیلوي، خو عادت دې رسوي.", "Motivation starts you. Habit gets you there."),
        c("نن لږه سختي وګاله، سبا به ډېره ازادي ولرې.", "Bear a little hardship today and own a lot of freedom tomorrow."),
        c("خپل هوډ په کاڼي ولیکه، بهانې په اوبو.", "Write your resolve in stone and your excuses in water."),
        q("هره پاکه ورځ ستا د ځواک شاهده ده.", "Every clean day is a witness to your strength."),
        b("تخم نن کرل کېږي، سیوری یې سبا وي.", "The seed is sown today. Its shade comes tomorrow."),
        f("بېشکه الله له صبر کوونکو سره دی.", "Indeed, Allah is with the patient.", "قرآن کریم ۲:۱۵۳", "Quran 2:153"),
        c("کوچني خو پرله‌پسې ګامونه غرونه لنډوي.", "Small but steady steps shorten mountains."),
        q("هوس څو دقیقې وي، خو ویاړ یې کلونه پاتې کېږي.", "The urge lasts minutes. The pride lasts years."),
        b("هغه کار چې نن سخت ښکاري، له څلوېښتو ورځو وروسته به دې د ژوند برخه وي.", "What looks hard now will be part of your life after forty days."),
        c("ځان ته دې ژمنه هغسې وساته، لکه چې له خپل ډېر ګران کس سره یې ساتې.", "Keep your promise to yourself the way you keep it to someone you love."),
        c("اتل هغه نه دی چې هېڅ نه لوېږي؛ اتل هغه دی چې هر ځل بېرته پاڅېږي.", "A hero is not one who never falls, but one who rises every time."),
        q("زنځیرونه نن ماتېږي، خو د ازادۍ خوند یې تل پاتې کېږي.", "The chains break today. The taste of freedom lasts."),
        b("پنځه دقیقې پیل وکړه؛ پاتې به یې پخپله راشي.", "Start with five minutes. The rest will follow."),
        f("الله د هېڅ قوم حالت نه بدلوي، تر څو چې هغوی خپل ځانونه بدل نه کړي.", "Allah does not change the condition of a people until they change what is within themselves.", "قرآن کریم ۱۳:۱۱", "Quran 13:11"),
        c("ډېوه که وړه هم وي، تیاره ماتوي.", "Even a small lamp breaks the darkness."),
        proverb("صبر تریخ دی، خو مېوه یې خوږه ده.", "Patience is bitter, but its fruit is sweet."),
        q("هغه عادت چې ته یې کمزوری کولې، نن ستا په وړاندې کمزوری دی.", "The habit that once weakened you is now weak before you."),
        b("هره ورځ یو سلنه ښه والی، په کال کې نوی انسان جوړوي.", "One percent better each day makes a new person in a year."),
        c("چې هوډ وي، لار پیدا کېږي.", "Where there is resolve, a road appears."),
        c("راتلونکی دې د نننیو پرېکړو مېوه ده.", "Your future is the fruit of today's decisions."),
        q("یوازې د نن لپاره ټینګ شه. سبا به سبا ګورو.", "Stand firm just for today. Tomorrow can wait."),
        f("څوک چې پر الله توکل وکړي، هغه ورته بس دی.", "Whoever relies upon Allah, He is sufficient for him.", "قرآن کریم ۶۵:۳", "Quran 65:3"),
        b("ښه عادتونه خاموشه شتمني ده.", "Good habits are quiet wealth."),
        c("که ستړی شوې، دمه وکړه؛ خو لار مه پرېږده.", "If you are tired, rest. But do not leave the road."),
        q("بدن دې رغېږي، ذهن دې روښانه کېږي، زړه دې ارامېږي. دوام ورکړه.", "Your body heals, your mind clears, your heart settles. Keep going."),
        c("ونه د باد پر وړاندې په ریښو ولاړه وي؛ عادتونه ستا ریښې دي.", "A tree stands against the wind by its roots. Habits are your roots."),
        b("نظم د ازادۍ کیلي ده.", "Discipline is the key to freedom."),
        c("بریا ناڅاپه نه راځي؛ هره ورځ لږ لږ جوړېږي.", "Success does not arrive suddenly. It is built a little every day."),
        q("هغه لار چې پرېښې دې ده، بېرته پرې مه ګرځه؛ مخکې ښکلې منظرې دي.", "Don't turn back on the road you left. The better views are ahead."),
        f("غښتلی هغه نه دی چې بل راوپرځوي؛ غښتلی هغه دی چې د غوسې پر مهال ځان کابو کړي.", "The strong one is not he who overpowers others, but he who controls himself in anger.", "حدیث — بخاري او مسلم", "Hadith — Bukhari & Muslim"),
        c("هغه څه چې نن یې پالې، سبا به دې وپالي.", "What you nurture today will nurture you tomorrow."),
        c("ځنډ د ارمانونو غل دی.", "Delay is the thief of dreams."),
        b("کار نیمګړی مه پرېږده؛ ته پخپله د ځان شاهد یې.", "Don't leave it half done. You are your own witness."),
        c("ته مخکې هم سختې ورځې تېرې کړې دي؛ دا به هم تېره کړې.", "You have come through hard days before. You will come through this one."),
        c("اوسپنه په اور کې پخېږي، انسان په صبر کې.", "Iron is tempered in fire, a person in patience."),
        c("وړه بریا هم بریا ده؛ ولمانځه یې.", "A small win is still a win. Celebrate it."),
        c("خپل پرون ته مه ګوره چې وېروي دې؛ خپل سبا ته وګوره چې رابولي دې.", "Don't look at the yesterday that frightens you. Look at the tomorrow that calls you."),
        c("ته د خپل ژوند لیکوال یې؛ نننۍ پاڼه ښکلې ولیکه.", "You are the author of your life. Write today's page beautifully."),
        c("د بدلون تر ټولو ښه وخت همدا اوس دی.", "The best time to change is right now."),
        c("نړۍ هغه چا ته لار خوشې کوي چې پوهېږي چېرته ځي.", "The world makes way for those who know where they are going."),
        c("هره ورځ چې ټینګ پاتې کېږې، ستا نوی ځان پیاوړی کېږي.", "Every day you hold firm, the new you grows stronger."),
        c("که هېڅوک دې زیار نه ویني، ته خو یې وینې. همدا بس ده.", "If no one sees your effort, you do. That is enough."),
    )

    private val slip = listOf(
        Quote(Mood.SLIP, "لوېدل پای نه دی. هغه ورځې چې دې ګټلې دي، لا هم ستا دي.", "Falling is not the end. The days you won are still yours."),
        Quote(Mood.SLIP, "نوی پیل ماتې نه ده؛ تجربه ده.", "A fresh start is not defeat. It is experience."),
        Quote(Mood.SLIP, "پاڅېږه، دوړې دې وڅنډه او بیا روان شه.", "Get up, shake off the dust and walk on."),
        Quote(Mood.SLIP, "هر ځل چې له سره پیل کوې، له پخوا هوښیار یې.", "Each time you begin again, you are wiser than before."),
        f("د الله له رحمته مه نا امېده کېږئ.", "Do not despair of the mercy of Allah.", "قرآن کریم ۳۹:۵۳", "Quran 39:53"),
    )

    private val urge = listOf(
        Quote(Mood.URGE, "ودرېږه. ژوره ساه واخله. دا شېبه تېرېږي.", "Stop. Breathe deep. This moment passes."),
        Quote(Mood.URGE, "ته له دې شېبې لوی یې.", "You are bigger than this moment."),
        Quote(Mood.URGE, "یوازې لس دقیقې صبر وکړه؛ هوس به کمزوری شي.", "Wait just ten minutes. The urge will weaken."),
        Quote(Mood.URGE, "را یاد کړه چې ولې دې پیل کړی و.", "Remember why you started."),
        Quote(Mood.URGE, "یو ګیلاس اوبه وڅښه، ځای دې بدل کړه، یو ملګري ته زنګ ووهه.", "Drink some water, change your place, call a friend."),
        Quote(Mood.URGE, "نن چې ټینګ شوې، سبا به پر ځان ویاړې.", "Hold firm today and be proud tomorrow."),
        Quote(Mood.URGE, "هوس امر نه دی؛ یوازې یوه غوښتنه ده. ته یې ردولای شې.", "An urge is not an order. It is only a request, and you can refuse it."),
    )

    private val morning = listOf(
        Quote(Mood.MORNING, "سهار دې پخیر! نن یوه نوې پاڼه ده؛ ښه یې پیل کړه.", "Good morning! Today is a new page. Begin it well."),
        Quote(Mood.MORNING, "لمر هره ورځ له سره راخېژي؛ ته هم کولای شې.", "The sun rises anew each day. So can you."),
        Quote(Mood.MORNING, "نن یوازې یوه ورځ ده، خو ستا د ټول ژوند لوری ټاکي.", "Today is only one day, yet it sets the direction of your life."),
    )

    private val evening = listOf(
        Quote(Mood.EVENING, "نن که یو ګام هم مخکې تللی یې، بریالی یې.", "If you moved even one step today, you succeeded."),
        Quote(Mood.EVENING, "ارام ویده شه؛ نن دې له ځان سره ژمنه وساتله.", "Sleep in peace. You kept your promise today."),
        Quote(Mood.EVENING, "شپه د دمې لپاره ده؛ سبا ته بیا غښتلی راپاڅېږه.", "The night is for rest. Rise strong again tomorrow."),
    )

    fun pool(mood: Mood): List<Quote> = when (mood) {
        Mood.SLIP -> slip
        Mood.URGE -> urge
        Mood.MORNING -> morning
        Mood.EVENING -> evening
        else -> all.filter { it.mood == mood }
    }

    /** Lines that suit a habit: its own kind first, then the ones that fit anyone. */
    private val forQuit = all.filter { it.mood != Mood.BUILD }
    private val forBuild = all.filter { it.mood != Mood.QUIT }

    /** Stable for a given [slot], so every widget and screen showing that slot agrees. */
    fun at(slot: Long): Quote = all[Math.floorMod(slot, all.size)]

    fun forHabit(type: HabitType, slot: Long): Quote {
        val pool = if (type == HabitType.QUIT) forQuit else forBuild
        return pool[Math.floorMod(slot, pool.size)]
    }

    fun from(mood: Mood, slot: Long): Quote = pool(mood).let { it[Math.floorMod(slot, it.size)] }
}
