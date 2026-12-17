package com.example.findphone

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var ringtonePlayer: MediaPlayer? = null
    private lateinit var statusText: TextView

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (::statusText.isInitialized) {
            statusText.text = if (granted) {
                "تم منح إذن الميكروفون. جاهز للاستماع أو الاختبار"
            } else {
                "لم يتم منح إذن الميكروفون، لكن يمكنك اختبار الصوت"
            }
        }
    }

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            if (result.resultCode == RESULT_OK) {
                val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val heardText = matches?.joinToString(" ")?.lowercase(Locale.getDefault()) ?: ""

                if (heardText.contains("أين") || heardText.contains("هاتفي") || heardText.contains("وين")) {
                    statusText.text = "تم سماع: \"$heardText\"\nجاري تشغيل التنبيه!"
                    startAlarmSound()
                } else {
                    statusText.text = "تم سماع: \"$heardText\"\nقل: أين يا هاتفي"
                }
            } else {
                statusText.text = "لم يتم التقاط صوت، حاول مرة أخرى"
            }
        } catch (e: Exception) {
            statusText.text = "خطأ في نتيجة الصوت: ${e.message}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#121212"))
                setPadding(48, 48, 48, 48)
            }

            val titleText = TextView(this).apply {
                text = "أين أنت يا هاتفي"
                textSize = 26f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 32)
            }

            statusText = TextView(this).apply {
                text = "جاهز للاستماع أو الاختبار"
                textSize = 18f
                setTextColor(Color.parseColor("#A5D6A7"))
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 48)
            }

            val listenButton = Button(this).apply {
                text = "اسمع: أين يا هاتفي"
                textSize = 18f
                setPadding(32, 28, 32, 28)
                setOnClickListener { startVoiceListening() }
            }

            val testAlarmButton = Button(this).apply {
                text = "اختبار صوت التنبيه"
                textSize = 16f
                setPadding(32, 24, 32, 24)
                setOnClickListener {
                    statusText.text = "تشغيل صوت التنبيه..."
                    startAlarmSound()
                }
            }

            val stopAlarmButton = Button(this).apply {
                text = "إيقاف الصوت"
                textSize = 16f
                setPadding(32, 24, 32, 24)
                setOnClickListener {
                    stopAlarmSound()
                    statusText.text = "تم إيقاف الصوت"
                }
            }

            val spacer1 = TextView(this).apply { height = 24 }
            val spacer2 = TextView(this).apply { height = 24 }

            layout.addView(titleText)
            layout.addView(statusText)
            layout.addView(listenButton)
            layout.addView(spacer1)
            layout.addView(testAlarmButton)
            layout.addView(spacer2)
            layout.addView(stopAlarmButton)

            setContentView(layout)

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } catch (e: Exception) {
            val errorView = TextView(this).apply {
                text = "حدث خطأ أثناء التشغيل:\n${e.javaClass.simpleName}: ${e.message}"
                textSize = 16f
                setTextColor(Color.RED)
                setPadding(32, 32, 32, 32)
            }
            setContentView(errorView)
        }
    }

    private fun startVoiceListening() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "قل: أين يا هاتفي")
            }
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            statusText.text = "خدمة التعرف على الصوت غير متاحة أو حدث خطأ: ${e.message}"
        }
    }

    private fun startAlarmSound() {
        stopAlarmSound()
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)

            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

            ringtonePlayer = MediaPlayer().apply {
                setDataSource(applicationContext, alarmUri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            statusText.text = "تعذر تشغيل صوت التنبيه: ${e.message}"
        }
    }

    private fun stopAlarmSound() {
        try {
            ringtonePlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {
        } finally {
            ringtonePlayer = null
        }
    }

    override fun onDestroy() {
        stopAlarmSound()
        super.onDestroy()
    }
}
