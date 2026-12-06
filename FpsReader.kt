package com.sharipov.fpsbooster

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.io.File
import kotlin.math.roundToInt

class FpsReader(private val targetPkg: String) {
    private var prevFrames: Long = -1L
    private var prevTimeNs: Long = -1L
    private var prevCpuTotal: Long = -1L
    private var prevCpuIdle: Long = -1L

    fun readFps(): Int? {
        val raw = Sh.exec("dumpsys gfxinfo $targetPkg framestats")
        if (raw.isNotBlank()) {
            val timestamps = ArrayList<Long>(128)
            var inData = false
            for (line in raw.lineSequence()) {
                val s = line.trim()
                if (s == "---PROFILEDATA---") {
                    inData = !inData
                    continue
                }
                if (!inData || s.startsWith("Flags")) continue
                val cols = s.split(',')
                if (cols.size > 2 && cols[0] == "0") {
                    val vsync = cols[2].toLongOrNull() ?: continue
                    if (vsync > 0L) timestamps.add(vsync)
                }
            }
            if (timestamps.size >= 2) {
                val latest = timestamps.last()
                val windowStart = latest - 1_000_000_000L
                val count = timestamps.count { it in windowStart..latest }
                if (count in 1..240) return count
            }
        }

        val flips = Sh.exec("service call SurfaceFlinger 1013")
        val match = Regex("""Parcel\(([0-9a-fA-F ]+)""").find(flips)
        val hex = match?.groupValues?.get(1)?.trim()?.split(Regex("""\s+"""))?.firstOrNull()
        val countNow = hex?.toLongOrNull(16) ?: return null
        val nowNs = System.nanoTime()

        val result = if (prevFrames >= 0L && prevTimeNs > 0L && countNow >= prevFrames) {
            val dtSec = (nowNs - prevTimeNs) / 1_000_000_000.0
            if (dtSec > 0.2) ((countNow - prevFrames) / dtSec).roundToInt().coerceIn(0, 240) else null
        } else {
            null
        }
        prevFrames = countNow
        prevTimeNs = nowNs
        return result
    }

    fun readBatteryInfo(ctx: Context): Pair<Float, Int> {
        val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        return temp to pct
    }

    fun readCpuPercent(): Int? {
        return try {
            val line = File("/proc/stat").useLines { it.firstOrNull() } ?: return null
            val parts = line.trim().split(Regex("""\s+""")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return null
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val pct = if (prevCpuTotal > 0L && total > prevCpuTotal) {
                val dtTotal = total - prevCpuTotal
                val dtIdle = idle - prevCpuIdle
                (((dtTotal - dtIdle).toDouble() / dtTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                null
            }
            prevCpuTotal = total
            prevCpuIdle = idle
            pct
        } catch (_: Throwable) {
            null
        }
    }

    fun readUsedRamGb(ctx: Context): Float {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return (mi.totalMem - mi.availMem) / (1024f * 1024f * 1024f)
    }
}
