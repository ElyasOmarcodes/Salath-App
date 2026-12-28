package app.hod.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.hod.HodApp
import app.hod.data.Backup
import app.hod.data.Settings
import app.hod.domain.Badge
import app.hod.domain.Habit
import app.hod.domain.HabitState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppModel(application: Application) : AndroidViewModel(application) {
    private val app = HodApp.of(application)
    private val repo = app.repo
    val settings: StateFlow<Settings> = app.prefs.settings

    // Once a minute is enough here: anything that shows seconds counts them itself.
    private val minutes = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now)
            delay(60_000 - now % 60_000)
        }
    }

    /** Null until the database has answered, so screens can tell "loading" from "empty". */
    val states: StateFlow<List<HabitState>?> =
        repo.states(minutes).flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val badges: StateFlow<List<Badge>> = repo.badges.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** A destination asked for by a widget, a notification or a shortcut. */
    val link = MutableStateFlow<Uri?>(null)

    // Writes outlive the screen that asked for them.
    private fun write(block: suspend () -> Unit) { app.scope.launch { block() } }

    fun update(change: (Settings) -> Settings) {
        val before = app.prefs.current
        app.prefs.update(change)
        if (before.lang != app.prefs.current.lang) app.notifier.channels()
        app.engine.poke()
    }

    fun tap(habitId: Long, day: Long) = write { repo.tap(habitId, day) }
    fun win(habitId: Long) = write { repo.win(habitId) }
    fun slip(habitId: Long, at: Long, trigger: String) = write { repo.slip(habitId, at, trigger) }
    fun archive(habitId: Long, archived: Boolean) = write { repo.setArchived(habitId, archived) }
    fun delete(habitId: Long) = write { repo.delete(habitId) }
    fun setGoal(habitId: Long, days: Int) = write { repo.setGoal(habitId, days) }
    fun goEndless(habitId: Long) = write { repo.goEndless(habitId) }
    fun seen(habitId: Long) = write { repo.badgeSeen(habitId) }
    fun save(habit: Habit) = write { repo.save(habit) }
    fun saveAll(habits: List<Habit>) = write { habits.forEach { repo.save(it) } }
    fun refresh() = app.engine.poke()

    suspend fun export(to: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            app.contentResolver.openOutputStream(to, "wt")!!.use { it.write(repo.export().toJson().toByteArray()) }
        }.isSuccess
    }

    suspend fun readBackup(from: Uri): Backup? = withContext(Dispatchers.IO) {
        runCatching { app.contentResolver.openInputStream(from)!!.use { it.readBytes().decodeToString() } }.getOrNull()?.let(Backup::parse)
    }

    fun restore(backup: Backup) = write { repo.import(backup) }
}
