package com.example.billbuddy

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

class BillBuddyApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Re-apply the Light / Dark / System choice saved in Profile & Settings.
        val mode = getSharedPreferences("BillBuddyProfilePrefs", MODE_PRIVATE)
            .getString("theme_mode", "Light")
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "System" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> AppCompatDelegate.MODE_NIGHT_NO
            }
        )

        // Daily bill reminder check, around 9 AM.
        ReminderWorker.createChannel(this)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil9am(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "bill_reminders",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun delayUntil9am(): Long {
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }
}