package app.hod.domain

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class HabitType { QUIT, BUILD }

/** Bit 0 is Saturday, matching the week the app displays. */
const val EVERY_DAY = 0b1111111

@Entity(tableName = "habit")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: HabitType,
    val icon: String,
    val color: Int,
    /** QUIT: the instant the current clean run began. BUILD: the first day of the journey. */
    val startAt: Long,
    val createdAt: Long,
    val goalDays: Int,
    val daysMask: Int = EVERY_DAY,
    /** BUILD only: how many times a day counts as done, e.g. 8 glasses. */
    val target: Int = 1,
    val unit: String = "",
    /** Minutes after midnight. */
    val reminders: List<Int> = emptyList(),
    val why: String = "",
    /** QUIT only: what a day of the habit used to cost. */
    val costPerDay: Double = 0.0,
    val sort: Int = 0,
    val archived: Boolean = false,
    /** Going on without a goal: each milestone, and the record, is the next thing to reach. */
    @ColumnInfo(defaultValue = "0") val endless: Boolean = false,
)

/** One day of a BUILD habit. [day] is a local epoch day. */
@Entity(tableName = "entry", primaryKeys = ["habitId", "day"])
data class Entry(
    val habitId: Long,
    val day: Long,
    val count: Int,
    val at: Long,
)

/** A finished run of a QUIT habit, closed by a slip. */
@Entity(tableName = "attempt", indices = [Index("habitId")])
data class Attempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val startAt: Long,
    val endAt: Long,
    val trigger: String = "",
    val note: String = "",
)

/** An urge that was resisted from the SOS screen. */
@Entity(tableName = "win", indices = [Index("habitId")])
data class Win(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val at: Long,
)

/** A milestone reached once per habit; [seen] flips after its celebration has been shown. */
@Entity(tableName = "badge", primaryKeys = ["habitId", "days"])
data class Badge(
    val habitId: Long,
    val days: Int,
    val at: Long,
    val seen: Boolean = false,
)

/** A goal that was met. The road goes on from there; this is the mark it leaves behind. */
@Entity(tableName = "stage", primaryKeys = ["habitId", "goal"])
data class Stage(
    val habitId: Long,
    val goal: Int,
    val at: Long,
)
