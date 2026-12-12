package com.example.billbuddy

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.billbuddy.database.BillModelClass
import com.example.billbuddy.database.BillUtils
import com.example.billbuddy.database.DatabaseHandler
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PaymentHistoryActivity : AppCompatActivity() {

    private lateinit var db: DatabaseHandler
    private lateinit var btnMonthFilter: TextView
    private lateinit var tvHistoryTotalPaid: TextView
    private lateinit var tvHistoryPeriodNote: TextView
    private lateinit var tvHistoryCompleted: TextView
    private lateinit var tvHistoryOnTime: TextView
    private lateinit var layoutTransactions: LinearLayout

    // "yyyy-MM" of the month being shown, or null for all time.
    private var selectedMonth: String? = null

    private val barAmountIds = intArrayOf(
        R.id.tvBarAmount1, R.id.tvBarAmount2, R.id.tvBarAmount3, R.id.tvBarAmount4, R.id.tvBarAmount5
    )
    private val barViewIds = intArrayOf(
        R.id.viewBar1, R.id.viewBar2, R.id.viewBar3, R.id.viewBar4, R.id.viewBar5
    )
    private val barMonthIds = intArrayOf(
        R.id.tvBarMonth1, R.id.tvBarMonth2, R.id.tvBarMonth3, R.id.tvBarMonth4, R.id.tvBarMonth5
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment_history)

        db = DatabaseHandler(this)

        btnMonthFilter = findViewById(R.id.btnMonthFilter)
        tvHistoryTotalPaid = findViewById(R.id.tvHistoryTotalPaid)
        tvHistoryPeriodNote = findViewById(R.id.tvHistoryPeriodNote)
        tvHistoryCompleted = findViewById(R.id.tvHistoryCompleted)
        tvHistoryOnTime = findViewById(R.id.tvHistoryOnTime)
        layoutTransactions = findViewById(R.id.layoutTransactions)

        selectedMonth = savedInstanceState?.getString("selected_month")
        btnMonthFilter.text = selectedMonth?.let { monthLabel(it) } ?: "All time"
        btnMonthFilter.setOnClickListener { showMonthMenu() }

        setupBottomNav()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("selected_month", selectedMonth)
    }

    override fun onResume() {
        super.onResume()
        loadSummary()
    }

    private fun loadSummary() {
        val allPaid = db.viewBills().filter { it.status == "Paid" }
        val month = selectedMonth

        val shown = allPaid
            .filter { month == null || it.paidDate.startsWith(month) }
            .sortedByDescending { it.paidDate }

        tvHistoryTotalPaid.text =
            BillUtils.formatAmount(shown.sumOf { BillUtils.parseAmount(it.amount) })
        tvHistoryPeriodNote.text = month?.let { monthLabel(it) } ?: "All time"
        tvHistoryCompleted.text = "${shown.size} ${getString(R.string.completed).lowercase()}"
        tvHistoryOnTime.text = onTimeText(shown)

        renderChart(allPaid)
        renderTransactions(shown)
    }

    // Share of bills paid on or before their due date.
    private fun onTimeText(bills: List<BillModelClass>): String {
        val checked = bills.mapNotNull {
            val paid = BillUtils.parseDate(it.paidDate)
            val due = BillUtils.parseDate(it.dueDate)
            if (paid == null || due == null) null else !paid.after(due)
        }
        if (checked.isEmpty()) return "-"
        val percent = checked.count { it } * 100 / checked.size
        return "$percent% on time"
    }

    // Five bars: this month and the four before it. Always uses all paid bills,
    // so the chart does not change when the month filter changes.
    private fun renderChart(allPaid: List<BillModelClass>) {
        val monthKeys = ArrayList<String>()
        val monthNames = ArrayList<String>()
        val labelFormat = SimpleDateFormat("MMM", Locale.getDefault())
        for (back in 4 downTo 0) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -back)
            }
            monthKeys.add(BillUtils.toIso(cal.time).substring(0, 7))
            monthNames.add(labelFormat.format(cal.time))
        }

        val totals = monthKeys.map { key ->
            allPaid.filter { it.paidDate.startsWith(key) }
                .sumOf { BillUtils.parseAmount(it.amount) }
        }
        val biggest = totals.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0

        val density = resources.displayMetrics.density
        val maxBarPx = (72 * density).toInt()
        val minBarPx = (4 * density).toInt()

        for (i in 0 until 5) {
            findViewById<TextView>(barMonthIds[i]).text = monthNames[i]
            findViewById<TextView>(barAmountIds[i]).text = shortAmount(totals[i])
            val bar = findViewById<View>(barViewIds[i])
            bar.layoutParams = bar.layoutParams.apply {
                height = maxOf(minBarPx, (maxBarPx * (totals[i] / biggest)).toInt())
            }
        }
    }

    // 15200 -> "15.2k", 950 -> "950", 0 -> "0"
    private fun shortAmount(value: Double): String = when {
        value >= 1000 -> String.format(Locale.US, "%.1fk", value / 1000)
        else -> String.format(Locale.US, "%.0f", value)
    }

    private fun showMonthMenu() {
        val months = db.viewBills()
            .filter { it.status == "Paid" && it.paidDate.length >= 7 }
            .map { it.paidDate.substring(0, 7) }
            .distinct()
            .sortedDescending()

        val popup = PopupMenu(this, btnMonthFilter)
        popup.menu.add(0, 0, 0, "All time")
        months.forEachIndexed { i, m -> popup.menu.add(0, i + 1, i + 1, monthLabel(m)) }
        popup.setOnMenuItemClickListener { item ->
            selectedMonth = if (item.itemId == 0) null else months[item.itemId - 1]
            btnMonthFilter.text = selectedMonth?.let { monthLabel(it) } ?: "All time"
            loadSummary()
            true
        }
        popup.show()
    }

    // "2026-11" -> "Nov 2026"
    private fun monthLabel(yearMonth: String): String {
        val date = BillUtils.parseDate("$yearMonth-01") ?: return yearMonth
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(date)
    }

    private fun renderTransactions(bills: List<BillModelClass>) {
        layoutTransactions.removeAllViews()

        val gap = (8 * resources.displayMetrics.density).toInt()

        if (bills.isEmpty()) {
            layoutTransactions.addView(TextView(this).apply {
                text = "No payments for this period"
                setTextColor(getColor(R.color.navy_muted))
                textSize = 13f
                setPadding(0, gap * 2, 0, 0)
            })
            return
        }

        bills.forEach { bill ->
            val row = layoutInflater.inflate(R.layout.activity_item_bill_row, layoutTransactions, false)

            row.findViewById<TextView>(R.id.tvBillTitle).text = bill.provider
            row.findViewById<TextView>(R.id.tvBillSubtitle).text =
                "${bill.category} · Paid ${BillUtils.displayDate(bill.paidDate)}"
            row.findViewById<TextView>(R.id.tvBillAmount).text = bill.amount
            row.findViewById<TextView>(R.id.tvBillStatus).apply {
                text = getString(R.string.status_paid)
                setBackgroundResource(R.drawable.bg_pill_green)
                setTextColor(getColor(R.color.status_green_text))
            }
            row.findViewById<View>(R.id.btnMoreActions).visibility = View.GONE

            row.setOnClickListener {
                startActivity(
                    Intent(this, BillDetailsActivity::class.java).putExtra("bill_id", bill.id)
                )
            }

            row.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = gap }

            layoutTransactions.addView(row)
        }
    }

    private fun setupBottomNav() {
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
            Nav.go(this, DashboardActivity::class.java)
        }
        findViewById<View>(R.id.navUpcoming).setOnClickListener {
            Nav.go(this, UpcomingBillsActivity::class.java)
        }
        findViewById<View>(R.id.navHistory).setOnClickListener {
            // Already on Payment History
        }
        findViewById<View>(R.id.navProfile).setOnClickListener {
            Nav.go(this, ProfileSettingsActivity::class.java)
        }
        findViewById<View>(R.id.fabAddBill).setOnClickListener {
            startActivity(Intent(this, AddBillActivity::class.java))
        }
    }
}