package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.UltraBoosterApp
import com.example.data.CrosshairConfig
import com.example.core.SystemHelpers
import com.example.shizuku.ShizukuManager
import com.example.shizuku.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CrosshairOverlayService : Service() {
    private var wm: WindowManager? = null
    private var overlayView: CrosshairDrawView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var filterJob: Job? = null
    @Volatile private var currentConfig: CrosshairConfig = CrosshairConfig()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundNotif()
        if (overlayView == null) {
            wm = getSystemService(WindowManager::class.java)
            val view = CrosshairDrawView(this)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            try {
                wm?.addView(view, params)
                overlayView = view
            } catch (_: Throwable) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        val app = applicationContext as? UltraBoosterApp
        if (app != null && job == null) {
            job = serviceScope.launch {
                app.repository.prefs.collectLatest { prefs ->
                    currentConfig = prefs.crosshair
                    overlayView?.updateConfig(prefs.crosshair)
                    if (!prefs.crosshair.onlyChosenGames) {
                        overlayView?.visibility = View.VISIBLE
                    }
                }
            }
        }
        if (app != null && filterJob == null) {
            filterJob = serviceScope.launch(Dispatchers.IO) {
                while (isActive) {
                    val cfg = currentConfig
                    if (cfg.onlyChosenGames) {
                        val games = app.repository.games.first()
                        val chosenPkgs = games
                            .filter { it.crosshairEnabled }
                            .map { it.packageName }
                            .toSet()
                            .ifEmpty { games.map { it.packageName }.toSet() }
                        val fgPkg = if (ShizukuManager.status.value == ShizukuStatus.READY) {
                            ShizukuManager.getForegroundPackage()
                        } else {
                            SystemHelpers.getForegroundPackageFromUsageStats(this@CrosshairOverlayService, 15_000L)
                        }
                        val show = fgPkg.isNotBlank() && fgPkg in chosenPkgs
                        withContext(Dispatchers.Main) {
                            overlayView?.visibility = if (show) View.VISIBLE else View.GONE
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            overlayView?.visibility = View.VISIBLE
                        }
                    }
                    delay(1200L)
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundNotif() {
        val openPi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 1,
            Intent(this, CrosshairOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, UltraBoosterApp.CHANNEL_CROSSHAIR)
            .setSmallIcon(R.drawable.ic_tile_resolution)
            .setColor(0xFFA3243B.toInt())
            .setContentTitle("Crosshair overlay active")
            .setContentText("Tap Stop to hide overlay.")
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(0, getString(R.string.action_stop), stopPi)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIF_ID,
                notif,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun removeOverlay() {
        job?.cancel()
        job = null
        filterJob?.cancel()
        filterJob = null
        overlayView?.let {
            try {
                wm?.removeView(it)
            } catch (_: Throwable) {}
        }
        overlayView = null
    }

    override fun onDestroy() {
        removeOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_CROSSHAIR"
        const val NOTIF_ID = 2020
    }
}

private class CrosshairDrawView(context: Context) : View(context) {
    private var cfg = CrosshairConfig()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun updateConfig(config: CrosshairConfig) {
        cfg = config
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val cx = width / 2f + cfg.offsetX * d
        val cy = height / 2f + cfg.offsetY * d
        val half = cfg.sizeDp * d / 2f
        val stroke = (cfg.thicknessDp * d).coerceAtLeast(1f)
        val alphaInt = (cfg.opacity.coerceIn(0.1f, 1f) * 255).toInt()
        val mainColor = (cfg.colorHex and 0x00FFFFFFL).toInt() or (alphaInt shl 24)

        paint.color = mainColor
        paint.strokeWidth = stroke
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.clearShadowLayer()

        outlinePaint.color = Color.argb((alphaInt * 0.75f).toInt(), 0, 0, 0)
        outlinePaint.strokeWidth = stroke + 2.5f * d
        outlinePaint.style = Paint.Style.STROKE
        outlinePaint.strokeCap = Paint.Cap.ROUND

        fun drawLinePair(x1: Float, y1: Float, x2: Float, y2: Float) {
            if (cfg.outline) canvas.drawLine(x1, y1, x2, y2, outlinePaint)
            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        when (cfg.style) {
            "Dot" -> {
                if (cfg.outline) {
                    outlinePaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, stroke * 1.4f + 1.5f * d, outlinePaint)
                    outlinePaint.style = Paint.Style.STROKE
                }
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, stroke * 1.4f, paint)
            }
            "Circle" -> {
                if (cfg.outline) canvas.drawCircle(cx, cy, half * 0.7f, outlinePaint)
                canvas.drawCircle(cx, cy, half * 0.7f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, stroke * 0.8f, paint)
            }
            "T-Shape" -> {
                val gap = half * 0.25f
                drawLinePair(cx - half, cy, cx - gap, cy)
                drawLinePair(cx + gap, cy, cx + half, cy)
                drawLinePair(cx, cy + gap, cx, cy + half)
            }
            "Diamond" -> {
                val r = half * 0.75f
                drawLinePair(cx, cy - r, cx + r, cy)
                drawLinePair(cx + r, cy, cx, cy + r)
                drawLinePair(cx, cy + r, cx - r, cy)
                drawLinePair(cx - r, cy, cx, cy - r)
            }
            else -> { // Cross
                val gap = half * 0.22f
                drawLinePair(cx - half, cy, cx - gap, cy)
                drawLinePair(cx + gap, cy, cx + half, cy)
                drawLinePair(cx, cy - half, cx, cy - gap)
                drawLinePair(cx, cy + gap, cx, cy + half)
            }
        }
    }
}
