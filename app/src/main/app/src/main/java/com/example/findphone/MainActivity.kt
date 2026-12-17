package com.example.findphone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (granted(Manifest.permission.RECORD_AUDIO)) startListening()
        else toast("لا يمكن الاستماع بدون إذن الميكروفون")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            fitsSystemWindows = true
            setPadding(48, 48, 48, 48)
        }
        root.addView(TextView(this).apply {
            text = "قل: «وينك» أو «يا هاتفي» أو «أين أنت»"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        })

        fun button(label: String, action: () -> Unit): Button {
            return Button(this).apply {
                text = label
                setOnClickListener { action() }
                root.addView(this)
            }
        }

        button("بدء الاستماع") { requestAndStart() }
        button("🔊 اختبار الصوت الآن") {
            ContextCompat.startForegroundService(
                this,
                Intent(this, ListenService::class.java).setAction(ListenService.TEST_ALERT)
            )
        }
        button("⛔ إيقاف التنبيه") {
            if (ListenService.alerting) {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, ListenService::class.java).setAction(ListenService.STOP_ALERT)
                )
            } else toast("لا يوجد تنبيه الآن")
        }.apply {
            textSize = 22f
            setTextColor(android.graphics.Color.RED)
            minHeight = 180
        }
        button("إيقاف الخدمة") { stopService(Intent(this, ListenService::class.java)) }
        button("استثناء من توفير البطارية") { ignoreBatteryOptimizations() }
        setContentView(root)
    }

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun requestAndStart() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filterNot(::granted)
        if (missing.isEmpty()) startListening() else permissions.launch(missing.toTypedArray())
    }

    private fun startListening() {
        ContextCompat.startForegroundService(this, Intent(this, ListenService::class.java))
        toast("بدأ الاستماع")
    }

    private fun ignoreBatteryOptimizations() {
        if (getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) {
            toast("التطبيق مستثنى بالفعل")
        } else {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
