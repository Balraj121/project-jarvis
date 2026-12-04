package com.balraj.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var speech: TextToSpeech
    private lateinit var status: TextView
    private lateinit var routineList: LinearLayout
    private val prefs by lazy { getSharedPreferences("jarvis_data", MODE_PRIVATE) }
    private val routines = mutableListOf<String>()
    private val voiceRequest = 401

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speech = TextToSpeech(this, this)
        routines.addAll(prefs.getStringSet("routines", emptySet())?.toList()?.sorted() ?: emptyList())
        buildScreen()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(22, 24, 22, 24)
            setBackgroundColor(Color.rgb(3, 10, 21))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 25f
            letterSpacing = .28f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(89, 220, 255))
        }
        content.addView(title, matchWrap())
        content.addView(OrbView(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 330))
        status = TextView(this).apply {
            text = "SYSTEM ONLINE  •  READY"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(130, 190, 215))
            setPadding(0, 8, 0, 18)
        }
        content.addView(status, matchWrap())
        content.addView(makeButton("TAP TO SPEAK") { startVoiceInput() }, matchWrap())
        content.addView(makeButton("JARVIS, CALL ME") { showIncomingCall() }, matchWrap())
        content.addView(TextView(this).apply {
            text = "DAILY ROUTINE"; textSize = 15f; letterSpacing = .16f
            setTextColor(Color.rgb(89, 220, 255)); setPadding(0, 28, 0, 10)
        }, matchWrap())
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val input = EditText(this).apply {
            hint = "Add today's task or time"
            setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); textSize = 14f
            setSingleLine(true); setBackgroundColor(Color.rgb(13, 31, 49)); setPadding(12, 4, 12, 4)
        }
        row.addView(input, LinearLayout.LayoutParams(0, 52, 1f))
        row.addView(makeButton("ADD") {
            val value = input.text.toString().trim()
            if (value.isNotEmpty()) {
                routines.add(value); saveRoutines(); input.text.clear(); renderRoutines()
                speak("Added to today's routine: $value")
            }
        }, LinearLayout.LayoutParams(88, 52))
        content.addView(row, matchWrap())
        routineList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 10, 0, 0) }
        content.addView(routineList, matchWrap())
        content.addView(makeButton("READ MY DAY") { speak(dailySummary()) }, matchWrap())
        content.addView(TextView(this).apply {
            text = "Your routines stay on this device. Voice input uses the speech service available on your phone."
            textSize = 11f; setTextColor(Color.rgb(105, 135, 155)); gravity = Gravity.CENTER
            setPadding(0, 24, 0, 10)
        }, matchWrap())
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(page)
        renderRoutines()
    }

    private fun renderRoutines() {
        routineList.removeAllViews()
        if (routines.isEmpty()) routineList.addView(TextView(this).apply {
            text = "No tasks added yet."; setTextColor(Color.LTGRAY); textSize = 13f
        })
        routines.forEachIndexed { index, item ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            line.addView(TextView(this).apply {
                text = "•  $item"; textSize = 14f; setTextColor(Color.WHITE); setPadding(8, 10, 8, 10)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(makeButton("DONE") {
                routines.removeAt(index); saveRoutines(); renderRoutines()
            }, LinearLayout.LayoutParams(76, 42))
            routineList.addView(line, matchWrap())
        }
    }

    private fun saveRoutines() {
        prefs.edit().putStringSet("routines", routines.toSet()).apply()
        status.text = "SAVED ON THIS DEVICE  •  " + routines.size + " TASK(S)"
    }

    private fun dailySummary(): String {
        val day = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        return if (routines.isEmpty()) "Good day. It is $day. You have not added any tasks for today yet."
        else "Good day. Here is your routine for $day. " +
            routines.mapIndexed { i, s -> "Task " + (i + 1) + ": " + s + "." }.joinToString(" ") + " You can do this."
    }

    private fun showIncomingCall() {
        status.text = "INCOMING JARVIS CALL"
        val dialog = AlertDialog.Builder(this)
            .setTitle("J.A.R.V.I.S  •  INCOMING")
            .setMessage("Your daily briefing is ready. Answer to hear your routine.")
            .setPositiveButton("ANSWER") { _, _ -> speak(dailySummary()) }
            .setNegativeButton("DECLINE") { _, _ -> status.text = "SYSTEM ONLINE  •  READY" }
            .create()
        dialog.setOnDismissListener { status.text = "SYSTEM ONLINE  •  READY" }
        dialog.show()
    }

    private fun startVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: Jarvis, call me")
            }
            startActivityForResult(intent, voiceRequest)
        } catch (_: Exception) { status.text = "VOICE INPUT UNAVAILABLE ON THIS DEVICE" }
    }

    @Deprecated("Activity result callback retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == voiceRequest && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            status.text = "HEARD: $spoken"
            val command = spoken.lowercase(Locale.getDefault())
            when {
                "call me" in command || "call jarvis" in command -> showIncomingCall()
                "read" in command && ("routine" in command || "day" in command) -> speak(dailySummary())
                else -> speak("I heard you say: $spoken. Try saying Jarvis call me, or read my routine.")
            }
        }
    }

    private fun speak(message: String) {
        status.text = "JARVIS SPEAKING"
        speech.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_briefing")
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) speech.language = Locale.getDefault()
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setTextColor(Color.rgb(130, 230, 255))
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(12, 42, 65)))
        setOnClickListener { action() }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }

    override fun onDestroy() {
        if (::speech.isInitialized) speech.shutdown()
        super.onDestroy()
    }

    private class OrbView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var phase = 0f
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f; val cy = height / 2f
            val radius = minOf(width, height) * .43f
            paint.style = Paint.Style.FILL; paint.color = Color.rgb(5, 20, 38)
            canvas.drawCircle(cx, cy, radius * 1.13f, paint)
            for (ring in 0..3) {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = if (ring == 0) 2.5f else 1f
                paint.color = Color.argb(150 - ring * 25, 50, 195, 245)
                canvas.drawCircle(cx, cy, radius * (0.48f + ring * .16f), paint)
            }
            paint.style = Paint.Style.FILL
            for (i in 0 until 90) {
                val a = i * 2.399f + phase; val y = (i % 13 - 6) / 7f
                val rr = radius * kotlin.math.sqrt(1f - y * y)
                val x = cx + cos(a) * rr; val yy = cy + sin(a) * rr * .72f
                paint.color = Color.argb(100 + (i % 5) * 25, 70, 210, 255)
                canvas.drawCircle(x, yy, if (i % 7 == 0) 3f else 1.5f, paint)
            }
            paint.color = Color.argb(35, 45, 190, 255); canvas.drawCircle(cx, cy, radius * .43f, paint)
            phase += .008f; postInvalidateDelayed(32)
        }
    }
}
