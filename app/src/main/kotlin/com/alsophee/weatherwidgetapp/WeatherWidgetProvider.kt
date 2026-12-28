package com.alsophee.weatherwidgetapp

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            try {
                val prefs = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
                val cityName = prefs.getString("selected_city", "صرمان") ?: "صرمان"

                val views = RemoteViews(context.packageName, R.layout.widget_weather_7day)
                views.setTextViewText(R.id.tv_city_title, "$cityName • 7 أيام")

                val refreshIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context,
                    appWidgetId,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_refresh, refreshPendingIntent)

                val detailsIntent = Intent(context, CityDetailsActivity::class.java)
                val detailsPendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId + 1000,
                    detailsIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, detailsPendingIntent)

                val dayIds = listOf(
                    R.id.day_1,
                    R.id.day_2,
                    R.id.day_3,
                    R.id.day_4,
                    R.id.day_5,
                    R.id.day_6,
                    R.id.day_7
                )
                val dayLabels = listOf("أحد", "إثن", "ثلا", "أرب", "خمي", "جمع", "سبت")

                for (i in dayIds.indices) {
                    views.setTextViewText(dayIds[i], "${dayLabels[i]}\n--")
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (_: Exception) {
                val fallback = RemoteViews(context.packageName, R.layout.widget_weather_7day)
                fallback.setTextViewText(R.id.tv_city_title, "صرمان • تعذر التحديث")
                appWidgetManager.updateAppWidget(appWidgetId, fallback)
            }
        }
    }
}
