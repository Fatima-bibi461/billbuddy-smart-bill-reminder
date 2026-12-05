package com.example.billbuddy

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray

class PaymentHistoryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment_history)

        val btnMonthFilter = findViewById<TextView>(R.id.btnMonthFilter)
        val tvHistoryTotalPaid = findViewById<TextView>(R.id.tvHistoryTotalPaid)
        val tvHistoryCompleted = findViewById<TextView>(R.id.tvHistoryCompleted)

        val prefs = getSharedPreferences("BillBuddyBillsPrefs", Context.MODE_PRIVATE)
        val billsArray = JSONArray(prefs.getString("bills_json", "[]") ?: "[]")
        var paidCount = 4
        for (i in 0 until billsArray.length()) {
            val item = billsArray.optJSONObject(i)
            if (item?.optString("status") == "Paid") {
                paidCount++
            }
        }
        tvHistoryTotalPaid.text = getString(R.string.rs_18_600)
        tvHistoryCompleted.text = "$paidCount ${getString(R.string.completed).lowercase()}"

        btnMonthFilter.setOnClickListener { anchor ->
            val popup = PopupMenu(this, anchor)
            listOf(
                getString(R.string.nov_2026),
                "Oct 2026",
                "Sep 2026"
            ).forEach { month ->
                popup.menu.add(month)
            }
            popup.setOnMenuItemClickListener { item ->
                val selectedMonth = item.title?.toString().orEmpty()
                btnMonthFilter.text = selectedMonth
                Toast.makeText(this, selectedMonth, Toast.LENGTH_SHORT).show()
                true
            }
            popup.show()
        }

        val activeColor = getColor(R.color.navy_primary)
        val inactiveColor = getColor(R.color.navy_muted)

        findViewById<ImageView>(R.id.ivNavDashboard).setColorFilter(inactiveColor)
        findViewById<TextView>(R.id.tvNavDashboard).apply {
            setTextColor(inactiveColor)
            setTypeface(null, Typeface.NORMAL)
        }

        findViewById<ImageView>(R.id.ivNavUpcoming).setColorFilter(inactiveColor)
        findViewById<TextView>(R.id.tvNavUpcoming).apply {
            setTextColor(inactiveColor)
            setTypeface(null, Typeface.NORMAL)
        }

        findViewById<ImageView>(R.id.ivNavHistory).setColorFilter(activeColor)
        findViewById<TextView>(R.id.tvNavHistory).apply {
            setTextColor(activeColor)
            setTypeface(null, Typeface.BOLD)
        }

        findViewById<ImageView>(R.id.ivNavProfile).setColorFilter(inactiveColor)
        findViewById<TextView>(R.id.tvNavProfile).apply {
            setTextColor(inactiveColor)
            setTypeface(null, Typeface.NORMAL)
        }

        findViewById<View>(R.id.navDashboard).setOnClickListener {
            startActivity(Intent(this, DashboardActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.navUpcoming).setOnClickListener {
            startActivity(Intent(this, UpcomingBillsActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.navHistory).setOnClickListener {
            // Already on Payment History
        }
        findViewById<View>(R.id.navProfile).setOnClickListener {
            startActivity(Intent(this, ProfileSettingsActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.fabAddBill).setOnClickListener {
            startActivity(Intent(this, AddBillActivity::class.java))
        }
    }
}