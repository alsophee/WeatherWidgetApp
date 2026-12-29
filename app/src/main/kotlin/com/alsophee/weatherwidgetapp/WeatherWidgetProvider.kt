package com.alsophee.weatherwidgetapp

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        private val cityCoords = mapOf(
            "صرمان" to Pair(32.7567, 12.5716),
            "الزاوية" to Pair(32.7571, 12.7276),
            "طرابلس" to Pair(32.8872, 13.1913),
            "بنغازي" to Pair(32.1194, 20.0868),
            "تونس" to Pair(36.8065, 10.1815),
            "القاهرة" to Pair(30.0444, 31.2357)
        )

        private val dayIds = listOf(
            R.id.day_1,
            R.id.day_2,
            R.id.day_3,
            R.id.day_4,
            R.id.day_5,
            R.id.day_6,
            R.id.day_7
        )

        private val arabicWeekdays = mapOf(
            Calendar.SUNDAY to "أحد",
            Calendar.MONDAY to "إثن",
            Calendar.TUESDAY to "ثلا",
            Calendar.WEDNESDAY to "أرب",
            Calendar.THURSDAY to "خمي",
            Calendar.FRIDAY to "جمع",
            Calendar.SATURDAY to "سبت"
        )

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
            val cityName = prefs.getString("selected_city", "صرمان") ?: "صرمان"

            val cachedJson = prefs.getString("cache_$cityName", null)
            val initialViews = buildBaseViews(context, appWidgetManager, appWidgetId, cityName)
            if (!cachedJson.isNullOrBlank()) {
                applyJsonToViews(initialViews, cachedJson)
            } else {
                for (i in dayIds.indices) {
                    initialViews.setTextViewText(dayIds[i], "--\n--\n--\n--")
                }
            }
            appWidgetManager.updateAppWidget(appWidgetId, initialViews)

            val coords = cityCoords[cityName] ?: Pair(32.7567, 12.5716)
            Thread {
                try {
                    val urlStr = "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=${coords.first}&longitude=${coords.second}" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max" +
                        "&timezone=auto&forecast_days=7"

                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 8000
                        requestMethod = "GET"
                    }

                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                        prefs.edit().putString("cache_$cityName", responseText).apply()

                        val updatedViews = buildBaseViews(context, appWidgetManager, appWidgetId, cityName)
                        applyJsonToViews(updatedViews, responseText)
                        appWidgetManager.updateAppWidget(appWidgetId, updatedViews)
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }.start()
        }

        private fun buildBaseViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            cityName: String
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weather_7day)
            views.setTextViewText(R.id.tv_city_title, "$cityName • 7 أيام")

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)

            val cellSize = when {
                minHeight >= 220 && minWidth >= 340 -> 16f
                minHeight >= 160 && minWidth >= 300 -> 14f
                else -> 12f
            }
            val titleSize = cellSize + 4f

            views.setTextViewTextSize(R.id.tv_city_title, TypedValue.COMPLEX_UNIT_SP, titleSize)
            for (id in dayIds) {
                views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, cellSize)
            }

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

            return views
        }

        private fun applyJsonToViews(views: RemoteViews, jsonText: String) {
            try {
                val daily = JSONObject(jsonText).getJSONObject("daily")
                val times = daily.getJSONArray("time")
                val codes = daily.optJSONArray("weather_code")
                val maxTemps = daily.getJSONArray("temperature_2m_max")
                val minTemps = daily.getJSONArray("temperature_2m_min")
                val precips = daily.getJSONArray("precipitation_sum")
                val winds = daily.getJSONArray("wind_speed_10m_max")

                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val count = minOf(dayIds.size, maxTemps.length())

                for (i in 0 until count) {
                    val dateStr = times.optString(i, "")
                    val dayLabel = try {
                        val date = parser.parse(dateStr)
                        val cal = Calendar.getInstance().apply { time = date!! }
                        arabicWeekdays[cal.get(Calendar.DAY_OF_WEEK)] ?: "يوم"
                    } catch (_: Exception) {
                        "يوم"
                    }

                    val icon = weatherIcon(codes?.optInt(i, -1) ?: -1)
                    val maxT = maxTemps.optDouble(i, 0.0).toInt()
                    val minT = minTemps.optDouble(i, 0.0).toInt()
                    val rain = String.format(Locale.US, "%.1f", precips.optDouble(i, 0.0))
                    val wind = winds.optDouble(i, 0.0).toInt()

                    val cellText = "$dayLabel $icon\n${maxT}°/${minT}°\n${rain}mm\n${wind}km"
                    views.setTextViewText(dayIds[i], cellText)
                }
            } catch (_: Exception) {
                for (i in dayIds.indices) {
                    views.setTextViewText(dayIds[i], "--\n--\n--\n--")
                }
            }
        }

        private fun weatherIcon(code: Int): String = when (code) {
            0 -> "☀️"
            1, 2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "•"
        }
    }
}
