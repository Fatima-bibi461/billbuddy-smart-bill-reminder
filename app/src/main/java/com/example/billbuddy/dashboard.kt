package com.example.billbuddy

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.billbuddy.database.BillModelClass
import com.example.billbuddy.database.BillUtils
import com.example.billbuddy.database.DatabaseHandler
import java.util.Calendar

class DashboardActivity : AppCompatActivity() {

    private val channelId = "due_bill_reminders"
    private val notificationId = 1001
    private val notifPermissionCode = 201

    private lateinit var db: DatabaseHandler
    private lateinit var tvGreeting: TextView
    private lateinit var tvAvatar: TextView

    private lateinit var tvTotalPending: TextView
    private lateinit var tvUnpaidCount: TextView
    private lateinit var tvOverdueCount: TextView
    private lateinit var tvOverdueNote: TextView
    private lateinit var tvPaidAmount: TextView
    private lateinit var tvPaidCount: TextView
    private lateinit var layoutNextDue: View
    private lateinit var tvNextDueBadge: TextView
    private lateinit var tvNextDueTitle: TextView
    private lateinit var tvNextDueDate: TextView
    private lateinit var tvNextDueAmount: TextView
    private lateinit var tvNextDueMeta: TextView
    private lateinit var tvNoBills: TextView
    private lateinit var layoutUpcomingPreview: LinearLayout
    private lateinit var tvNoUpcoming: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Not logged in? Send the person to the login screen instead.
        val loginPrefs = getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
        if (loginPrefs.getString("session_email", null).isNullOrEmpty()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_dashboard)

        db = DatabaseHandler(this)
        tvGreeting = findViewById(R.id.tvGreeting)
        tvAvatar = findViewById(R.id.tvAvatar)

        tvTotalPending = findViewById(R.id.tvTotalPending)
        tvUnpaidCount = findViewById(R.id.tvUnpaidCount)
        tvOverdueCount = findViewById(R.id.tvOverdueCount)
        tvOverdueNote = findViewById(R.id.tvOverdueNote)
        tvPaidAmount = findViewById(R.id.tvPaidAmount)
        tvPaidCount = findViewById(R.id.tvPaidCount)
        layoutNextDue = findViewById(R.id.layoutNextDue)
        tvNextDueBadge = findViewById(R.id.tvNextDueBadge)
        tvNextDueTitle = findViewById(R.id.tvNextDueTitle)
        tvNextDueDate = findViewById(R.id.tvNextDueDate)
        tvNextDueAmount = findViewById(R.id.tvNextDueAmount)
        tvNextDueMeta = findViewById(R.id.tvNextDueMeta)
        tvNoBills = findViewById(R.id.tvNoBills)
        layoutUpcomingPreview = findViewById(R.id.layoutUpcomingPreview)
        tvNoUpcoming = findViewById(R.id.tvNoUpcoming)

