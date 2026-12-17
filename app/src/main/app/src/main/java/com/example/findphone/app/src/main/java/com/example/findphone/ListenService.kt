package com.example.findphone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

class ListenService : Service(), RecognitionListener {

    companion object {
        const val TEST_ALERT = "com.example.findphone.TEST_ALERT"
        const val STOP_ALERT = "com.example.findphone.STOP_ALERT"
        private const val TAG = "FindPhoneService"
        private const val CHANNEL_ID = "find_phone_channel"
        private const val NOTIF_ID = 101
        private val TRIGGERS = listOf(
            "وينك", "وينك يا هاتف", "وينك يا هاتفي",
            "يا هاتف", "يا هاتفي",
            "أين أنت", "وين أنت", "أين هاتفي", "وين هاتفي"
        )

        @Volatile
        var alerting = false
            private set
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var savedRingVolume: Int? = null
    private var savedMusicVolume: Int? = null
    private var savedAlarmVolume: Int? = null

    private val restartRunnable = Runnable { startRecognizer() }
    private val alertRunnable = object : Runnable {
        override fun run() {
            if (!alerting) return
            speakAlertOnce()
            handler.postDelayed(this, 3500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
        initTts()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        when (intent?.action) {
            TEST_ALERT -> {
                triggerAlert()
                return START_STICKY
            }
            STOP_ALERT -> {
                stopAlert()
                return START_STICKY
            }
        }
        if (!alerting) startRecognizer()
        return START_STICKY
    }

    override fun onDestroy() {
        stopAlert()
        handler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        tts?.stop()
        tts?.shutdown()
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIF_ID, notif, type)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, ListenService::class.java).setAction(STOP_ALERT),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("حارس الهاتف نشط")
            .setContentText(if (alerting) "ينادي: أنا هنا يا حسن" else "يستمع لندائك في الخلفية")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف التنبيه", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "استماع نداء الهاتف", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$TAG:WakeLock").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arabic = Locale("ar")
                val res = tts?.setLanguage(arabic)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
                tts?.setSpeechRate(0.95f)
                tts?.setPitch(1.05f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        if (!alerting) scheduleRestart(300L)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (!alerting) scheduleRestart(500L)
                    }
                })
                ttsReady = true
            }
        }
    }

    private fun startRecognizer() {
        if (alerting) return
        handler.removeCallbacks(restartRunnable)
        destroyRecognizer()

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            scheduleRestart(2000L)
            return
        }

        val sr = SpeechRecognizer.createSpeechRecognizer(this)
        sr.setRecognitionListener(this)
        recognizer = sr

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }

        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "startListening failed", e)
            scheduleRestart(1200L)
        }
    }

    private fun destroyRecognizer() {
        recognizer?.setRecognitionListener(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun scheduleRestart(delayMs: Long) {
        if (alerting) return
        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, delayMs)
    }

    private fun checkMatches(results: Bundle?) {
        if (alerting || results == null) return
        val list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        val combined = list.joinToString(" ") { normalizeArabic(it) }
        if (TRIGGERS.any { combined.contains(normalizeArabic(it)) }) {
            triggerAlert()
        }
    }

    private fun normalizeArabic(s: String): String {
        return s.lowercase(Locale("ar"))
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun triggerAlert() {
        if (alerting) return
        alerting = true
        handler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        maximizeVolumes()
        updateNotification()
        handler.removeCallbacks(alertRunnable)
        handler.post(alertRunnable)
    }

    fun stopAlert() {
        if (!alerting) return
        alerting = false
        handler.removeCallbacks(alertRunnable)
        tts?.stop()
        restoreVolumes()
        updateNotification()
        scheduleRestart(600L)
    }

    private fun speakAlertOnce() {
        maximizeVolumes()
        val params = Bundle().apply {
            putInt(
                TextToSpeech.Engine.KEY_PARAM_STREAM,
                AudioManager.STREAM_ALARM
            )
        }
        if (ttsReady && tts != null) {
            tts?.speak("أنا هنا يا حسن", TextToSpeech.QUEUE_FLUSH, params, "alert_utt")
        } else {
            initTts()
        }
    }

    private fun maximizeVolumes() {
        val am = getSystemService(AudioManager::class.java)
        if (savedRingVolume == null) savedRingVolume = am.getStreamVolume(AudioManager.STREAM_RING)
        if (savedMusicVolume == null) savedMusicVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (savedAlarmVolume == null) savedAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        try {
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0)
            am.setStreamVolume(AudioManager.STREAM_RING, am.getStreamMaxVolume(AudioManager.STREAM_RING), 0)
        } catch (_: SecurityException) {
            try {
                am.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_RAISE, 0)
            } catch (_: Exception) {
            }
        }
        val _unused = attrs
    }

    private fun restoreVolumes() {
        val am = getSystemService(AudioManager::class.java)
        try {
            savedAlarmVolume?.let { am.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) }
            savedMusicVolume?.let { am.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
            savedRingVolume?.let { am.setStreamVolume(AudioManager.STREAM_RING, it, 0) }
        } catch (_: Exception) {
        }
        savedRingVolume = null
        savedMusicVolume = null
        savedAlarmVolume = null
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}

    override fun onError(error: Int) {
        if (!alerting) {
            val delay = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 250L
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 800L
                else -> 600L
            }
            scheduleRestart(delay)
        }
    }

    override fun onResults(results: Bundle?) {
        checkMatches(results)
        if (!alerting) scheduleRestart(200L)
    }

    override fun onPartialResults(partialResults: Bundle?) {
        checkMatches(partialResults)
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
