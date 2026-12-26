package com.alsophee.weatherwidgetapp

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val titleView = TextView(this).apply {
            text = "WeatherWidgetApp"
            textSize = 24f
            setPadding(48, 96, 48, 48)
        }

        setContentView(titleView)
    }
}
