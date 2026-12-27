package com.alsophee.weatherwidgetapp

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class CityDetailsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "تفاصيل الطقس (الضغط الجوي وجودة الهواء)"
            textSize = 18f
            setPadding(32, 64, 32, 32)
        }
        setContentView(tv)
    }
}
