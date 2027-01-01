package com.pulse.locator

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE)

    var isSetupDone: Boolean
        get() = prefs.getBoolean("setup_done", false)
        set(value) = prefs.edit().putBoolean("setup_done", value).apply()

    var userId: String
        get() = prefs.getString("user_id", "") ?: ""
        set(value) = prefs.edit().putString("user_id", value).apply()

    var displayName: String
        get() = prefs.getString("display_name", "You") ?: "You"
        set(value) = prefs.edit().putString("display_name", value).apply()

    var username: String
        get() = prefs.getString("username", "you") ?: "you"
        set(value) = prefs.edit().putString("username", value).apply()

    var status: String
        get() = prefs.getString("status", "online") ?: "online"
        set(value) = prefs.edit().putString("status", value).apply()

    var themePalette: String
        get() = prefs.getString("theme_palette", "lavender") ?: "lavender"
        set(value) = prefs.edit().putString("theme_palette", value).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", false)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var language: String
        get() = prefs.getString("language", "en") ?: "en"
        set(value) = prefs.edit().putString("language", value).apply()

    var lastLat: Double
        get() = prefs.getString("last_lat", "0.0")?.toDoubleOrNull() ?: 0.0
        set(value) = prefs.edit().putString("last_lat", value.toString()).apply()

    var lastLng: Double
        get() = prefs.getString("last_lng", "0.0")?.toDoubleOrNull() ?: 0.0
        set(value) = prefs.edit().putString("last_lng", value.toString()).apply()

    var hasLocation: Boolean
        get() = prefs.getBoolean("has_location", false)
        set(value) = prefs.edit().putBoolean("has_location", value).apply()

    var lastSeenMsgId: String
        get() = prefs.getString("last_seen_msg_id", "") ?: ""
        set(value) = prefs.edit().putString("last_seen_msg_id", value).apply()

    var lastPlayedWalkieId: String
        get() = prefs.getString("last_played_walkie_id", "") ?: ""
        set(value) = prefs.edit().putString("last_played_walkie_id", value).apply()

    var supabaseUrl: String
        get() = prefs.getString("supabase_url", BuildConfig.SUPABASE_URL) ?: BuildConfig.SUPABASE_URL
        set(value) = prefs.edit().putString("supabase_url", value.trimEnd('/')).apply()

    var supabaseKey: String
        get() = prefs.getString("supabase_key", BuildConfig.SUPABASE_KEY) ?: BuildConfig.SUPABASE_KEY
        set(value) = prefs.edit().putString("supabase_key", value.trim()).apply()
}
