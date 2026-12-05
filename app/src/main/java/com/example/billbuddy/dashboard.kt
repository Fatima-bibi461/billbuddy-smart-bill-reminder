package com.example.billbuddy

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class DashboardActivity : AppCompatActivity() {

    private val channelId = "due_bill_reminders"
    private val notificationId = 1001
    private val notifPermissionCode = 201

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        createDueBillNotificationChannel()
        setupClicks()
        highlightBottomNav(isDashboard = true)
    }

    private fun createDueBillNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Due Bill Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for upcoming and overdue utility bills"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun triggerDueBillReminderNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                notifPermissionCode
            )
            return
        }

        val tapIntent = Intent(this, UpcomingBillsActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Next Due Bill: IESCO Electricity")
            .setContentText("Rs. 4,500 due Nov 22, 2026 (Due in 3 days)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        NotificationManagerCompat.from(this).notify(notificationId, builder.build())
        Toast.makeText(this, "Due-bill reminder notification sent", Toast.LENGTH_SHORT).show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_dashboard_options, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_trigger_reminder -> {
                triggerDueBillReminderNotification()
                true
            }
            R.id.action_refresh -> {
                Toast.makeText(this, "Dashboard refreshed", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, ProfileSettingsActivity::class.java))
                true
            }
            R.id.action_about -> {
                Toast.makeText(this, "Bill Overview · Lecture 11 & 12 Demo", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupClicks() {
        findViewById<View>(R.id.btnNotifyBell).setOnClickListener {
            triggerDueBillReminderNotification()
        }

        val openUpcoming = View.OnClickListener {
            startActivity(Intent(this, UpcomingBillsActivity::class.java))
        }

        val openAddBill = View.OnClickListener {
            startActivity(Intent(this, AddBillActivity::class.java))
        }

        findViewById<View>(R.id.tvReviewPending).setOnClickListener(openUpcoming)
        findViewById<View>(R.id.qaViewUpcoming).setOnClickListener(openUpcoming)
        findViewById<View>(R.id.tvViewAllUpcoming).setOnClickListener(openUpcoming)
        findViewById<View>(R.id.navUpcoming).setOnClickListener(openUpcoming)

        findViewById<View>(R.id.qaAddBill).setOnClickListener(openAddBill)
        findViewById<View>(R.id.fabAddBill).setOnClickListener(openAddBill)

        findViewById<View>(R.id.qaScanBill).setOnClickListener {
            Toast.makeText(this, "Scan Bill clicked", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.tvViewDetails).setOnClickListener {
            val detailIntent = Intent(this, BillDetailsActivity::class.java).apply {
                putExtra("bill_title", "IESCO Electricity")
                putExtra("bill_category", "Electricity")
                putExtra("bill_amount", "Rs. 4,500")
                putExtra("bill_due_date", "Due Nov 22, 2026")
                putExtra("bill_repeat_cycle", "Monthly")
                putExtra("bill_notes", "Auto-reminder enabled 3 days before due date")
            }
            startActivity(detailIntent)
        }

        findViewById<View>(R.id.navDashboard).setOnClickListener {
            // Already on Dashboard
        }
        findViewById<View>(R.id.navHistory).setOnClickListener {
            startActivity(Intent(this, PaymentHistoryActivity::class.java))
        }
        findViewById<View>(R.id.navProfile).setOnClickListener {
            startActivity(Intent(this, ProfileSettingsActivity::class.java))
        }
    }

    fun highlightBottomNav(isDashboard: Boolean) {
        val activeColor = getColor(R.color.navy_primary)
        val inactiveColor = getColor(R.color.navy_muted)

        val ivDash = findViewById<ImageView>(R.id.ivNavDashboard)
        val tvDash = findViewById<TextView>(R.id.tvNavDashboard)
        val ivUpc = findViewById<ImageView>(R.id.ivNavUpcoming)
        val tvUpc = findViewById<TextView>(R.id.tvNavUpcoming)
        val ivHist = findViewById<ImageView>(R.id.ivNavHistory)
        val tvHist = findViewById<TextView>(R.id.tvNavHistory)
        val ivProf = findViewById<ImageView>(R.id.ivNavProfile)
        val tvProf = findViewById<TextView>(R.id.tvNavProfile)

        ivDash.setColorFilter(if (isDashboard) activeColor else inactiveColor)
        tvDash.setTextColor(if (isDashboard) activeColor else inactiveColor)
        tvDash.setTypeface(null, if (isDashboard) Typeface.BOLD else Typeface.NORMAL)

        ivUpc.setColorFilter(if (!isDashboard) activeColor else inactiveColor)
        tvUpc.setTextColor(if (!isDashboard) activeColor else inactiveColor)
        tvUpc.setTypeface(null, if (!isDashboard) Typeface.BOLD else Typeface.NORMAL)

        ivHist.setColorFilter(inactiveColor)
        tvHist.setTextColor(inactiveColor)
        tvHist.setTypeface(null, Typeface.NORMAL)

        ivProf.setColorFilter(inactiveColor)
        tvProf.setTextColor(inactiveColor)
        tvProf.setTypeface(null, Typeface.NORMAL)
    }
}