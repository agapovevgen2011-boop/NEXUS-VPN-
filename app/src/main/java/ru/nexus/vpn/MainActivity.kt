package ru.nexus.vpn

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

class MainActivity : ComponentActivity() {
    private lateinit var backend: GoBackend
    private var profileText by mutableStateOf<String?>(null)
    private var profileName by mutableStateOf("Сервер не добавлен")
    private var connectionState by mutableStateOf(Tunnel.State.DOWN)
    private var statusText by mutableStateOf("Импортируй конфигурацию WireGuard")
    private var pendingConnect = false

    private val tunnel = object : Tunnel {
        override fun getName(): String = "NEXUS"
        override fun onStateChange(newState: Tunnel.State) {
            runOnUiThread {
                connectionState = newState
                statusText = when (newState) {
                    Tunnel.State.UP -> "Защищённое соединение активно"
                    Tunnel.State.DOWN -> "Отключено"
                    else -> "Подключение…"
                }
            }
        }
    }

    private val pickConfig = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importConfig(uri)
    }

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (pendingConnect) {
            pendingConnect = false
            if (result.resultCode == RESULT_OK) connectNow()
            else statusText = "Разрешение VPN не выдано"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(this)
        setContent {
            NexusScreen(
                profileName = profileName,
                statusText = statusText,
                connected = connectionState == Tunnel.State.UP,
                hasProfile = profileText != null,
                onImport = { pickConfig.launch(arrayOf("text/*", "application/octet-stream")) },
                onToggle = { toggleConnection() }
            )
        }
    }

    private fun importConfig(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalArgumentException("Не удалось прочитать файл")
            Config.parse(ByteArrayInputStream(text.toByteArray()))
            profileText = text
            profileName = uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".conf") ?: "WireGuard"
            statusText = "Конфигурация загружена"
        } catch (e: Exception) {
            statusText = "Ошибка конфигурации: ${e.message ?: "проверь файл"}"
        }
    }

    private fun toggleConnection() {
        if (connectionState == Tunnel.State.UP) {
            runBackend(Tunnel.State.DOWN)
            return
        }
        if (profileText == null) {
            statusText = "Сначала импортируй файл .conf"
            return
        }
        val intent = GoBackend.VpnService.prepare(this)
        if (intent != null) {
            pendingConnect = true
            vpnPermission.launch(intent)
        } else {
            connectNow()
        }
    }

    private fun connectNow() {
        val text = profileText ?: return
        runBackend(Tunnel.State.UP, text)
    }

    private fun runBackend(state: Tunnel.State, text: String? = profileText) {
        val source = text ?: return
        statusText = if (state == Tunnel.State.UP) "Подключение…" else "Отключение…"
        Thread {
            try {
                val config = Config.parse(ByteArrayInputStream(source.toByteArray()))
                backend.setState(tunnel, state, config)
            } catch (e: Exception) {
                runOnUiThread {
                    connectionState = Tunnel.State.DOWN
                    statusText = "Не удалось ${if (state == Tunnel.State.UP) "подключиться" else "отключиться"}: ${e.message ?: "ошибка"}"
                }
            }
        }.start()
    }
}

@Composable
private fun NexusScreen(
    profileName: String,
    statusText: String,
    connected: Boolean,
    hasProfile: Boolean,
    onImport: () -> Unit,
    onToggle: () -> Unit
) {
    val bg = Color(0xFF090D14)
    val panel = Color(0xFF151D29)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB7D7FF),
            secondary = Color(0xFF8DAFD4),
            background = bg,
            surface = panel
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF17283A), bg, Color(0xFF070A10)))
            ).padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(34.dp))
                Text("NEXUS", fontSize = 31.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 5.sp)
                Text("PRIVATE NETWORK", fontSize = 10.sp, color = Color(0xFF91A8C2), letterSpacing = 3.sp)
                Spacer(Modifier.height(70.dp))
                Box(
                    modifier = Modifier.size(208.dp).background(
                        Brush.radialGradient(
                            if (connected) listOf(Color(0xFF2D806F), Color(0xFF183B3B), Color.Transparent)
                            else listOf(Color(0xFF294766), Color(0xFF172A40), Color.Transparent)
                        ), CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = onToggle,
                        enabled = hasProfile || connected,
                        modifier = Modifier.size(142.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (connected) Color(0xFF245D55) else Color(0xFF263D58),
                            disabledContainerColor = Color(0xFF26313F)
                        )
                    ) {
                        Text(if (connected) "ВЫКЛ" else "ВКЛ", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(26.dp))
                Text(if (connected) "ПОДКЛЮЧЕНО" else "НЕ ПОДКЛЮЧЕНО", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Text(statusText, color = Color(0xFF9BAFC5), fontSize = 13.sp)
                Spacer(Modifier.height(42.dp))
                Surface(color = panel.copy(alpha = 0.94f), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("ТЕКУЩИЙ ПРОФИЛЬ", color = Color(0xFF829AB4), fontSize = 10.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.height(7.dp))
                        Text(profileName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                            Text(if (hasProfile) "ЗАМЕНИТЬ КОНФИГУРАЦИЮ" else "ИМПОРТИРОВАТЬ .CONF")
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("WIREGUARD CORE  •  NEXUS CLIENT 0.1", color = Color(0xFF64788E), fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
    }
}
