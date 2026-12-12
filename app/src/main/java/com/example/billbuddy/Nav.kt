package com.example.billbuddy

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat

object Nav {
    enum class Tab { Dashboard, Upcoming, History, Profile }

    // Brings an existing screen to the front instead of stacking a new copy.
    fun go(from: Activity, target: Class<*>) {
        if (from.javaClass == target) return
        from.startActivity(
            Intent(from, target).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        if (from !is DashboardActivity) from.finish()
    }

    fun bindBottomNav(activity: Activity, current: Tab) {
        val active = ContextCompat.getColor(activity, R.color.navy_primary)
        val inactive = ContextCompat.getColor(activity, R.color.navy_muted)

        fun style(iconId: Int, textId: Int, selected: Boolean) {
            val color = if (selected) active else inactive
            activity.findViewById<ImageView>(iconId).apply {
                imageTintList = ColorStateList.valueOf(color)
            }
            activity.findViewById<TextView>(textId).apply {
                setTextColor(color)
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            }
        }

        style(R.id.ivNavDashboard, R.id.tvNavDashboard, current == Tab.Dashboard)
        style(R.id.ivNavUpcoming, R.id.tvNavUpcoming, current == Tab.Upcoming)
        style(R.id.ivNavHistory, R.id.tvNavHistory, current == Tab.History)
        style(R.id.ivNavProfile, R.id.tvNavProfile, current == Tab.Profile)

        activity.findViewById<View>(R.id.navDashboard).setOnClickListener {
            go(activity, DashboardActivity::class.java)
        }
        activity.findViewById<View>(R.id.navUpcoming).setOnClickListener {
            go(activity, UpcomingBillsActivity::class.java)
        }
        activity.findViewById<View>(R.id.navHistory).setOnClickListener {
            go(activity, PaymentHistoryActivity::class.java)
        }
        activity.findViewById<View>(R.id.navProfile).setOnClickListener {
            go(activity, ProfileSettingsActivity::class.java)
        }
        activity.findViewById<View>(R.id.fabAddBill).apply {
            bringToFront()
            setOnClickListener {
                activity.startActivity(Intent(activity, AddBillActivity::class.java))
            }
        }
    }
}
