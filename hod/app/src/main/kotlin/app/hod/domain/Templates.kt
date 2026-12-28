package app.hod.domain

class Template(
    val type: HabitType,
    val icon: String,
    val color: Int,
    val ps: String,
    val en: String,
    val target: Int = 1,
    val unitPs: String = "",
    val unitEn: String = "",
    val goal: Int = 40,
)

object Templates {
    private val Q = HabitType.QUIT
    private val B = HabitType.BUILD

    val all = listOf(
        Template(Q, "cigarette_slash", 7, "سګرټ پرېښودل", "Quit smoking", goal = 90),
        Template(Q, "leaf", 4, "نسوار پرېښودل", "Quit naswar", goal = 90),
        Template(Q, "device_mobile_slash", 1, "د ټولنیزو رسنیو کمول", "Less social media"),
        Template(Q, "smiley_angry", 6, "غوسه کابو کول", "Control anger"),
        Template(Q, "chat_circle_slash", 11, "غیبت پرېښودل", "Stop backbiting"),
        Template(Q, "moon_stars", 0, "ناوخته ویده کېدل پرېښودل", "Stop staying up late", goal = 30),
        Template(Q, "cookie", 5, "بوره او خواږه کمول", "Cut down on sugar"),
        Template(Q, "hamburger", 6, "فاسټ فوډ پرېښودل", "Quit fast food"),
        Template(Q, "game_controller", 9, "زیاتې لوبې پرېښودل", "Stop over-gaming"),
        Template(Q, "wallet", 3, "بې‌ځایه لګښت پرېښودل", "Stop overspending", goal = 30),
        Template(Q, "coffee", 10, "انرژي څښاک پرېښودل", "Quit energy drinks"),
        Template(Q, "prohibit", 7, "بل بد عادت", "Another bad habit"),

        Template(B, "mosque", 3, "پنځه وخته لمونځ", "Five daily prayers", 5, "لمونځونه", "prayers"),
        Template(B, "book_open_text", 4, "د قرآن کریم تلاوت", "Recite the Quran"),
        Template(B, "books", 0, "کتاب لوستل", "Read a book"),
        Template(B, "barbell", 7, "ورزش", "Exercise"),
        Template(B, "drop", 2, "اوبه څښل", "Drink water", 8, "ګیلاسونه", "glasses", 30),
        Template(B, "sun_horizon", 5, "وختي پاڅېدل", "Wake up early"),
        Template(B, "person_simple_walk", 4, "قدم وهل", "Go for a walk"),
        Template(B, "hands_praying", 9, "ذکر او دعا", "Dhikr and dua"),
        Template(B, "translate", 1, "ژبه زده کول", "Learn a language", goal = 100),
        Template(B, "heart", 8, "د مور او پلار پوښتنه", "Check on my parents"),
        Template(B, "note_pencil", 6, "ورځنۍ لیکنه", "Daily journal"),
        Template(B, "sparkle", 0, "بل ښه عادت", "Another good habit"),
    )
}

/** What the body does after the last cigarette (WHO fact sheet on tobacco cessation benefits). */
class Recovery(val hours: Double, val ps: String, val en: String)

val smokingRecovery = listOf(
    Recovery(1 / 3.0, "د زړه ضربان او د وینې فشار ښکته کېږي", "Heart rate and blood pressure drop"),
    Recovery(12.0, "په وینه کې د کاربن مونو اکسایډ کچه عادي کېږي", "Carbon monoxide in the blood returns to normal"),
    Recovery(24.0 * 14, "د وینې جریان ښه کېږي او سږي غوره کار کوي", "Circulation improves and lung function rises"),
    Recovery(24.0 * 30, "ټوخی او ساه لنډي کمېږي", "Coughing and shortness of breath decrease"),
    Recovery(24.0 * 365, "د زړه د ناروغۍ خطر د سګرټ څکوونکي نیمایي ته راټیټېږي", "Risk of coronary heart disease is about half a smoker's"),
)
