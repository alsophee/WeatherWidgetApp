package com.alsophee.weatherwidgetapp

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var cities: MutableList<String>
    private lateinit var adapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        val savedCities = prefs.getStringSet("cities_list", null)
        cities = if (savedCities.isNullOrEmpty()) {
            mutableListOf("صرمان", "الزاوية", "طرابلس", "بنغازي", "تونس", "القاهرة")
        } else {
            savedCities.toMutableList()
        }

        val currentCity = prefs.getString("selected_city", "صرمان") ?: "صرمان"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(32, 48, 32, 32)
        }

        val title = TextView(this).apply {
            text = "المدينة الحالية للودجت: $currentCity"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, 24)
        }

        val inputCity = EditText(this).apply {
            hint = "اكتب اسم مدينة أو دولة أخرى..."
        }

        val addBtn = Button(this).apply {
            text = "إضافة المدينة إلى القائمة"
        }

        val listView = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, cities)
        listView.adapter = adapter

        addBtn.setOnClickListener {
            val newCity = inputCity.text.toString().trim()
            if (newCity.isNotEmpty() && !cities.contains(newCity)) {
                cities.add(newCity)
                prefs.edit().putStringSet("cities_list", cities.toSet()).apply()
                adapter.notifyDataSetChanged()
                inputCity.text.clear()
                Toast.makeText(this, "تمت إضافة $newCity", Toast.LENGTH_SHORT).show()
            }
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            val selected = cities[position]
            prefs.edit().putString("selected_city", selected).apply()
            title.text = "المدينة الحالية للودجت: $selected"

            val manager = AppWidgetManager.getInstance(this)
            val ids = manager.getAppWidgetIds(ComponentName(this, WeatherWidgetProvider::class.java))
            val updateIntent = Intent(this, WeatherWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            sendBroadcast(updateIntent)
            Toast.makeText(this, "تم ضبط الودجت على: $selected", Toast.LENGTH_SHORT).show()
        }

        root.addView(title)
        root.addView(inputCity)
        root.addView(addBtn)
        root.addView(listView)
        setContentView(root)
    }
}
