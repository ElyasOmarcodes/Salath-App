package app.hod.data

import app.hod.domain.Attempt
import app.hod.domain.Badge
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Stage
import app.hod.domain.Win
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class Backup(
    val habits: List<Habit>,
    val entries: List<Entry>,
    val attempts: List<Attempt>,
    val wins: List<Win>,
    val badges: List<Badge>,
    val stages: List<Stage> = emptyList(),
) {
    fun toJson(): String = JSONObject()
        .put("app", MARK)
        .put("version", 2)
        .put("habits", array(habits) { h ->
            put("id", h.id); put("name", h.name); put("type", h.type.name); put("icon", h.icon); put("color", h.color)
            put("startAt", h.startAt); put("createdAt", h.createdAt); put("goalDays", h.goalDays); put("daysMask", h.daysMask)
            put("target", h.target); put("unit", h.unit); put("reminders", JSONArray(h.reminders)); put("why", h.why)
            put("costPerDay", h.costPerDay); put("sort", h.sort); put("archived", h.archived)
            put("endless", h.endless)
        })
        .put("entries", array(entries) { put("habitId", it.habitId); put("day", it.day); put("count", it.count); put("at", it.at) })
        .put("attempts", array(attempts) {
            put("id", it.id); put("habitId", it.habitId); put("startAt", it.startAt); put("endAt", it.endAt)
            put("trigger", it.trigger); put("note", it.note)
        })
        .put("wins", array(wins) { put("id", it.id); put("habitId", it.habitId); put("at", it.at) })
        .put("badges", array(badges) { put("habitId", it.habitId); put("days", it.days); put("at", it.at); put("seen", it.seen) })
        .put("stages", array(stages) { put("habitId", it.habitId); put("goal", it.goal); put("at", it.at) })
        .toString(2)

    companion object {
        private const val MARK = "app.hod"

        private fun <T> array(items: List<T>, fill: JSONObject.(T) -> Unit) =
            JSONArray().apply { items.forEach { put(JSONObject().apply { fill(it) }) } }

        private fun <T> JSONObject.items(key: String, read: (JSONObject) -> T): List<T> {
            val a = optJSONArray(key) ?: return emptyList()
            return List(a.length()) { read(a.getJSONObject(it)) }
        }

        /** Returns null when [text] is not a backup this app wrote. */
        fun parse(text: String): Backup? = try {
            val o = JSONObject(text)
            if (o.optString("app") != MARK) null
            else Backup(
                habits = o.items("habits") { h ->
                    Habit(
                        id = h.getLong("id"), name = h.getString("name"), type = HabitType.valueOf(h.getString("type")),
                        icon = h.getString("icon"), color = h.getInt("color"), startAt = h.getLong("startAt"),
                        createdAt = h.getLong("createdAt"), goalDays = h.getInt("goalDays").coerceIn(1, 3650),
                        daysMask = h.getInt("daysMask"), target = h.getInt("target").coerceAtLeast(1), unit = h.optString("unit"),
                        reminders = h.optJSONArray("reminders")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty(),
                        why = h.optString("why"), costPerDay = h.optDouble("costPerDay", 0.0), sort = h.optInt("sort"),
                        archived = h.optBoolean("archived"), endless = h.optBoolean("endless"),
                    )
                },
                entries = o.items("entries") { Entry(it.getLong("habitId"), it.getLong("day"), it.getInt("count"), it.getLong("at")) },
                attempts = o.items("attempts") {
                    Attempt(it.getLong("id"), it.getLong("habitId"), it.getLong("startAt"), it.getLong("endAt"), it.optString("trigger"), it.optString("note"))
                },
                wins = o.items("wins") { Win(it.getLong("id"), it.getLong("habitId"), it.getLong("at")) },
                badges = o.items("badges") { Badge(it.getLong("habitId"), it.getInt("days"), it.getLong("at"), it.getBoolean("seen")) },
                stages = o.items("stages") { Stage(it.getLong("habitId"), it.getInt("goal"), it.getLong("at")) },
            )
        } catch (_: JSONException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