        createDueBillNotificationChannel()
        setupClicks()
        setupAvatarMenu()
        setupGreetingMenus()
        Nav.bindBottomNav(this, Nav.Tab.Dashboard)
    }

    override fun onResume() {
        super.onResume()
        if (!::tvGreeting.isInitialized) return
        showUserInfo()
        refreshDashboard()
    }

    private fun showUserInfo() {
        val prefs = getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
        val fullName = prefs.getString("user_name", "").orEmpty().trim()
        val firstName = fullName.split(" ").firstOrNull().orEmpty().ifEmpty { "there" }

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val part = when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }

        tvGreeting.text = "$part, $firstName"
        tvAvatar.text = fullName.take(1).uppercase().ifEmpty { "U" }
    }

    // Rebuilds every number and card from the logged-in account's bills.
    private fun refreshDashboard() {
        val bills = BillUtils.dueSorted(db.viewBills())
        val unpaid = bills.filter { it.status != "Paid" }
        val overdueCount = unpaid.count { BillUtils.statusFor(it) == "Overdue" }

        tvTotalPending.text =
            BillUtils.formatAmount(unpaid.sumOf { BillUtils.parseAmount(it.amount) })
        tvUnpaidCount.text = when (unpaid.size) {
            0 -> "No unpaid bills"
            1 -> "1 unpaid bill"
            else -> "${unpaid.size} unpaid bills"
        }

        tvOverdueCount.text = if (overdueCount == 1) "1 Bill" else "$overdueCount Bills"
        tvOverdueNote.text = if (overdueCount == 0) "All clear" else "Action needed"

        // paid_date is saved as yyyy-MM-dd, so the first 7 characters are the year and month.
        val thisMonth = BillUtils.todayIso().substring(0, 7)
        val paidNow = bills.filter { it.status == "Paid" && it.paidDate.startsWith(thisMonth) }
        tvPaidAmount.text =
            BillUtils.formatAmount(paidNow.sumOf { BillUtils.parseAmount(it.amount) })
        tvPaidCount.text =
            if (paidNow.size == 1) "1 bill settled" else "${paidNow.size} bills settled"

        val next = unpaid.firstOrNull()
        if (next == null) {
            layoutNextDue.visibility = View.GONE
            tvNoBills.visibility = View.VISIBLE
            tvNoBills.text = if (bills.isEmpty()) {
                "No bills yet. Tap + to add your first bill."
            } else {
                "You're all caught up. No pending bills."
            }
        } else {
            layoutNextDue.visibility = View.VISIBLE
            tvNoBills.visibility = View.GONE
            tvNextDueTitle.text = next.provider
            tvNextDueDate.text = "Due ${BillUtils.displayDate(next.dueDate)}"
            tvNextDueAmount.text = next.amount
            tvNextDueMeta.text = "${next.category} · ${next.repeatCycle}"
            tvNextDueBadge.text = BillUtils.dueLabel(next.dueDate)
            styleStatus(tvNextDueBadge, BillUtils.statusFor(next))
        }

        renderUpcomingPreview(unpaid.drop(1).take(3))
    }

    private fun renderUpcomingPreview(bills: List<BillModelClass>) {
        layoutUpcomingPreview.removeAllViews()
        if (bills.isEmpty()) {
            tvNoUpcoming.visibility = View.VISIBLE
            return
        }
        tvNoUpcoming.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        val gap = (8 * resources.displayMetrics.density).toInt()

        bills.forEach { bill ->
            val row = inflater.inflate(R.layout.activity_item_bill_row, layoutUpcomingPreview, false)

            row.findViewById<TextView>(R.id.tvBillTitle).text = bill.provider
            row.findViewById<TextView>(R.id.tvBillSubtitle).text =
                "${bill.category} · ${BillUtils.displayDate(bill.dueDate)}"
            row.findViewById<TextView>(R.id.tvBillAmount).text = bill.amount

            val tvStatus = row.findViewById<TextView>(R.id.tvBillStatus)
            val status = BillUtils.statusFor(bill)
            tvStatus.text = status
            styleStatus(tvStatus, status)

            row.findViewById<ImageButton>(R.id.btnMoreActions).setOnClickListener { anchor ->
                showBillPopupMenu(anchor, bill)
            }
            row.setOnClickListener {
                openBill(bill.id)
            }
            row.setOnLongClickListener { anchor ->
                showBillPopupMenu(anchor, bill)
                true
            }

            row.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = gap }

            layoutUpcomingPreview.addView(row)
        }
    }

    private fun styleStatus(tv: TextView, status: String) {
        when (status) {
            "Overdue" -> {
                tv.setBackgroundResource(R.drawable.bg_pill_red)
                tv.setTextColor(getColor(R.color.status_red_text))
            }
            "Due Soon" -> {
                tv.setBackgroundResource(R.drawable.bg_pill_amber)
                tv.setTextColor(getColor(R.color.status_amber_text))
            }
            "Paid" -> {
                tv.setBackgroundResource(R.drawable.bg_pill_green)
                tv.setTextColor(getColor(R.color.status_green_text))
            }
            else -> {
                tv.setBackgroundResource(R.drawable.bg_rounded_soft_blue)
                tv.setTextColor(getColor(R.color.navy_primary))
            }
        }
    }

    private fun setupAvatarMenu() {
        tvAvatar.setOnClickListener { anchor ->
            showHeaderPopup(anchor)
        }
    }

    private fun setupGreetingMenus() {
        registerForContextMenu(tvGreeting)
        findViewById<View>(R.id.btnThemeToggle).setOnClickListener {
            val mode = ThemeHelper.toggleLightDark(this)
            Toast.makeText(this, "$mode theme", Toast.LENGTH_SHORT).show()
        }
        tvGreeting.setOnClickListener { showHeaderPopup(it) }
        tvGreeting.setOnLongClickListener { it.showContextMenu() }
    }

    private fun showHeaderPopup(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_dashboard_options, popup.menu)
        popup.setOnMenuItemClickListener { onOptionsItemSelected(it) }
        popup.show()
    }

    private fun showBillPopupMenu(anchor: View, bill: BillModelClass) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_bill_item_actions, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.bill_action_edit -> {
                    startActivity(
                        Intent(this, AddBillActivity::class.java).putExtra("bill_id", bill.id)
                    )
                    true
                }
                R.id.bill_action_mark_paid -> {
                    markBillPaid(bill.id)
                    true
                }
                R.id.bill_action_share -> {
                    ShareHelper.shareChooser(this, bill)
                    true
                }
                R.id.bill_action_delete -> {
                    db.deleteBill(bill.id)
                    refreshDashboard()
                    Toast.makeText(this, "${bill.provider} deleted", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun markBillPaid(billId: Int) {
        val bill = db.getBill(billId) ?: return
        if (bill.status == "Paid") {
            Toast.makeText(this, "Already marked as paid", Toast.LENGTH_SHORT).show()
            return
        }
        val ok = db.markPaidAndRoll(bill, BillUtils.todayIso())
        Toast.makeText(
            this,
            if (ok) "${bill.provider} marked as paid" else "Could not update bill",
            Toast.LENGTH_SHORT
        ).show()
        refreshDashboard()
    }

    private fun openBill(billId: Int) {
        startActivity(Intent(this, BillDetailsActivity::class.java).putExtra("bill_id", billId))
    }

    override fun onCreateContextMenu(
        menu: android.view.ContextMenu,
        v: View,
        menuInfo: android.view.ContextMenu.ContextMenuInfo?
    ) {
        super.onCreateContextMenu(menu, v, menuInfo)
        if (v.id == R.id.tvGreeting) {
            menu.setHeaderTitle(tvGreeting.text)
            menuInflater.inflate(R.menu.menu_greeting_context, menu)
        }
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.greeting_profile -> {
                startActivity(Intent(this, ProfileSettingsActivity::class.java))
                true
            }
            R.id.greeting_refresh -> {
                refreshDashboard()
                Toast.makeText(this, "Dashboard refreshed", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.greeting_about -> {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.about_billbuddy))
                    .setMessage("BillBuddy v1.0\nSmart utility bill tracker.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                true
            }
            R.id.greeting_logout -> {
                confirmLogout()
                true
            }
            else -> super.onContextItemSelected(item)
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Log out?")
            .setMessage("You will need to sign in again.")
            .setPositiveButton("Log out") { _, _ ->
                getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
                    .edit().clear().apply()
                Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // The unpaid bill with the nearest due date, or null if there is none.
    private fun nextUnpaidBill(): BillModelClass? {
        return BillUtils.dueSorted(db.viewBills()).firstOrNull { it.status != "Paid" }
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

        val bill = nextUnpaidBill()
        if (bill == null) {
            Toast.makeText(this, "No pending bills to remind you about", Toast.LENGTH_SHORT).show()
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
            .setContentTitle("Next Due Bill: ${bill.provider}")
            .setContentText(
                "${bill.amount} · ${BillUtils.dueLabel(bill.dueDate)} (${BillUtils.displayDate(bill.dueDate)})"
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        NotificationManagerCompat.from(this).notify(notificationId, builder.build())
        Toast.makeText(this, "Due-bill reminder notification sent", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notifPermissionCode &&
            grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        ) {
            triggerDueBillReminderNotification()
        }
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
                refreshDashboard()
                Toast.makeText(this, "Dashboard refreshed", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, ProfileSettingsActivity::class.java))
                true
            }
            R.id.action_about -> {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.about_billbuddy))
                    .setMessage("BillBuddy v1.0\nSmart utility bill tracker.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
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
            startActivity(Intent(this, AddBillActivity::class.java).putExtra("auto_scan", true))
        }
        findViewById<View>(R.id.tvViewDetails).setOnClickListener {
            val bill = nextUnpaidBill()
            if (bill == null) {
                Toast.makeText(this, "No pending bills yet. Add one first.", Toast.LENGTH_SHORT).show()
            } else {
                openBill(bill.id)
            }
        }
    }
}