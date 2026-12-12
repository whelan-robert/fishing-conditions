package org.fishingconditions.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.fishingconditions.android.MainActivity
import org.fishingconditions.android.R
import org.fishingconditions.data.repository.FishingRepository
import org.fishingconditions.domain.model.ConditionRating
import org.fishingconditions.domain.model.FavoriteWidgetEntry
import org.fishingconditions.domain.model.FavoritesWidgetSnapshot
import org.koin.core.context.GlobalContext

class FavoritesAppWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_FAVORITES_WIDGET) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, FavoritesAppWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgetsAsync(context, mgr, ids, refreshRemote = true)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds, refreshRemote = false)
    }

    private fun updateWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        refreshRemote: Boolean
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = GlobalContext.getOrNull()?.getOrNull<FishingRepository>()
                val snapshot = repo?.let {
                    runCatching {
                        it.buildFavoritesWidgetSnapshot(maxItems = 3, refreshIfStale = refreshRemote)
                    }.getOrNull()
                }
                appWidgetIds.forEach { appWidgetId ->
                    val views = buildRemoteViews(context, snapshot)
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        snapshot: FavoritesWidgetSnapshot?
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_favorites)

        val launchIntent = Intent(context, MainActivity::class.java)
        val openAppPending = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

        val refreshIntent = Intent(context, FavoritesAppWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_FAVORITES_WIDGET
        }
        val refreshPending = PendingIntent.getBroadcast(
            context,
            1,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

        val entries = snapshot?.entries.orEmpty()
        val rowIds = listOf(
            RowViewIds(R.id.widget_row_1, R.id.widget_spot_name_1, R.id.widget_spot_rating_1, R.id.widget_spot_summary_1),
            RowViewIds(R.id.widget_row_2, R.id.widget_spot_name_2, R.id.widget_spot_rating_2, R.id.widget_spot_summary_2),
            RowViewIds(R.id.widget_row_3, R.id.widget_spot_name_3, R.id.widget_spot_rating_3, R.id.widget_spot_summary_3)
        )

        if (entries.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
            rowIds.forEach { views.setViewVisibility(it.rowId, View.GONE) }
            views.setTextViewText(R.id.widget_updated_text, "Open app to load spots")
        } else {
            views.setViewVisibility(R.id.widget_empty_text, View.GONE)
            rowIds.forEachIndexed { idx, row ->
                val entry: FavoriteWidgetEntry? = entries.getOrNull(idx)
                if (entry == null) {
                    views.setViewVisibility(row.rowId, View.GONE)
                } else {
                    views.setViewVisibility(row.rowId, View.VISIBLE)
                    views.setTextViewText(row.nameId, entry.name)
                    views.setTextViewText(row.summaryId, "${entry.windSummary} • ${entry.tideOrFlowSummary}")

                    val ratingText = entry.rating?.label?.uppercase() ?: "—"
                    val (bgRes, textColor) = when (entry.rating) {
                        ConditionRating.GOOD -> R.drawable.widget_badge_good to Color.parseColor("#166534")
                        ConditionRating.FAIR -> R.drawable.widget_badge_fair to Color.parseColor("#B45309")
                        ConditionRating.POOR -> R.drawable.widget_badge_poor to Color.parseColor("#B91C1C")
                        null -> R.drawable.widget_badge_neutral to Color.parseColor("#334155")
                    }
                    views.setTextViewText(row.ratingId, ratingText)
                    views.setInt(row.ratingId, "setBackgroundResource", bgRes)
                    views.setTextColor(row.ratingId, textColor)
                }
            }
            views.setTextViewText(
                R.id.widget_updated_text,
                entries.firstOrNull()?.updatedLabel ?: "Local cache"
            )
        }

        return views
    }

    private data class RowViewIds(
        val rowId: Int,
        val nameId: Int,
        val ratingId: Int,
        val summaryId: Int
    )

    companion object {
        const val ACTION_REFRESH_FAVORITES_WIDGET = "org.fishingconditions.android.ACTION_REFRESH_FAVORITES_WIDGET"
    }
}

object FavoritesWidgetUpdater {
    fun requestUpdate(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, FavoritesAppWidgetProvider::class.java)
        val ids = mgr.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            val intent = Intent(context, FavoritesAppWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
