package com.nvgps.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nvgps.app.MainActivity
import com.nvgps.app.R

internal object NoriqWidgets {
    const val EXTRA_OPEN_SEARCH = "com.nvgps.app.extra.OPEN_SEARCH"
    private const val PREFS = "noriq_widget"
    private const val KEY_DESTINATION = "destination"
    private const val KEY_REMAINING = "remaining"
    private const val KEY_ETA = "eta"

    fun openAppIntent(context: Context, openSearch: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = if (openSearch) ACTION_OPEN_SEARCH else ACTION_OPEN_APP
            if (openSearch) putExtra(EXTRA_OPEN_SEARCH, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            if (openSearch) 1001 else 1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildSearchViews(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_search).apply {
            setOnClickPendingIntent(R.id.widget_search_root, openAppIntent(context, openSearch = true))
        }

    fun buildNavigationViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val destination = prefs.getString(KEY_DESTINATION, null)?.takeIf { it.isNotBlank() }
        val remaining = prefs.getString(KEY_REMAINING, null).orEmpty()
        val eta = prefs.getString(KEY_ETA, null).orEmpty()
        val views = RemoteViews(context.packageName, R.layout.widget_navigation)
        views.setOnClickPendingIntent(R.id.widget_navigation_root, openAppIntent(context, openSearch = false))
        if (destination != null) {
            views.setTextViewText(R.id.widget_nav_title, destination)
            val detail = when {
                remaining.isNotBlank() && eta.isNotBlank() ->
                    context.getString(R.string.widget_nav_remaining_eta, remaining, eta)
                remaining.isNotBlank() -> remaining
                else -> context.getString(R.string.widget_nav_active)
            }
            views.setTextViewText(R.id.widget_nav_body, detail)
        } else {
            views.setTextViewText(R.id.widget_nav_title, context.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_nav_body, context.getString(R.string.widget_nav_idle))
        }
        return views
    }

    fun updateNavigation(
        context: Context,
        destination: String?,
        remaining: String?,
        eta: String?,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (destination.isNullOrBlank()) {
                remove(KEY_DESTINATION)
                remove(KEY_REMAINING)
                remove(KEY_ETA)
            } else {
                putString(KEY_DESTINATION, destination)
                putString(KEY_REMAINING, remaining.orEmpty())
                putString(KEY_ETA, eta.orEmpty())
            }
        }.apply()
        refreshNavigationWidgets(context)
    }

    fun refreshNavigationWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(
            ComponentName(context, NavigationPanelWidgetProvider::class.java),
        )
        if (ids.isEmpty()) return
        val views = buildNavigationViews(context)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private const val ACTION_OPEN_SEARCH = "com.nvgps.app.action.OPEN_SEARCH"
    private const val ACTION_OPEN_APP = "com.nvgps.app.action.OPEN_APP"
}

class SearchWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = NoriqWidgets.buildSearchViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }
}

class NavigationPanelWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = NoriqWidgets.buildNavigationViews(context)
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }
}
