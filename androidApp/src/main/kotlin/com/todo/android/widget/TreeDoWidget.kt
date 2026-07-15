package com.todo.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import com.todo.android.MainActivity
import com.todo.repository.TodoStore
import com.todo.widget.TaskWidgetProjector
import com.todo.widget.TaskWidgetUpdater
import kotlin.time.Clock
import org.koin.core.context.GlobalContext

private val COMPACT = DpSize(250.dp, 110.dp)
private val EXPANDED = DpSize(250.dp, 180.dp)
// Lock-screen hosts cannot give Glance widgets Samsung's live wallpaper blur. A neutral,
// translucent scrim keeps the wallpaper present while preserving contrast on busy images.
private val SURFACE = ColorProvider(Color(0x8C101827))
private val TEXT = ColorProvider(Color(0xFFF2F4F8))
private val FAINT = ColorProvider(Color(0xFFAAB4C8))
private val ACCENT = ColorProvider(Color(0xFF7ED6A2))

class TreeDoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, EXPANDED))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = GlobalContext.get().get<TodoStore>()
        val snapshot = TaskWidgetProjector.project(
            items = store.getAllItems(),
            profile = store.getProfile(),
            rankTargetMmr = store.getSettings().rankTargetMmr,
            now = Clock.System.now().toEpochMilliseconds(),
        )
        provideContent { TreeDoWidgetContent(snapshot.rank.name.replace('_', ' '), snapshot.rankProgressPercent, snapshot.tasks.map { it.title to it.countdown }) }
    }
}

class TreeDoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TreeDoWidget()
}

class AndroidTaskWidgetUpdater(private val context: Context) : TaskWidgetUpdater {
    override suspend fun refresh() {
        TreeDoWidget().updateAll(context)
    }
}

@Composable
private fun TreeDoWidgetContent(rank: String, progress: Int, tasks: List<Pair<String, String>>) {
    val size = LocalSize.current
    val visibleTasks = tasks.take(4)
    Column(
        // The launcher/LockStar may allocate a taller slot than the content needs. Wrapping the
        // height keeps that unused host area transparent instead of drawing a large empty card.
        modifier = GlanceModifier.fillMaxWidth().background(SURFACE).cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>()).padding(14.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(rank.lowercase().replaceFirstChar { it.uppercase() }, style = TextStyle(color = TEXT, fontWeight = FontWeight.Bold, fontSize = 16.sp))
            Spacer(GlanceModifier.width(8.dp))
            Text("$progress%", style = TextStyle(color = ACCENT, fontWeight = FontWeight.Bold, fontSize = 13.sp))
        }
        Spacer(GlanceModifier.height(6.dp))
        Box(GlanceModifier.fillMaxWidth().height(5.dp).background(FAINT).cornerRadius(3.dp)) {
            val available = (size.width - 28.dp).coerceAtLeast(1.dp)
            Box(GlanceModifier.width(available * (progress / 100f)).height(5.dp).background(ACCENT).cornerRadius(3.dp)) {}
        }
        Spacer(GlanceModifier.height(8.dp))
        if (visibleTasks.isEmpty()) {
            Text("No tasks waiting", style = TextStyle(color = FAINT, fontSize = 13.sp))
        } else {
            visibleTasks.forEach { (title, countdown) ->
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(title, modifier = GlanceModifier.defaultWeight(), maxLines = 1, style = TextStyle(color = TEXT, fontSize = 13.sp))
                    Spacer(GlanceModifier.width(8.dp))
                    Text(countdown, maxLines = 1, style = TextStyle(color = ACCENT, fontWeight = FontWeight.Bold, fontSize = 12.sp))
                }
            }
        }
    }
}
