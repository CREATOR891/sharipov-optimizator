package com.sharipov.fpsbooster

import android.content.Context

object Prefs {
    private const val NAME = "nova_fps_prefs"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun saveOverlayPos(ctx: Context, x: Int, y: Int) {
        sp(ctx).edit().putInt("ox", x).putInt("oy", y).apply()
    }

    fun getOverlayX(ctx: Context): Int = sp(ctx).getInt("ox", 24)
    fun getOverlayY(ctx: Context): Int = sp(ctx).getInt("oy", 24)

    fun setBool(ctx: Context, key: String, value: Boolean) {
        sp(ctx).edit().putBoolean(key, value).apply()
    }

    fun getBool(ctx: Context, key: String, def: Boolean): Boolean = sp(ctx).getBoolean(key, def)
}
