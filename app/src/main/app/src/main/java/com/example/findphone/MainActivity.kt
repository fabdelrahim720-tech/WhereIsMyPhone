package com.example.findphone

import android.Manifest
import android.app.Activity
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
import java.util.Locale

class MainActivity : Activity() {

    private val requestMicCode = 101
    private val requestSpeechCode = 102

    private var ringtonePlayer: MediaPlayer? = null
    private var statusText: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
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
            title.setPadding(0, 0, 0, 24)

            val status = TextView(this)
            status.text = "التطبيق يعمل الآن بنجاح"
            status.textSize = 16f
            status.setTextColor(Color.GREEN)
            status.gravity = Gravity.CENTER
            status.setPadding(0, 0, 0, 36)
            statusText = status

            val listenBtn = Button(this)
            listenBtn.text = "اسمع: أين يا هاتفي"
            listenBtn.setOnClickListener {
                checkMicAndListen()
            }

            val alarmBtn = Button(this)
            alarmBtn.text = "اختبار صوت التنبيه"
            alarmBtn.setOnClickListener {
                statusText?.text = "تشغيل صوت التنبيه..."
                startAlarmSound()
            }

            val stopBtn = Button(this)
            stopBtn.text = "إيقاف الصوت"
            stopBtn.setOnClickListener {
                stopAlarmSound()
                statusText?.text = "تم إيقاف الصوت"
            }

            root.addView(title)
            root.addView(status)
            root.addView(listenBtn)
            root.addView(alarmBtn)
            root.addView(stopBtn)

            setContentView(root)
        } catch (e: Throwable) {
            val errView = TextView(this)
            errView.text = "خطأ أثناء فتح الواجهة:\n${e.javaClass.name}\n${e.message}"
            errView.setTextColor(Color.RED)
            errView.textSize = 14f
            errView.setPadding(32, 32, 32, 32)
            setContentView(errView)
        }
    }

    private fun checkMicAndListen() {
        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startSpeechRecognizer()
            } else {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestMicCode)
            }
        } catch (e: Throwable) {
            statusText?.text = "خطأ في صلاحية الميكروفون: ${e.message}"
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestMicCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startSpeechRecognizer()
            } else {
                statusText?.text = "يلزم السماح بالميكروفون"
            }
        }
    }

    private fun startSpeechRecognizer() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "قل: أين يا هاتفي")
            startActivityForResult(intent, requestSpeechCode)
        } catch (e: Throwable) {
            statusText?.text = "التعرف على الصوت غير مدعوم هنا: ${e.message}"
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestSpeechCode) {
            if (resultCode == RESULT_OK && data != null) {
                val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val heard = results?.joinToString(" ")?.lowercase(Locale.getDefault()) ?: ""
                if (heard.contains("أين") || heard.contains("هاتفي") || heard.contains("وين")) {
                    statusText?.text = "تم سماع: $heard\nتشغيل التنبيه!"
                    startAlarmSound()
                } else {
                    statusText?.text = "سمعت: $heard\nجرّب قول: أين يا هاتفي"
                }
            } else {
                statusText?.text = "لم يتم التقاط صوت"
            }
        }
    }

    private fun startAlarmSound() {
        stopAlarmSound()
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)

            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

            val player = MediaPlayer()
            player.setDataSource(applicationContext, uri)
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.isLooping = true
            player.prepare()
            player.start()
            ringtonePlayer = player
        } catch (e: Throwable) {
            statusText?.text = "تعذر تشغيل التنبيه: ${e.message}"
        }
    }

    private fun stopAlarmSound() {
        try {
            ringtonePlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Throwable) {
        } finally {
            ringtonePlayer = null
        }
    }

    override fun onDestroy() {
        stopAlarmSound()
        super.onDestroy()
    }
}
