package app.hod.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hod.HodApp
import app.hod.R
import app.hod.ui.AppModel
import app.hod.ui.components.BigButton
import app.hod.ui.components.Page
import app.hod.ui.components.block
import app.hod.ui.screens.WidgetOptions
import app.hod.ui.screens.WidgetStage
import app.hod.ui.screens.bestDays
import app.hod.ui.theme.Hod
import app.hod.ui.theme.HodTheme

/** Opened by the launcher when a widget is placed or long-pressed. */
class WidgetConfigActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0) ?: 0
        val kind = Widgets.kindOf(this, id)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        // Backing out of a first placement must not leave a broken widget behind.
        setResult(Activity.RESULT_CANCELED, result)
        if (kind == null) return finish()
        val store = WidgetStore(this)

        setContent {
            val settings by model.settings.collectAsStateWithLifecycle()
            val states by model.states.collectAsStateWithLifecycle()
            val active = remember(states) { states.orEmpty().filterNot { it.habit.archived } }
            var config by remember { mutableStateOf(store.get(id)) }
            HodTheme(settings) {
                val s = Hod.s
                val best = bestDays(active)
                val open = (config.style?.reward?.days ?: 0) <= best
                Page(kind.title(s), kind.about(s), onBack = ::finish) {
                    block { WidgetStage(kind, config, active, settings) }
                    block(top = 18.dp) { WidgetOptions(if (kind.needsHabit) active else emptyList(), config.habitId, config.style, best, { config = config.copy(habitId = it) }) { config = config.copy(style = it) } }
                    block(top = 26.dp) {
                        BigButton(s.save, icon = R.drawable.ib_check, enabled = open) {
                            store.put(id, config)
                            HodApp.of(this@WidgetConfigActivity).engine.poke()
                            setResult(Activity.RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}
