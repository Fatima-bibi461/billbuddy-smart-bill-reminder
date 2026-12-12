package com.example.billbuddy

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

object ThemeHelper {
    const val PREFS = "BillBuddyProfilePrefs"
    const val KEY = "theme_mode"

    fun current(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "Light") ?: "Light"

    fun saveAndApply(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, mode)
            .apply()
        apply(mode)
    }

    fun apply(mode: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "System" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }

    fun toggleLightDark(context: Context): String {
        val next = if (current(context) == "Dark") "Light" else "Dark"
        saveAndApply(context, next)
        return next
    }
}
