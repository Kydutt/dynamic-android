package com.islandstudio.android.ui.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandstudio.android.core.CoreEngineBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class PomodoroState(
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val modeLabel: String = "Fokus",
)

object PomodoroStateHolder {
    private val _state = MutableStateFlow(PomodoroState())
    val state: StateFlow<PomodoroState> = _state.asStateFlow()

    fun selectPreset(minutes: Int, label: String) {
        val sec = minutes * 60
        _state.value = PomodoroState(sec, sec, false, label)
    }

    fun toggleRunning() {
        val cur = _state.value
        if (cur.remainingSeconds <= 0) {
            _state.value = cur.copy(remainingSeconds = cur.totalSeconds, isRunning = true)
        } else {
            _state.value = cur.copy(isRunning = !cur.isRunning)
        }
    }

    fun reset() {
        val cur = _state.value
        _state.value = cur.copy(remainingSeconds = cur.totalSeconds, isRunning = false)
    }

    fun tick() {
        val cur = _state.value
        if (!cur.isRunning) return
        if (cur.remainingSeconds > 1) {
            _state.value = cur.copy(remainingSeconds = cur.remainingSeconds - 1)
        } else {
            _state.value = cur.copy(remainingSeconds = 0, isRunning = false)
        }
    }

    fun format(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return "%02d:%02d".format(m, s)
    }
}

@Composable
fun PomodoroTickerEffect() {
    val state by PomodoroStateHolder.state.collectAsState()
    LaunchedEffect(state.isRunning) {
        while (state.isRunning) {
            delay(1000L)
            PomodoroStateHolder.tick()
        }
    }
}

@Composable
fun MiniAppSubHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
        ) {
            Icon(Icons.Rounded.ArrowBack, "Kembali", tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PomodoroTimerView(onBack: () -> Unit) {
    val state by PomodoroStateHolder.state.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        MiniAppSubHeader("Pomodoro Focus", onBack)

        // Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(25 to "Fokus", 5 to "Istirahat", 15 to "Panjang").forEach { (mins, label) ->
                val selected = state.modeLabel == label
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color(0xFFEF4444).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                        .border(
                            1.dp,
                            if (selected) Color(0xFFEF4444).copy(alpha = 0.6f) else Color.Transparent,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { PomodoroStateHolder.selectPreset(mins, label) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$label ${mins}m",
                        color = if (selected) Color(0xFFFCA5A5) else Color(0xFFA1A1AA),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Big Countdown
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = PomodoroStateHolder.format(state.remainingSeconds),
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Text(
                text = if (state.isRunning) "Sedang berjalan • Tampil di Notch" else "Siap dimulai",
                color = if (state.isRunning) Color(0xFFFCA5A5) else Color(0xFF71717A),
                fontSize = 11.sp,
            )
        }

        // Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { PomodoroStateHolder.reset() },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f)),
            ) {
                Icon(Icons.Rounded.Refresh, "Reset", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.size(16.dp))
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(if (state.isRunning) Color(0xFFEF4444) else Color.White)
                    .clickable { PomodoroStateHolder.toggleRunning() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Start/Pause",
                    tint = if (state.isRunning) Color.White else Color.Black,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
fun QuickCalculatorView(onBack: () -> Unit) {
    var display by remember { mutableStateOf("0") }
    var firstOperand by remember { mutableStateOf<Double?>(null) }
    var operator by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }

    fun formatNum(v: Double): String {
        return if (v % 1.0 == 0.0 && v in -1e12..1e12) v.toLong().toString()
        else "%.6f".format(v).trimEnd('0').trimEnd('.')
    }

    fun onKey(key: String) {
        when (key) {
            "AC" -> {
                display = "0"
                firstOperand = null
                operator = null
                resetNext = false
            }
            "±" -> {
                val n = display.toDoubleOrNull() ?: return
                display = formatNum(-n)
            }
            "%" -> {
                val n = display.toDoubleOrNull() ?: return
                display = formatNum(n / 100.0)
            }
            "÷", "×", "−", "+" -> {
                firstOperand = display.toDoubleOrNull()
                operator = key
                resetNext = true
            }
            "=" -> {
                val a = firstOperand ?: return
                val b = display.toDoubleOrNull() ?: return
                val res = when (operator) {
                    "+" -> a + b
                    "−" -> a - b
                    "×" -> a * b
                    "÷" -> if (b != 0.0) a / b else Double.NaN
                    else -> b
                }
                display = if (res.isNaN()) "Error" else formatNum(res)
                firstOperand = null
                operator = null
                resetNext = true
            }
            "." -> {
                if (resetNext) {
                    display = "0."
                    resetNext = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            else -> {
                display = if (display == "0" || display == "Error" || resetNext) {
                    resetNext = false
                    key
                } else if (display.length < 12) {
                    display + key
                } else {
                    display
                }
            }
        }
    }

    val rows = listOf(
        listOf("AC", "±", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "="),
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiniAppSubHeader("Calculator", onBack)
        }

        Text(
            text = display,
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Light,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.forEach { key ->
                        val isOp = key in listOf("÷", "×", "−", "+", "=")
                        val isTop = key in listOf("AC", "±", "%")
                        val bg = when {
                            isOp -> Color(0xFFF59E0B)
                            isTop -> Color(0xFF3F3F46)
                            else -> Color(0xFF27272A)
                        }
                        Box(
                            modifier = Modifier
                                .weight(if (key == "0") 2f else 1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable { onKey(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = key,
                                color = if (isOp) Color.Black else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LanSyncNotesView(
    coreBridge: CoreEngineBridge,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pcIp by remember { mutableStateOf("192.168.1.10") }
    var status by remember { mutableStateOf("Siap sinkronisasi Notes Windows ↔ Android") }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        MiniAppSubHeader("LAN Sync Notes", onBack)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("IP Lokal PC Windows (Port 29741)", color = Color(0xFFA1A1AA), fontSize = 11.sp)
            BasicTextField(
                value = pcIp,
                onValueChange = { pcIp = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Color(0xFF10B981)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF10B981))
                        .clickable(enabled = !busy) {
                            busy = true
                            status = "Menghubungi http://$pcIp:29741/sync/notes ..."
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val conn = (URL("http://$pcIp:29741/sync/notes").openConnection() as HttpURLConnection).apply {
                                            requestMethod = "GET"
                                            connectTimeout = 3500
                                            readTimeout = 3500
                                        }
                                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                                        conn.disconnect()
                                        val merged = coreBridge.importSyncJson(body)
                                        "Berhasil sinkronisasi $merged catatan dari PC!"
                                    }.getOrElse { "Gagal terhubung ke PC (${it.message ?: "timeout"})" }
                                }
                                status = res
                                busy = false
                            }
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Sync, null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        Text("Sync LAN", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            val json = coreBridge.exportSyncJson()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("IslandNotesJSON", json))
                            status = "JSON Notes disalin ke Clipboard (${json.length} karakter)"
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("Salin JSON", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val pasted = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (pasted.isBlank()) {
                            status = "Clipboard kosong"
                        } else {
                            val merged = coreBridge.importSyncJson(pasted)
                            status = "Impor Clipboard selesai ($merged catatan digabung via Rust)"
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Download, null, tint = Color(0xFF34D399), modifier = Modifier.size(15.dp))
                    Text("Impor JSON dari Clipboard", color = Color(0xFF34D399), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(8.dp),
        ) {
            Text(status, color = Color(0xFFD4D4D8), fontSize = 10.5.sp, maxLines = 2)
        }
    }
}
