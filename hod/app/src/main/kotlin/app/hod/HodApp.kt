package app.hod

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.work.Configuration as WorkConfiguration
import app.hod.data.HodDb
import app.hod.data.Prefs
import app.hod.data.Repo
import app.hod.engine.Engine
import app.hod.engine.HeartbeatWorker
import app.hod.engine.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the app's few long-lived objects; receivers, the service and the UI all share them. */
class HodApp : Application(), WorkConfiguration.Provider {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefs by lazy { Prefs(this) }
    val repo by lazy { Repo(HodDb.open(this)) }
    val notifier by lazy { Notifier(this, prefs) }
    val engine by lazy { Engine(this, prefs, repo, notifier, scope) }

    /** WorkManager starts on first use, whichever component wakes the process. */
    override val workManagerConfiguration get() = WorkConfiguration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        repo.onChange = { engine.poke() }
        notifier.channels()
        // WorkManager opens a database of its own, which the first frame should not wait for.
        scope.launch(Dispatchers.IO) { HeartbeatWorker.start(this@HodApp) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engine.poke()
    }

    companion object {
        fun of(context: Context): HodApp = context.applicationContext as HodApp
    }
}
