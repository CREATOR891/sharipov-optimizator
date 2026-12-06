package com.sharipov.fpsbooster

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.util.Locale
import java.util.concurrent.Executors

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var lp: WindowManager.LayoutParams
    private lateinit var fpsSlot: LinearLayout
    private lateinit var fpsNum: TextView
    private lateinit var extraText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var reader: FpsReader? = null
    @Volatile private var running = false

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        startForegroundNotif()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val bg = GradientDrawable().apply {
            setColor(Color.argb(228, 0, 0, 0))
            cornerRadius = dp(6).toFloat()
            setStroke(dp(1), Color.argb(40, 255, 255, 255))
        }

        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }

        // Фиксированная ячейка под FPS — цифра не прыгает
        fpsSlot = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(68), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        fpsNum = TextView(this).apply {
            text = "--"
            setTextColor(Color.parseColor("#4ADE80"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(dp(34), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val fpsLabel = TextView(this).apply {
            text = "FPS"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(Typeface.DEFAULT_BOLD)
        }

        fpsSlot.addView(fpsNum)
        fpsSlot.addView(fpsLabel)

        extraText = TextView(this).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(6), 0, 0, 0)
        }

        root.addView(fpsSlot)
        root.addView(extraText)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = Prefs.getOverlayX(this@OverlayService)
            y = Prefs.getOverlayY(this@OverlayService)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0

        root.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (startX + (ev.rawX - downX).toInt()).coerceAtLeast(0)
                    lp.y = (startY - (ev.rawY - downY).toInt()).coerceAtLeast(0)
                    wm.updateViewLayout(root, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    Prefs.saveOverlayPos(this@OverlayService, lp.x, lp.y)
                    true
                }
                else -> false
            }
        }

        wm.addView(root, lp)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pkg = intent?.getStringExtra("pkg").orEmpty()
        reader = FpsReader(pkg)
        running = true
        scheduleTick()
        return START_STICKY
    }

    private fun scheduleTick() {
        if (!running) return
        worker.execute {
            val r = reader ?: return@execute
            val showFps = Prefs.getBool(this, "m_fps", true)
            val showTemp = Prefs.getBool(this, "m_temp", false)
            val showCpu = Prefs.getBool(this, "m_cpu", false)
            val showRam = Prefs.getBool(this, "m_ram", false)
            val showBat = Prefs.getBool(this, "m_bat", false)

            val fps = if (showFps) r.readFps() else null
            val (temp, bat) = if (showTemp || showBat) r.readBatteryInfo(this) else 0f to 0
            val cpu = if (showCpu) r.readCpuPercent() else null
            val ram = if (showRam) r.readUsedRamGb(this) else 0f

            val extras = ArrayList<String>(4)
            if (showTemp) extras.add(String.format(Locale.US, "%.1f°C", temp))
            if (showCpu && cpu != null) extras.add("CPU $cpu%")
            if (showRam) extras.add(String.format(Locale.US, "RAM %.1fG", ram))
            if (showBat) extras.add("$bat%")

            handler.post {
                if (!running) return@post
                fpsSlot.visibility = if (showFps) View.VISIBLE else View.GONE
                fpsNum.text = fps?.toString() ?: "--"
                val joined = extras.joinToString(" · ")
                extraText.text = joined
                extraText.visibility = if (joined.isEmpty()) View.GONE else View.VISIBLE
            }
        }
        handler.postDelayed({ scheduleTick() }, 1000L)
    }

    private fun startForegroundNotif() {
        val chId = "nova_fps_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(chId, "NOVA FPS Overlay", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif = NotificationCompat.Builder(this, chId)
            .setContentTitle("NOVA FPS")
            .setContentText("CREATED BY SHARIPOV ISO")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        startForeground(101, notif)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        try {
            wm.removeView(root)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }
}
