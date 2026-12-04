package com.balraj.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.Build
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
import android.widget.Toast
import java.util.concurrent.Executors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var speech: TextToSpeech
    private lateinit var status: TextView
    private lateinit var routineList: LinearLayout
    private val prefs by lazy { getSharedPreferences("jarvis_data", MODE_PRIVATE) }
    private val routines = mutableListOf<String>()
    private var dayOffset = 0
    private val voiceRequest = 401
    private val assistantRoleRequest = 402
    private var geminiKey: String? = null
    private lateinit var aiInput: EditText
    private lateinit var aiOutput: TextView
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val aiHistory = mutableListOf<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speech = TextToSpeech(this, this)
        loadRoutinesForSelectedDay()
        if (intent?.action == Intent.ACTION_ASSIST && prefs.getBoolean("logged_in", false)) {
            buildScreen()
            window.decorView.post { startVoiceInput() }
        } else if (prefs.getBoolean("account_created", false)) showLoginScreen() else showSignupScreen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_ASSIST) {
            if (prefs.getBoolean("logged_in", false)) {
                buildScreen()
                window.decorView.post { startVoiceInput() }
            } else {
                showLoginScreen()
            }
        }
    }

    private fun requestDefaultAssistant() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            AlertDialog.Builder(this)
                .setTitle("ANDROID ASSISTANT SETTING")
                .setMessage("Automatic assistant selection requires Android 10 or newer. You can still open J.A.R.V.I.S normally on this phone.")
                .setPositiveButton("OK", null).show()
            return
        }
        val roleManager = getSystemService(RoleManager::class.java)
        if (roleManager == null || !roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            Toast.makeText(this, "This Android version does not offer the assistant role.", Toast.LENGTH_LONG).show()
            return
        }
        if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
            Toast.makeText(this, "J.A.R.V.I.S is already your default assistant.", Toast.LENGTH_LONG).show()
            status.text = "DEFAULT PHONE ASSISTANT ACTIVE"
            return
        }
        startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), assistantRoleRequest)
    }

    private fun showSignupScreen() {
        showAuthForm("CREATE YOUR J.A.R.V.I.S ACCOUNT", "Create account") { name, email, password ->
            if (name.isBlank() || email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Enter a valid name and email.", Toast.LENGTH_LONG).show()
                return@showAuthForm
            }
            if (password.length < 8) {
                Toast.makeText(this, "Use a password with at least 8 characters.", Toast.LENGTH_LONG).show()
                return@showAuthForm
            }
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = passwordHash(password, salt)
            prefs.edit()
                .putBoolean("account_created", true)
                .putString("account_name", name.trim())
                .putString("account_email", email.trim().lowercase(Locale.ROOT))
                .putString("account_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("account_hash", hash)
                .putBoolean("logged_in", true)
                .apply()
            Toast.makeText(this, "Account created on this phone.", Toast.LENGTH_LONG).show()
            buildScreen()
        }
    }

    private fun showLoginScreen() {
        showAuthForm("WELCOME BACK", "Log in") { _, email, password ->
            val savedEmail = prefs.getString("account_email", "").orEmpty()
            val saltText = prefs.getString("account_salt", null)
            val savedHash = prefs.getString("account_hash", null)
            if (email.trim().lowercase(Locale.ROOT) == savedEmail && saltText != null && savedHash != null &&
                passwordHash(password, Base64.decode(saltText, Base64.NO_WRAP)) == savedHash) {
                prefs.edit().putBoolean("logged_in", true).apply()
                buildScreen()
            } else {
                Toast.makeText(this, "Email or password is incorrect.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAuthForm(heading: String, actionLabel: String, onSubmit: (String, String, String) -> Unit) {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(Color.rgb(3, 10, 21))
        }
        page.addView(TextView(this).apply {
            text = "J.A.R.V.I.S"; textSize = 30f; gravity = Gravity.CENTER
            letterSpacing = .24f; setTextColor(Color.rgb(89, 220, 255))
        }, matchWrap())
        page.addView(TextView(this).apply {
            text = heading; textSize = 16f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(0, 18, 0, 24)
        }, matchWrap())
        val name = EditText(this).apply {
            hint = "Full name"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setSingleLine(true); setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(13, 31, 49))
        }
        val email = EditText(this).apply {
            hint = "Email address"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine(true); setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(13, 31, 49))
        }
        val password = EditText(this).apply {
            hint = "Password (8+ characters)"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true); setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(13, 31, 49))
        }
        if (heading == "CREATE YOUR J.A.R.V.I.S ACCOUNT") page.addView(name, LinearLayout.LayoutParams(-1, 54).apply { bottomMargin = 12 })
        page.addView(email, LinearLayout.LayoutParams(-1, 54).apply { bottomMargin = 12 })
        page.addView(password, LinearLayout.LayoutParams(-1, 54).apply { bottomMargin = 16 })
        page.addView(makeButton(actionLabel) { onSubmit(name.text.toString(), email.text.toString(), password.text.toString()) }, matchWrap())
        if (heading == "CREATE YOUR J.A.R.V.I.S ACCOUNT") {
            page.addView(makeButton("ALREADY HAVE AN ACCOUNT? LOG IN") { showLoginScreen() }, matchWrap())
        } else {
            page.addView(makeButton("CREATE A NEW ACCOUNT") { showSignupScreen() }, matchWrap())
        }
        page.addView(TextView(this).apply {
            text = "Local account • Stored only on this device"; textSize = 11f
            gravity = Gravity.CENTER; setTextColor(Color.rgb(105, 135, 155)); setPadding(0, 24, 0, 0)
        }, matchWrap())
        setContentView(page)
    }

    private fun showCloudSyncDialog() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 0)
        }
        fun field(hintText: String, secret: Boolean = false): EditText = EditText(this).apply {
            hint = hintText
            setSingleLine(true)
            if (secret) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val apiKeyField = field("Firebase Web API key").apply {
            setText(prefs.getString("firebase_api_key", ""))
        }
        val projectField = field("Firebase project ID").apply {
            setText(prefs.getString("firebase_project_id", ""))
        }
        val emailField = field("Cloud account email").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val passwordField = field("Cloud account password", true)
        form.addView(apiKeyField, matchWrap())
        form.addView(projectField, matchWrap())
        form.addView(emailField, matchWrap())
        form.addView(passwordField, matchWrap())
        val dialog = AlertDialog.Builder(this)
            .setTitle("J.A.R.V.I.S CLOUD SYNC")
            .setMessage("Enter your Firebase project details, then create a cloud account or sign in. Your password is sent directly to Firebase Authentication and is not saved by JARVIS.")
            .setView(form)
            .setNegativeButton("CANCEL", null)
            .setNeutralButton("CREATE ACCOUNT", null)
            .setPositiveButton("SIGN IN", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                connectCloud(apiKeyField.text.toString(), projectField.text.toString(),
                    emailField.text.toString(), passwordField.text.toString(), false, dialog)
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                connectCloud(apiKeyField.text.toString(), projectField.text.toString(),
                    emailField.text.toString(), passwordField.text.toString(), true, dialog)
            }
        }
        dialog.show()
    }

    private fun connectCloud(apiKey: String, projectId: String, email: String, password: String,
                             createAccount: Boolean, dialog: AlertDialog) {
        val cleanKey = apiKey.trim()
        val cleanProject = projectId.trim()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        if (cleanKey.isBlank() || cleanProject.isBlank() ||
            !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() || password.length < 6) {
            Toast.makeText(this, "Enter the Firebase API key, project ID, valid email and password (6+ characters).",
                Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putString("firebase_api_key", cleanKey)
            .putString("firebase_project_id", cleanProject).apply()
        dialog.dismiss()
        status.text = "CONNECTING TO FIREBASE..."
        aiExecutor.execute {
            try {
                val client = CloudSyncClient(cleanKey, cleanProject)
                if (createAccount) client.createAccount(cleanEmail, password)
                else client.signIn(cleanEmail, password)
                val synced = mutableMapOf<String, CloudRoutine>()
                for (offset in 0..1) {
                    val key = routineKey(offset)
                    val date = key.removePrefix("routines_")
                    val local = prefs.getStringSet(key, emptySet())?.toList().orEmpty()
                    val localTime = prefs.getLong("routine_updated_$date", 0L)
                    synced[key] = client.syncRoutine(date, local, localTime)
                }
                runOnUiThread {
                    synced.forEach { (key, cloud) ->
                        val date = key.removePrefix("routines_")
                        prefs.edit().putStringSet(key, cloud.tasks.toSet())
                            .putLong("routine_updated_$date", cloud.updatedAt).apply()
                    }
                    loadRoutinesForSelectedDay()
                    renderRoutines()
                    status.text = "CLOUD SYNC COMPLETE  •  " + cleanEmail
                    speak("Cloud account connected. Your routines are synchronized.")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "CLOUD SYNC FAILED"
                    AlertDialog.Builder(this).setTitle("CLOUD SYNC ERROR")
                        .setMessage(e.message ?: "Check your Firebase setup and internet connection.")
                        .setPositiveButton("OK", null).show()
                }
            }
        }
    }

    private fun passwordHash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, 60000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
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
        content.addView(makeButton("MAKE J.A.R.V.I.S DEFAULT ASSISTANT") { requestDefaultAssistant() }, matchWrap())
        content.addView(makeButton("LOG OUT") { prefs.edit().putBoolean("logged_in", false).apply(); showLoginScreen() }, matchWrap())
        content.addView(makeButton("CLOUD ACCOUNT / SYNC") { showCloudSyncDialog() }, matchWrap())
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
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        dayRow.addView(makeButton("TODAY") { selectDay(0) }, LinearLayout.LayoutParams(0, 48, 1f))
        dayRow.addView(makeButton("TOMORROW") { selectDay(1) }, LinearLayout.LayoutParams(0, 48, 1f))
        content.addView(dayRow, matchWrap())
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
            text = "J.A.R.V.I.S  //  AI CORE"; textSize = 15f; letterSpacing = .16f
            setTextColor(Color.rgb(89, 220, 255)); setPadding(0, 28, 0, 10)
        }, matchWrap())
        aiOutput = TextView(this).apply {
            text = "AI CORE STANDBY\\nConnect your Gemini key to begin intelligent conversations."
            textSize = 13f; setTextColor(Color.rgb(190, 220, 235))
            setPadding(14, 14, 14, 14); setBackgroundColor(Color.rgb(8, 24, 40))
        }
        content.addView(aiOutput, matchWrap())
        aiInput = EditText(this).apply {
            hint = "Ask JARVIS anything..."
            setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); textSize = 14f
            setBackgroundColor(Color.rgb(13, 31, 49)); setPadding(12, 4, 12, 4)
        }
        content.addView(aiInput, LinearLayout.LayoutParams(-1, 52))
        content.addView(makeButton("CONNECT AI KEY") { showApiKeyDialog() }, matchWrap())
        content.addView(makeButton("SEND TO JARVIS") { sendToAi() }, matchWrap())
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
        val date = routineKey().removePrefix("routines_")
        prefs.edit().putStringSet(routineKey(), routines.toSet())
            .putLong("routine_updated_$date", System.currentTimeMillis()).apply()
        status.text = "SAVED ON THIS DEVICE  •  " + routines.size + " TASK(S)"
    }

    private fun routineKey(offset: Int = dayOffset): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, offset)
        return "routines_" + SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(calendar.time)
    }

    private fun loadRoutinesForSelectedDay() {
        routines.clear()
        routines.addAll(prefs.getStringSet(routineKey(), emptySet())?.toList()?.sorted() ?: emptyList())
    }

    private fun selectDay(offset: Int) {
        dayOffset = offset
        loadRoutinesForSelectedDay()
        renderRoutines()
        status.text = if (offset == 0) "EDITING TODAY'S ROUTINE" else "EDITING TOMORROW'S ROUTINE"
    }

    private fun dailySummary(): String {
        val today = prefs.getStringSet(routineKey(0), emptySet())?.toList()?.sorted().orEmpty()
        val tomorrow = prefs.getStringSet(routineKey(1), emptySet())?.toList()?.sorted().orEmpty()
        val todayLabel = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        val tomorrowCalendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        val tomorrowLabel = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(tomorrowCalendar.time)
        fun tasks(items: List<String>): String =
            if (items.isEmpty()) "No tasks added." else items.mapIndexed { i, task ->
                "Task " + (i + 1) + ": " + task + "."
            }.joinToString(" ")
        return "Good day. Here is your briefing. Today's routine for $todayLabel: " +
            tasks(today) + " Tomorrow's routine for $tomorrowLabel: " + tasks(tomorrow) +
            " Have a productive day."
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
        if (requestCode == assistantRoleRequest) {
            val granted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
            status.text = if (granted) "DEFAULT PHONE ASSISTANT ACTIVE" else "DEFAULT ASSISTANT NOT CHANGED"
            Toast.makeText(this, if (granted) "J.A.R.V.I.S is now your default assistant." else "Assistant selection was not approved.",
                Toast.LENGTH_LONG).show()
            return
        }
        if (requestCode == voiceRequest && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            status.text = "HEARD: $spoken"
            val command = spoken.lowercase(Locale.getDefault())
            when {
                "call me" in command || "call jarvis" in command -> showIncomingCall()
                "read" in command && ("routine" in command || "day" in command) -> speak(dailySummary())
                else -> { if (geminiKey != null) sendPromptToAi(spoken) else speak("I heard you say: $spoken. Connect your AI key to enable intelligent conversations.") }
            }
        }
    }

    private fun showApiKeyDialog() {
        val field = EditText(this).apply {
            hint = "Paste Gemini API key"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("CONNECT GEMINI AI")
            .setMessage("Your key stays in memory only and is cleared when JARVIS closes. Do not share your key.")
            .setView(field)
            .setPositiveButton("CONNECT") { _, _ ->
                val key = field.text.toString().trim()
                if (key.isNotEmpty()) {
                    geminiKey = key
                    aiOutput.text = "AI CORE CONNECTED\\nGemini is ready. Ask me something."
                    status.text = "AI CORE CONNECTED"
                } else Toast.makeText(this, "Enter a key to connect.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun sendToAi() {
        val prompt = aiInput.text.toString().trim()
        if (prompt.isEmpty()) return
        aiInput.text.clear()
        sendPromptToAi(prompt)
    }

    private fun sendPromptToAi(prompt: String) {
        val key = geminiKey
        if (key.isNullOrBlank()) {
            aiOutput.text = "AI CORE OFFLINE\\nTap CONNECT AI KEY to enable conversations."
            return
        }
        aiOutput.text = "YOU  ›  $prompt\\n\\nJ.A.R.V.I.S  ›  THINKING..."
        status.text = "AI CORE PROCESSING"
        aiExecutor.execute {
            try {
                val answer = GeminiClient(key).reply(prompt, aiHistory.toList())
                aiHistory.add("user" to prompt)
                aiHistory.add("model" to answer)
                while (aiHistory.size > 12) aiHistory.removeAt(0)
                runOnUiThread {
                    aiOutput.text = "YOU  ›  $prompt\\n\\nJ.A.R.V.I.S  ›  $answer"
                    status.text = "AI CORE ONLINE"
                    speak(answer)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    aiOutput.text = "AI CORE ERROR\\n${e.message ?: "Please check your connection and API key."}"
                    status.text = "AI CORE CONNECTION ERROR"
                }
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
        aiExecutor.shutdownNow()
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
