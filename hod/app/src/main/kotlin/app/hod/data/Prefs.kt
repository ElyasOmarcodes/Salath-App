package app.hod.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Lang { PS, EN }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val onboarded: Boolean = false,
    val name: String = "",
    val lang: Lang = Lang.PS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val localDigits: Boolean = true,
    val shamsi: Boolean = true,
    /** 0 = ultra clear glass, 1 = fully tinted. */
    val glass: Float = 0.5f,
    val haptics: Boolean = true,
    val currency: String = "؋",
    val courage: Boolean = true,
    val courageTimes: List<Int> = listOf(8 * 60, 17 * 60),
    val evening: Boolean = true,
    val eveningAt: Int = 21 * 60,
    /** Asks about the next stage, cheers for records and sums up the week. */
    val coach: Boolean = true,
    val coachAt: Int = 18 * 60 + 30,
    /** Keeps the live notification and its service running. */
    val guard: Boolean = true,
    /** How often widgets move on to the next line, in hours. */
    val quoteHours: Int = 6,
    val favorites: Set<Int> = emptySet(),
)

/** Settings are read synchronously by widgets and receivers, so they live in SharedPreferences. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val settings: StateFlow<Settings> = state.asStateFlow()
    val current: Settings get() = state.value

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(state.value)
        if (next == state.value) return
        state.value = next
        sp.edit {
            putBoolean("onboarded", next.onboarded)
            putString("name", next.name)
            putString("lang", next.lang.name)
            putString("theme", next.theme.name)
            putBoolean("digits", next.localDigits)
            putBoolean("shamsi", next.shamsi)
            putFloat("glass", next.glass)
            putBoolean("haptics", next.haptics)
            putString("currency", next.currency)
            putBoolean("courage", next.courage)
            putString("courageTimes", next.courageTimes.joinToString(","))
            putBoolean("evening", next.evening)
            putInt("eveningAt", next.eveningAt)
            putBoolean("coach", next.coach)
            putInt("coachAt", next.coachAt)
            putBoolean("guard", next.guard)
            putInt("quoteHours", next.quoteHours)
            putString("favorites", next.favorites.joinToString(","))
        }
    }

    private fun read(): Settings {
        val d = Settings()
        fun ints(key: String): List<Int>? =
            sp.getString(key, null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
        return Settings(
            onboarded = sp.getBoolean("onboarded", d.onboarded),
            name = sp.getString("name", d.name)!!,
            lang = enumOr(sp.getString("lang", null), d.lang),
            theme = enumOr(sp.getString("theme", null), d.theme),
            localDigits = sp.getBoolean("digits", d.localDigits),
            shamsi = sp.getBoolean("shamsi", d.shamsi),
            glass = sp.getFloat("glass", d.glass).coerceIn(0f, 1f),
            haptics = sp.getBoolean("haptics", d.haptics),
            currency = sp.getString("currency", d.currency)!!,
            courage = sp.getBoolean("courage", d.courage),
            courageTimes = ints("courageTimes") ?: d.courageTimes,
            evening = sp.getBoolean("evening", d.evening),
            eveningAt = sp.getInt("eveningAt", d.eveningAt),
            coach = sp.getBoolean("coach", d.coach),
            coachAt = sp.getInt("coachAt", d.coachAt),
            guard = sp.getBoolean("guard", d.guard),
            quoteHours = sp.getInt("quoteHours", d.quoteHours).coerceIn(1, 24),
            favorites = ints("favorites")?.toSet() ?: d.favorites,
        )
    }

    /** The most days any habit ever reached. Looks earned with it stay open even if the habit is deleted. */
    var topDays: Int
        get() = sp.getInt("topDays", 0)
        set(value) { if (value > topDays) sp.edit { putInt("topDays", value) } }

    /** The last instant whose scheduled events have been handled. */
    var lastTick: Long
        get() = sp.getLong("lastTick", 0L)
        set(value) = sp.edit { putLong("lastTick", value) }
}

inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback
