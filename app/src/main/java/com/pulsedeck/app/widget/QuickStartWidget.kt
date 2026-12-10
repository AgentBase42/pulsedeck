package com.pulsedeck.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.pulsedeck.app.MainActivity
import com.pulsedeck.app.R
import com.pulsedeck.app.data.WorkoutRepository
import com.pulsedeck.app.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Plain RemoteViews widget (no Glance) with two buttons: Quick Tabata and the latest saved workout.
 * Both open the app, which starts the workout, so foreground-service start rules are always met.
 */
@AndroidEntryPoint
class QuickStartWidget : AppWidgetProvider() {

    @Inject lateinit var workouts: WorkoutRepository
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val latest = workouts.workouts.first().firstOrNull()
                val views = RemoteViews(context.packageName, R.layout.widget_quick_start).apply {
                    setOnClickPendingIntent(R.id.widget_tabata, startIntent(context, MainActivity.QUICK_START_TABATA))
                    if (latest != null) {
                        setTextViewText(R.id.widget_latest, "Start ${latest.config.name}")
                        setOnClickPendingIntent(R.id.widget_latest, startIntent(context, MainActivity.QUICK_START_LATEST))
                    } else {
                        setTextViewText(R.id.widget_latest, "Open PulseDeck")
                        setOnClickPendingIntent(
                            R.id.widget_latest,
                            PendingIntent.getActivity(
                                context, 0, Intent(context, MainActivity::class.java),
                                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                            ),
                        )
                    }
                }
                manager.updateAppWidget(ids, views)
            } finally {
                pending.finish()
            }
        }
    }

    private fun startIntent(context: Context, which: String): PendingIntent = PendingIntent.getActivity(
        context,
        which.hashCode(),
        MainActivity.quickStartIntent(context, which),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        /** Asks every placed widget to redraw. A no-op when none are placed. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickStartWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, QuickStartWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
