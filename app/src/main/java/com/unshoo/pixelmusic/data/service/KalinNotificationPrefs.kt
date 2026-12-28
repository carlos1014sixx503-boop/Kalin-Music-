package com.unshoo.pixelmusic.data.service

import android.content.Context

/**
 * Persists user choice between standard MediaStyle notification (maximum OS/lock-screen
 * compatibility with crisp single-stroke Kalin icons) and custom Liquid Glass RemoteViews
 * notification (full neon icons, vortex Play/Pause orb, holographic backdrop, and waveform).
 */
object KalinNotificationPrefs {
    private const val PREFS_NAME = "kalin_notification_prefs"
    private const val KEY_LIQUID_GLASS_ENABLED = "liquid_glass_notification_enabled"

    fun isLiquidGlassEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIQUID_GLASS_ENABLED, false)
    }

    fun setLiquidGlassEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIQUID_GLASS_ENABLED, enabled)
            .apply()
    }
}
