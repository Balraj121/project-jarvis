package com.balraj.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("jarvis", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JarvisScreen(
                initiallyEnabled = prefs.getBoolean("wake_enabled", false),
                onVoiceToggle = { enabled ->
                    prefs.edit().putBoolean("wake_enabled", enabled).apply()
                    val serviceIntent = Intent(this, JarvisWakeService::class.java).apply {
                        action = if (enabled) JarvisWakeService.ACTION_START else JarvisWakeService.ACTION_STOP
                    }
                    if (enabled) ContextCompat.startForegroundService(this, serviceIntent) else startService(serviceIntent)
                },
                onCommand = { command -> handleCommand(command) }
            )
        }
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
            command.contains("time") -> "The time is " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            command.contains("date") -> "Today is " + SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
            command.contains("who are you") -> "I am Jarvis, your Android assistant."
            else -> "I heard: $raw. More assistant skills can be added."
        }
    }
}

@Composable
private fun JarvisScreen(
    initiallyEnabled: Boolean,
    onVoiceToggle: (Boolean) -> Unit,
    onCommand: (String) -> String
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var input by remember { mutableStateOf("") }
    var wakeEnabled by remember { mutableStateOf(initiallyEnabled) }
    val messages = remember { mutableStateListOf("Jarvis" to "Systems online. Enable voice activation and say “Hey Jarvis”.") }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            wakeEnabled = true
            onVoiceToggle(true)
        } else {
            wakeEnabled = false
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
                Text("● READY", color = Color(0xFF5CFFB0), fontSize = 11.sp)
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
            Text(if (wakeEnabled) "BACKGROUND VOICE ACTIVATION ON" else "VOICE ACTIVATION OFF",
                color = if (wakeEnabled) Color(0xFF5CFFB0) else Color(0xFF8DA9C4), fontSize = 11.sp, letterSpacing = 1.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Listen for Hey Jarvis", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = wakeEnabled, onCheckedChange = { enabled ->
                    if (enabled) {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED) {
                            wakeEnabled = true
                            onVoiceToggle(true)
                        } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        wakeEnabled = false
                        onVoiceToggle(false)
                    }
                })
            }
            Text("Runs as a visible Android microphone service with a permanent notification. It can continue when the screen is locked or this app is swiped away. Android may stop it after force-stop, reboot, or battery restrictions.", color = Color(0xFF7D91A8), fontSize = 10.sp)
            Spacer(Modifier.height(14.dp))
            Text("CONVERSATION", color = Color(0xFF8DA9C4), fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), reverseLayout = true, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(messages.reversed()) { item ->
                    val isJarvis = item.first == "Jarvis"
                    Column(Modifier.fillMaxWidth().background(
                        if (isJarvis) Color(0xFF10263A) else Color(0xFF18202D),
                        RoundedCornerShape(14.dp)
                    ).padding(13.dp)) {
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
                        messages.add("Jarvis" to onCommand(sent))
                        input = ""
                    }
                }, contentPadding = PaddingValues(14.dp)) { Text("SEND") }
            }
            Spacer(Modifier.height(8.dp))
            Text("Turn voice activation off from this switch or the Android app settings.", color = Color(0xFF7D91A8), fontSize = 10.sp)
        }
    }
}
