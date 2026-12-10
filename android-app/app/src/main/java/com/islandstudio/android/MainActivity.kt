package com.islandstudio.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandstudio.android.core.CoreEngineBridge
import com.islandstudio.android.service.IslandOverlayService
import com.islandstudio.android.service.MediaBridgeListenerService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val coreBridge = CoreEngineBridge(applicationContext)
        setContent {
            IslandSetupScreen(isRustActive = coreBridge.isRustActive)
        }
    }
}

@Composable
private fun IslandSetupScreen(isRustActive: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(IslandOverlayService.PREFS_NAME, Context.MODE_PRIVATE) }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasNotificationAccess by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var isRunning by remember { mutableStateOf(prefs.getBoolean(IslandOverlayService.KEY_SERVICE_RUNNING, false)) }
    var autoHideGame by remember { mutableStateOf(prefs.getBoolean(IslandOverlayService.KEY_AUTO_HIDE_GAME, true)) }
    var yOffsetDp by remember { mutableFloatStateOf(prefs.getInt(IslandOverlayService.KEY_Y_OFFSET_DP, 8).toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text("Island Studio", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            text = "Dynamic Island Android • Kotlin Compose + Rust Core",
            color = Color(0xFFA1A1AA),
            fontSize = 13.sp,
        )

        // Rust Core Status Card
        StatusCard(
            title = if (isRustActive) "Rust Core Engine Aktif" else "Rust Core (Fallback Mode)",
            subtitle = if (isRustActive) {
                "libisland_core.so terhubung (SQLite Notes + Color Extractor)"
            } else {
                "Jalankan scripts/build-rust.ps1 agar .so Rust aktif penuh"
            },
            ok = isRustActive,
        )

        // Permission 1: Overlay
        PermissionCard(
            title = "1. Izin Floating Overlay",
            subtitle = "Wajib agar Dynamic Island melayang di atas aplikasi lain",
            granted = hasOverlay,
            buttonLabel = if (hasOverlay) "Sudah Aktif" else "Buka Pengaturan",
            onClick = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                )
                context.startActivity(intent)
                hasOverlay = Settings.canDrawOverlays(context)
            },
        )

        // Permission 2: Notification Listener (Free Spotify Control)
        PermissionCard(
            title = "2. Akses Media (Spotify Gratis)",
            subtitle = "Membaca & mengontrol Spotify tanpa API Key dan tanpa Premium",
            granted = hasNotificationAccess,
            buttonLabel = if (hasNotificationAccess) "Sudah Aktif" else "Aktifkan",
            onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                hasNotificationAccess = isNotificationListenerEnabled(context)
            },
        )

        // Auto-Hide in Landscape / Gaming Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF141418))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text("Mode Game (Auto-Hide Landscape)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Otomatis sembunyi saat HP miring/main game. Bisa juga geser atas di pill atau dari notifikasi.", color = Color(0xFFA1A1AA), fontSize = 11.sp)
            }
            Switch(
                checked = autoHideGame,
                onCheckedChange = {
                    autoHideGame = it
                    prefs.edit().putBoolean(IslandOverlayService.KEY_AUTO_HIDE_GAME, it).apply()
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = Color(0xFF10B981),
                ),
            )
        }

        // Notch Y-Offset calibration slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF141418))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) {
            Text(
                text = "Posisi Vertikal Notch: ${yOffsetDp.toInt()} dp",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Slider(
                value = yOffsetDp,
                onValueChange = {
                    yOffsetDp = it
                    prefs.edit().putInt(IslandOverlayService.KEY_Y_OFFSET_DP, it.toInt()).apply()
                },
                valueRange = 0f..48f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF10B981),
                ),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                hasOverlay = Settings.canDrawOverlays(context)
                hasNotificationAccess = isNotificationListenerEnabled(context)
                if (isRunning) {
                    IslandOverlayService.stop(context)
                    isRunning = false
                } else if (hasOverlay) {
                    IslandOverlayService.start(context)
                    isRunning = true
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) Color(0xFFEF4444) else Color(0xFF10B981),
                contentColor = Color.Black,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(
                text = if (isRunning) "Matikan Dynamic Island" else "Aktifkan Dynamic Island",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun StatusCard(title: String, subtitle: String, ok: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (ok) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFF451A03).copy(alpha = 0.45f))
            .border(1.dp, (if (ok) Color(0xFF10B981) else Color(0xFFF59E0B)).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Text(title, color = if (ok) Color(0xFF34D399) else Color(0xFFFBBF24), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(subtitle, color = Color(0xFFD4D4D8), fontSize = 11.5.sp)
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141418))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color(0xFFA1A1AA), fontSize = 11.5.sp)
        }
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) Color(0xFF27272A) else Color.White,
                contentColor = if (granted) Color(0xFF34D399) else Color.Black,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(buttonLabel, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    val expected = ComponentName(context, MediaBridgeListenerService::class.java).flattenToString()
    return flat.contains(expected)
}
