package com.example.billbuddy

import android.app.Activity
import android.content.Intent

object Nav {
    // Brings an existing screen to the front instead of stacking a new copy.
    fun go(from: Activity, target: Class<*>) {
        if (from.javaClass == target) return
        from.startActivity(
            Intent(from, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        if (from !is DashboardActivity) from.finish()   // Dashboard stays as the root
    }
}