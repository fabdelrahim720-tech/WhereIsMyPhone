package com.example.findphone

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.VERTICAL
            layout.setPadding(40, 80, 40, 40)

            val tv = TextView(this)
            tv.text = "أين أنت يا هاتفي"
            tv.textSize = 24f

            val btn = Button(this)
            btn.text = "اختبار"
            btn.setOnClickListener {
                Toast.makeText(this, "يعمل بنجاح", Toast.LENGTH_SHORT).show()
            }

            layout.addView(tv)
            layout.addView(btn)
            setContentView(layout)
        } catch (e: Throwable) {
            Toast.makeText(this, "خطأ: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
