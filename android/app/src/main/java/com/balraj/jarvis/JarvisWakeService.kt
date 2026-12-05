package com.balraj.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class JarvisWakeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var active = false
    private var speaking = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, notification())
        if (!active) startListening()
        return START_STICKY
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Speech recognition is unavailable on this device.")
            stopSelf()
            return
        }
        active = true
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                handleHeard(heard)
                restart()
            }
            override fun onError(error: Int) { restart() }
        })
        listenAgain()
    }

    private fun listenAgain() {
        if (!active || speaking) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try { recognizer?.startListening(intent) } catch (_: Exception) { restart() }
    }

    private fun restart() {
        if (!active) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listenAgain() }, 700)
    }

    private fun handleHeard(phrase: String) {
        val normalized = phrase.trim()
        if (!normalized.startsWith("jarvis", true) && !normalized.startsWith("hey jarvis", true)) return
        val command = normalized.replace(Regex("(?i)^\\s*(hey\\s+)?jarvis[, ]*"), "").trim().lowercase(Locale.getDefault())
        val answer = when {
            command.isBlank() -> "Yes? I'm listening."
            "time" in command -> "The time is " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            "date" in command -> "Today is " + SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
            "who are you" in command -> "I am Jarvis, your personal assistant."
            "open youtube" in command || "open whatsapp" in command || "open google" in command ->
                "I heard your request. Please unlock your phone to open that app."
            else -> "I heard you say $command. I am listening."
        }
        speak(answer)
    }

    private fun speak(message: String) {
        speaking = true
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_wake_reply")
        handler.postDelayed({
            speaking = false
            restart()
        }, 2500)
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Jarvis is listening")
                .setContentText("Say “Hey Jarvis”. Tap to manage voice activation.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("Jarvis is listening")
                .setContentText("Say “Hey Jarvis”.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Jarvis voice activation", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun stopListening() {
        active = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The foreground service is deliberately independent of the activity task.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopListening()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.balraj.jarvis.START_WAKE"
        const val ACTION_STOP = "com.balraj.jarvis.STOP_WAKE"
        private const val CHANNEL_ID = "jarvis_voice_activation"
        private const val NOTIFICATION_ID = 4107
    }
}
