package com.islandstudio.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.islandstudio.android.MainActivity
import com.islandstudio.android.core.CoreEngineBridge
import com.islandstudio.android.ui.overlay.DynamicIslandOverlay

class IslandOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        private const val CHANNEL_ID = "island_overlay_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_TOGGLE_HIDE = "com.islandstudio.android.ACTION_TOGGLE_HIDE"
        const val PREFS_NAME = "island_prefs"
        const val KEY_Y_OFFSET_DP = "y_offset_dp"
        const val KEY_SERVICE_RUNNING = "service_running"
        const val KEY_AUTO_HIDE_GAME = "auto_hide_game_landscape"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, IslandOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var coreBridge: CoreEngineBridge
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val isExpandedState = mutableStateOf(false)
    private var manuallyHidden = false

    override fun onCreate() {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        super.onCreate()

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        coreBridge = CoreEngineBridge(applicationContext)

        startForeground(NOTIFICATION_ID, createForegroundNotification())
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SERVICE_RUNNING, true)
            .apply()

        attachOverlay()
        applyVisibilityForOrientation(resources.configuration.orientation)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_TOGGLE_HIDE) {
            manuallyHidden = !manuallyHidden
            if (manuallyHidden) {
                isExpandedState.value = false
                updateWindowFocusable(false)
            }
            applyVisibilityForOrientation(resources.configuration.orientation)
            updateNotification()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyVisibilityForOrientation(newConfig.orientation)
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SERVICE_RUNNING, false)
            .apply()
    }

    private fun isAutoHideLandscapeEnabled(): Boolean {
        return getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_HIDE_GAME, true)
    }

    private fun applyVisibilityForOrientation(orientation: Int) {
        val view = overlayView ?: return
        val inLandscapeGame = orientation == Configuration.ORIENTATION_LANDSCAPE && isAutoHideLandscapeEnabled()
        val shouldHide = manuallyHidden || inLandscapeGame
        if (shouldHide && isExpandedState.value) {
            isExpandedState.value = false
            updateWindowFocusable(false)
        }
        view.visibility = if (shouldHide) View.GONE else View.VISIBLE
    }

    private fun attachOverlay() {
        if (!Settings.canDrawOverlays(this) || overlayView != null) return

        val yOffsetDp = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_Y_OFFSET_DP, 8)
        val density = resources.displayMetrics.density
        val yOffsetPx = (yOffsetDp * density).toInt()

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = yOffsetPx
        }
        layoutParams = params

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@IslandOverlayService)
            setContent {
                DynamicIslandOverlay(
                    coreBridge = coreBridge,
                    isExpanded = isExpandedState.value,
                    onExpandedChange = { expanded ->
                        isExpandedState.value = expanded
                        updateWindowFocusable(focusable = expanded)
                    },
                    onManualHide = {
                        manuallyHidden = true
                        isExpandedState.value = false
                        updateWindowFocusable(false)
                        applyVisibilityForOrientation(resources.configuration.orientation)
                        updateNotification()
                    },
                )
            }
        }

        overlayView = composeView
        windowManager.addView(composeView, params)
    }

    private fun updateWindowFocusable(focusable: Boolean) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        params.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, createForegroundNotification())
    }

    private fun createForegroundNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Island Studio Dynamic Island",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Menjaga Dynamic Island tetap aktif di atas aplikasi lain"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, IslandOverlayService::class.java).apply { action = ACTION_TOGGLE_HIDE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val actionLabel = if (manuallyHidden) "Tampilkan Dynamic Island" else "Sembunyikan (Mode Game)"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(if (manuallyHidden) "Dynamic Island Disembunyikan" else "Island Studio Aktif")
            .setContentText(
                if (manuallyHidden) "Ketuk tombol di bawah untuk memunculkan lagi"
                else "Auto-hide otomatis saat main game (Landscape)"
            )
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, actionLabel, toggleIntent)
            .build()
    }
}
