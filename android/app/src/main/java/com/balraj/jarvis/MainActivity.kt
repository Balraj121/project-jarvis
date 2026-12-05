package com.balraj.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var wakeCallback: ((String) -> Unit)? = null
    private var wakeListening = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }
        setContent {
            JarvisScreen(
                onSpeak = { text -> speak(text) },
                onCommand = { command -> handleCommand(command) },
                onStartWake = { callback -> startWakeListening(callback) },
                onStopWake = { stopWakeListening() }
            )
        }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun startWakeListening(onHeard: (String) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onHeard("__ERROR__Speech recognition is not available on this phone.")
            return
        }
        wakeCallback = onHeard
        wakeListening = true
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                val cleaned = heard.replace(Regex("(?i)^\\s*(hey\\s+)?jarvis[, ]*"), "").trim()
                if (heard.startsWith("jarvis", true) || heard.startsWith("hey jarvis", true)) {
                    wakeCallback?.invoke(cleaned.ifBlank { "__WAKE__" })
                }
                restartWakeRecognition()
            }
            override fun onError(error: Int) { restartWakeRecognition() }
        })
        beginWakeRecognition()
    }

    private fun beginWakeRecognition() {
        if (!wakeListening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try { speechRecognizer?.startListening(intent) } catch (_: Exception) { restartWakeRecognition() }
    }

    private fun restartWakeRecognition() {
        if (!wakeListening) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ beginWakeRecognition() }, 450)
    }

    private fun stopWakeListening() {
        wakeListening = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        wakeCallback = null
    }

    private fun handleCommand(raw: String): String {
        val command = raw.lowercase(Locale.getDefault()).trim()
        return when {
            command.contains("open youtube") -> {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://youtube.com")))
                "Opening YouTube."
            }
            command.contains("open google") || command.startsWith("search") -> {
                val query = command.removePrefix("search").trim().ifBlank { "Google" }
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(query))))
                "Searching the web."
            }
            command.contains("open whatsapp") -> {
                val launch = packageManager.getLaunchIntentForPackage("com.whatsapp")
                if (launch != null) startActivity(launch) else startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://whatsapp.com")))
                "Opening WhatsApp."
            }
            command.contains("time") -> "The time is " + java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date())
            command.contains("date") -> "Today is " + java.text.SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(java.util.Date())
            command.contains("who are you") || command.contains("introduce") -> "I am Jarvis, your Android assistant. At your service."
            else -> "I heard: $raw. More assistant skills can be connected in a future update."
        }
    }

    override fun onStop() {
        stopWakeListening()
        super.onStop()
    }

    override fun onDestroy() {
        stopWakeListening()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun JarvisScreen(
    onSpeak: (String) -> Unit,
    onCommand: (String) -> String,
    onStartWake: ((String) -> Unit) -> Unit,
    onStopWake: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var wakeEnabled by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("VOICE ACTIVATION OFF") }
    val messages = remember { mutableStateListOf("Jarvis" to "Systems online. Say “Hey Jarvis” to get my attention.") }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            wakeEnabled = true
            status = "LISTENING FOR JARVIS"
            onStartWake { heard ->
                when {
                    heard.startsWith("__ERROR__") -> {
                        status = "VOICE RECOGNITION UNAVAILABLE"
                        wakeEnabled = false
                    }
                    heard == "__WAKE__" -> {
                        val reply = "Yes? I'm listening."
                        messages.add("Jarvis" to reply)
                        onSpeak(reply)
                    }
                    else -> {
                        messages.add("You" to heard)
                        val reply = onCommand(heard)
                        messages.add("Jarvis" to reply)
                        onSpeak(reply)
                    }
                }
            }
        } else {
            status = "MICROPHONE PERMISSION NEEDED"
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Color(0xFF050A13), surface = Color(0xFF101B2B),
        primary = Color(0xFF39D8FF), secondary = Color(0xFF8B9DFF)
    )) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF071526), Color(0xFF03060D))))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("J.A.R.V.I.S", color = Color(0xFF48DFFF), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("PERSONAL AI ASSISTANT", color = Color(0xFF8DA9C4), fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Text("● ONLINE", color = Color(0xFF5CFFB0), fontSize = 11.sp)
            }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(174.dp).background(Color(0x2239D8FF), CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(138.dp).background(Color(0x3339D8FF), CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(104.dp).background(Brush.radialGradient(listOf(Color(0xFF63E7FF), Color(0xFF12608A), Color(0xFF081B33))), CircleShape))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(status, color = if (wakeEnabled) Color(0xFF5CFFB0) else Color(0xFF8DA9C4), fontSize = 11.sp, letterSpacing = 1.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Voice activation", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = wakeEnabled, onCheckedChange = { enabled ->
                    if (enabled) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        onStopWake()
                        wakeEnabled = false
                        status = "VOICE ACTIVATION OFF"
                    }
                })
            }
            Text("When enabled, Jarvis listens for “Hey Jarvis” while this app is open. The microphone is not used after you leave the app.", color = Color(0xFF7D91A8), fontSize = 10.sp)
            Spacer(Modifier.height(14.dp))
            Text("CONVERSATION", color = Color(0xFF8DA9C4), fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(messages.reversed()) { item ->
                    val isJarvis = item.first == "Jarvis"
                    Column(
                        Modifier.fillMaxWidth().background(
                            if (isJarvis) Color(0xFF10263A) else Color(0xFF18202D),
                            RoundedCornerShape(14.dp)
                        ).padding(13.dp)
                    ) {
                        Text(item.first.uppercase(), color = if (isJarvis) Color(0xFF48DFFF) else Color(0xFFB6C4D5), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(item.second, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("Message Jarvis…", color = Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF39D8FF), unfocusedBorderColor = Color(0xFF34506A)
                    ), shape = RoundedCornerShape(16.dp), singleLine = true
                )
                Button(onClick = {
                    if (input.isNotBlank()) {
                        val sent = input.trim()
                        messages.add("You" to sent)
                        val reply = onCommand(sent)
                        messages.add("Jarvis" to reply)
                        onSpeak(reply)
                        input = ""
                    }
                }, contentPadding = PaddingValues(14.dp)) { Text("SEND") }
            }
            Spacer(Modifier.height(8.dp))
            Text("Voice activation runs only while the app is visible. Android may use its configured speech-recognition provider.", color = Color(0xFF7D91A8), fontSize = 10.sp)
        }
    }
}
