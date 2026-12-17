package com.example.findphone

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.BLACK)
        root.setPadding(40, 40, 40, 40)

        val title = TextView(this)
        title.text = "أين أنت يا هاتفي"
        title.textSize = 24f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER

        val status = TextView(this)
        status.text = "الواجهة فتحت بدون إغلاق"
        status.textSize = 18f
        status.setTextColor(Color.GREEN)
        status.gravity = Gravity.CENTER
        status.setPadding(0, 24, 0, 32)

        val btn = Button(this)
        btn.text = "اختبار الزر"
        btn.setOnClickListener {
            status.text = "الزر يعمل بشكل طبيعي!"
        }

        root.addView(title)
        root.addView(status)
        root.addView(btn)

        setContentView(root)
    }
}
