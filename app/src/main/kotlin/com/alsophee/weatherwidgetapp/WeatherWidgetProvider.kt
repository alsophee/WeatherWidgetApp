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
            updateAppWidget(context, appWidgetManager, appWidgetId, fetchRemote = true)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId, fetchRemote = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val prefs = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        val currentOffset = prefs.getInt("offset_$appWidgetId", 0)

        when (intent.action) {
            ACTION_NEXT_DAYS -> {
                val nextOffset = (currentOffset + 1) % 5
                prefs.edit().putInt("offset_$appWidgetId", nextOffset).apply()
                updateAppWidget(context, appWidgetManager, appWidgetId, fetchRemote = false)
            }
            ACTION_PREV_DAYS -> {
                val prevOffset = if (currentOffset - 1 < 0) 4 else currentOffset - 1
                prefs.edit().putInt("offset_$appWidgetId", prevOffset).apply()
                updateAppWidget(context, appWidgetManager, appWidgetId, fetchRemote = false)
            }
        }
    }

    companion object {
        private const val ACTION_NEXT_DAYS = "com.alsophee.weatherwidgetapp.ACTION_NEXT_DAYS"
        private const val ACTION_PREV_DAYS = "com.alsophee.weatherwidgetapp.ACTION_PREV_DAYS"

        private val cityCoords = mapOf(
            "صرمان" to Pair(32.7567, 12.5716),
            "الزاوية" to Pair(32.7571, 12.7276),
            "طرابلس" to Pair(32.8872, 13.1913),
            "بنغازي" to Pair(32.1194, 20.0868),
            "تونس" to Pair(36.8065, 10.1815),
            "القاهرة" to Pair(30.0444, 31.2357)
        )

        private val slotIds = listOf(
            R.id.day_1,
            R.id.day_2,
            R.id.day_3
        )

        private val arabicWeekdays = mapOf(
            Calendar.SUNDAY to "الأحد",
            Calendar.MONDAY to "الإثنين",
            Calendar.TUESDAY to "الثلاثاء",
            Calendar.WEDNESDAY to "الأربعاء",
            Calendar.THURSDAY to "الخميس",
            Calendar.FRIDAY to "الجمعة",
            Calendar.SATURDAY to "السبت"
        )

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            fetchRemote: Boolean = true
        ) {
            val prefs = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
            val cityName = prefs.getString("selected_city", "صرمان") ?: "صرمان"
            val offset = prefs.getInt("offset_$appWidgetId", 0).coerceIn(0, 4)

            val cachedJson = prefs.getString("cache_$cityName", null)
            val initialViews = buildBaseViews(context, appWidgetManager, appWidgetId, cityName, offset)
            if (!cachedJson.isNullOrBlank()) {
                applyJsonToViews(initialViews, cachedJson, offset)
            } else {
                for (id in slotIds) {
                    initialViews.setTextViewText(id, "--\n--\n--\n--")
                }
            }
            appWidgetManager.updateAppWidget(appWidgetId, initialViews)

            if (!fetchRemote) return

            val coords = cityCoords[cityName] ?: Pair(32.7567, 12.5716)
            Thread {
                var conn: HttpURLConnection? = null
                try {
                    val urlStr = "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=${coords.first}&longitude=${coords.second}" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max" +
                        "&timezone=auto&forecast_days=7"

                    conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 8000
                        requestMethod = "GET"
                    }

                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                        prefs.edit().putString("cache_$cityName", responseText).apply()

                        val latestOffset = prefs.getInt("offset_$appWidgetId", 0).coerceIn(0, 4)
                        val updatedViews = buildBaseViews(
                            context,
                            appWidgetManager,
                            appWidgetId,
                            cityName,
                            latestOffset
                        )
                        applyJsonToViews(updatedViews, responseText, latestOffset)
                        appWidgetManager.updateAppWidget(appWidgetId, updatedViews)
                    }
                } catch (_: Exception) {
                } finally {
                    conn?.disconnect()
                }
            }.start()
        }

        private fun buildBaseViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            cityName: String,
            offset: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weather_7day)
            val startDay = offset + 1
            val endDay = minOf(7, offset + 3)
            views.setTextViewText(R.id.tv_city_title, "$cityName • أيام $startDay–$endDay")

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)

            val cellSize = when {
                minHeight >= 220 && minWidth >= 340 -> 15f
                minHeight >= 160 && minWidth >= 300 -> 13.5f
                else -> 12.5f
            }
            val titleSize = cellSize + 3f

            views.setTextViewTextSize(R.id.tv_city_title, TypedValue.COMPLEX_UNIT_SP, titleSize)
            for (id in slotIds) {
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

            val prevIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_PREV_DAYS
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val prevPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 2000,
                prevIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_prev, prevPendingIntent)

            val nextIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_NEXT_DAYS
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val nextPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 3000,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_next, nextPendingIntent)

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

        private fun applyJsonToViews(views: RemoteViews, jsonText: String, offset: Int) {
            try {
                val daily = JSONObject(jsonText).getJSONObject("daily")
                val times = daily.getJSONArray("time")
                val codes = daily.optJSONArray("weather_code")
                val maxTemps = daily.getJSONArray("temperature_2m_max")
                val minTemps = daily.getJSONArray("temperature_2m_min")
                val precips = daily.getJSONArray("precipitation_sum")
                val winds = daily.getJSONArray("wind_speed_10m_max")

                val firstCode = codes?.optInt(offset, -1) ?: -1
                val firstWind = winds.optDouble(offset, 0.0)
                val bgRes = weatherBackgroundRes(firstCode, firstWind)
                views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val totalDays = maxTemps.length()

                for (slot in slotIds.indices) {
                    val dayIndex = offset + slot
                    if (dayIndex >= totalDays) {
                        views.setTextViewText(slotIds[slot], "--")
                        continue
                    }

                    val dateStr = times.optString(dayIndex, "")
                    val dayLabel = try {
                        val date = parser.parse(dateStr)
                        val cal = Calendar.getInstance().apply { time = date!! }
                        arabicWeekdays[cal.get(Calendar.DAY_OF_WEEK)] ?: "يوم"
                    } catch (_: Exception) {
                        "يوم"
                    }

                    val icon = weatherIcon(codes?.optInt(dayIndex, -1) ?: -1)
                    val maxT = maxTemps.optDouble(dayIndex, 0.0).toInt()
                    val minT = minTemps.optDouble(dayIndex, 0.0).toInt()
                    val rain = String.format(Locale.US, "%.1f", precips.optDouble(dayIndex, 0.0))
                    val wind = winds.optDouble(dayIndex, 0.0).toInt()

                    val cellText = "$dayLabel\n$icon\n${maxT}° / ${minT}°\n${rain}mm • ${wind}km"
                    views.setTextViewText(slotIds[slot], cellText)
                }
            } catch (_: Exception) {
                for (id in slotIds) {
                    views.setTextViewText(id, "--\n--\n--\n--")
                }
            }
        }

        private fun weatherBackgroundRes(code: Int, windSpeed: Double): Int {
            if (windSpeed >= 35.0 && code !in listOf(95, 96, 99)) {
                return R.drawable.bg_weather_wind
            }
            return when (code) {
                51, 53, 55, 61, 63, 65, 80, 81, 82 -> R.drawable.bg_weather_rain_overlay
                95, 96, 99 -> R.drawable.bg_weather_storm
                else -> R.drawable.bg_weather_sunny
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
