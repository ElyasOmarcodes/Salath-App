package app.hod.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import app.hod.domain.Attempt
import app.hod.domain.Badge
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Stage
import app.hod.domain.Win
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter fun ints(value: List<Int>): String = value.joinToString(",")
    @TypeConverter fun ints(value: String): List<Int> = value.split(',').mapNotNull { it.toIntOrNull() }
    @TypeConverter fun type(value: HabitType): String = value.name
    @TypeConverter fun type(value: String): HabitType = HabitType.valueOf(value)
}

@Dao
interface HodDao {
    @Query("SELECT * FROM habit ORDER BY sort, id") fun habits(): Flow<List<Habit>>
    @Query("SELECT * FROM entry") fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM attempt") fun attempts(): Flow<List<Attempt>>
    @Query("SELECT * FROM win") fun wins(): Flow<List<Win>>
    @Query("SELECT * FROM badge ORDER BY at DESC") fun badges(): Flow<List<Badge>>

    @Query("SELECT * FROM stage") fun stages(): Flow<List<Stage>>

    @Query("SELECT * FROM habit ORDER BY sort, id") suspend fun habitsNow(): List<Habit>
    @Query("SELECT * FROM entry") suspend fun entriesNow(): List<Entry>
    @Query("SELECT * FROM attempt") suspend fun attemptsNow(): List<Attempt>
    @Query("SELECT * FROM win") suspend fun winsNow(): List<Win>
    @Query("SELECT * FROM badge") suspend fun badgesNow(): List<Badge>
    @Query("SELECT * FROM stage") suspend fun stagesNow(): List<Stage>
    @Query("SELECT * FROM habit WHERE id = :id") suspend fun habit(id: Long): Habit?
    @Query("SELECT count FROM entry WHERE habitId = :habitId AND day = :day") suspend fun count(habitId: Long, day: Long): Int?
    @Query("SELECT COALESCE(MAX(sort), 0) FROM habit") suspend fun lastSort(): Int

    @Insert suspend fun add(habit: Habit): Long
    @Update suspend fun update(habit: Habit)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(entry: Entry)
    @Query("DELETE FROM entry WHERE habitId = :habitId AND day = :day") suspend fun clearEntry(habitId: Long, day: Long)
    @Insert suspend fun add(attempt: Attempt)
    @Insert suspend fun add(win: Win)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(badge: Badge): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(stage: Stage): Long
    @Query("UPDATE badge SET seen = 1 WHERE habitId = :habitId") suspend fun seen(habitId: Long)

    @Query("DELETE FROM habit WHERE id = :id") suspend fun deleteHabit(id: Long)
    @Query("DELETE FROM entry WHERE habitId = :id") suspend fun deleteEntries(id: Long)
    @Query("DELETE FROM attempt WHERE habitId = :id") suspend fun deleteAttempts(id: Long)
    @Query("DELETE FROM win WHERE habitId = :id") suspend fun deleteWins(id: Long)
    @Query("DELETE FROM badge WHERE habitId = :id") suspend fun deleteBadges(id: Long)
    @Query("DELETE FROM stage WHERE habitId = :id") suspend fun deleteStages(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHabits(all: List<Habit>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putEntries(all: List<Entry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putAttempts(all: List<Attempt>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWins(all: List<Win>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBadges(all: List<Badge>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putStages(all: List<Stage>)
    @Query("DELETE FROM habit") suspend fun clearHabits()
    @Query("DELETE FROM entry") suspend fun clearEntries()
    @Query("DELETE FROM attempt") suspend fun clearAttempts()
    @Query("DELETE FROM win") suspend fun clearWins()
    @Query("DELETE FROM badge") suspend fun clearBadges()
    @Query("DELETE FROM stage") suspend fun clearStages()
}

@Database(
    entities = [Habit::class, Entry::class, Attempt::class, Win::class, Badge::class, Stage::class],
    version = 2,
    autoMigrations = [AutoMigration(1, 2)],
)
@TypeConverters(Converters::class)
abstract class HodDb : RoomDatabase() {
    abstract fun dao(): HodDao

    companion object {
        fun open(context: Context): HodDb = Room.databaseBuilder(context, HodDb::class.java, "hod.db").build()
    }
}
