package app.hod.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import app.hod.R
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import kotlinx.coroutines.launch

/** An iOS-style sheet: close on one side, confirm on the other, title between them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onClose: () -> Unit, onConfirm: (() -> Unit)? = null, content: @Composable ColumnScope.(dismiss: (() -> Unit) -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val c = Hod.colors
    val s = Hod.s
    fun dismiss(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { then(); onClose() }
    }
    ModalBottomSheet(
        onClose, sheetState = state, shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        containerColor = if (c.dark) c.card else c.page, contentColor = c.ink, tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (c.dark) 0.5f else 0.28f),
        dragHandle = { Box(Modifier.padding(top = 8.dp).size(38.dp, 5.dp).clip(CircleShape).background(c.faint)) },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Gutter).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Round(R.drawable.ib_x, s.close, c.fill, c.ink) { dismiss {} }
                Txt(title, Type.head, Modifier.weight(1f).padding(horizontal = 10.dp).semantics { heading() }, align = TextAlign.Center, maxLines = 1)
                if (onConfirm != null) Round(R.drawable.ib_check, s.done, c.accent, Color.White) { dismiss(onConfirm) } else Box(Modifier.size(42.dp))
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) { content(::dismiss) }
        }
    }
}

@Composable
private fun Round(icon: Int, label: String, color: Color, ink: Color, onClick: () -> Unit) =
    Box(Modifier.tap(scale = 0.9f, onClick = onClick).size(42.dp).clip(CircleShape).background(color).semantics { contentDescription = label }, Alignment.Center) {
        Glyph(icon, 18.dp, ink)
    }
