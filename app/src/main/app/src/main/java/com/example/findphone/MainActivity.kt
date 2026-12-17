package com.example.findphone

import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private var statusView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashLogger()
        super.onCreate(savedInstanceState)

        try {
            val scroll = ScrollView(this)
            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.VERTICAL
            layout.setPadding(40, 80, 40, 40)

            val title = TextView(this)
            title.text = "أين أنت يا هاتفي"
            title.textSize = 24f

            val status = TextView(this)
            status.textSize = 15f
            status.setPadding(0, 24, 0, 24)
            statusView = status

            val savedCrash = readSavedCrashLog()
            if (savedCrash != null) {
                status.text = "تم العثور على سجل انهيار سابق:\n\n$savedCrash"
            } else {
                status.text = "الواجهة فتحت بنجاح ولا يوجد سجل انهيار سابق."
            }

            val clearBtn = Button(this)
            clearBtn.text = "مسح سجل الانهيار"
            clearBtn.setOnClickListener {
                clearCrashLogs()
                status.text = "تم مسح سجل الانهيار."
            }

            val testBtn = Button(this)
            testBtn.text = "اختبار عمل التطبيق"
            testBtn.setOnClickListener {
                Toast.makeText(this, "التطبيق يعمل طبيعياً", Toast.LENGTH_SHORT).show()
            }

            layout.addView(title)
            layout.addView(status)
            layout.addView(testBtn)
            layout.addView(clearBtn)
            scroll.addView(layout)

            setContentView(scroll)
        } catch (e: Throwable) {
            val trace = throwableToString(e)
            writeCrashToDisk(trace)
            showFallbackError(trace)
        }
    }

    private fun installCrashLogger() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = "Thread: ${thread.name}\n\n" + throwableToString(throwable)
                writeCrashToDisk(trace)
            } catch (_: Throwable) {
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun throwableToString(t: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        t.printStackTrace(pw)
        pw.flush()
        return sw.toString()
    }

    private fun writeCrashToDisk(content: String) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val fullText = "Time: $stamp\n\n$content\n"

        // محاولة الحفظ في مجلد التنزيلات Download
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloadsDir != null) {
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val file = File(downloadsDir, "crash_log.txt")
                FileOutputStream(file, false).use { it.write(fullText.toByteArray(Charsets.UTF_8)) }
            }
        } catch (_: Throwable) {
        }

        // حفظ نسخة احتياطية داخل مجلد التطبيق لضمان قراءتها عند إعادة الفتح
        try {
            val appDir = getExternalFilesDir(null) ?: filesDir
            val backupFile = File(appDir, "last_crash.txt")
            FileOutputStream(backupFile, false).use { it.write(fullText.toByteArray(Charsets.UTF_8)) }
        } catch (_: Throwable) {
        }
    }

    private fun readSavedCrashLog(): String? {
        return try {
            val appDir = getExternalFilesDir(null) ?: filesDir
            val backupFile = File(appDir, "last_crash.txt")
            if (backupFile.exists()) backupFile.readText(Charsets.UTF_8) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun clearCrashLogs() {
        try {
            val appDir = getExternalFilesDir(null) ?: filesDir
            val backupFile = File(appDir, "last_crash.txt")
            if (backupFile.exists()) backupFile.delete()

            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dlFile = File(downloadsDir, "crash_log.txt")
            if (dlFile.exists()) dlFile.delete()
        } catch (_: Throwable) {
        }
    }

    private fun showFallbackError(trace: String) {
        try {
            val tv = TextView(this)
            tv.text = trace
            tv.textSize = 12f
            tv.setPadding(24, 48, 24, 24)
            setContentView(tv)
        } catch (_: Throwable) {
        }
    }
}
