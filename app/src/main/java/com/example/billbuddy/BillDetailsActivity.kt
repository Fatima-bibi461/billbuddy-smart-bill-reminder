package com.example.billbuddy

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.billbuddy.database.BillModelClass
import com.example.billbuddy.database.BillUtils
import com.example.billbuddy.database.DatabaseHandler

class BillDetailsActivity : AppCompatActivity() {

    private lateinit var db: DatabaseHandler
    private var bill: BillModelClass? = null

    private lateinit var tvTitle: TextView
    private lateinit var tvCategory: TextView
    private lateinit var tvAmount: TextView
    private lateinit var tvBadge: TextView
    private lateinit var tvDueDate: TextView
    private lateinit var tvRepeat: TextView
    private lateinit var tvNotes: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bill_details)

        db = DatabaseHandler(this)

        tvTitle = findViewById(R.id.tvDetailBillTitle)
        tvCategory = findViewById(R.id.tvDetailBillCategory)
        tvAmount = findViewById(R.id.tvDetailAmountDue)
        tvBadge = findViewById(R.id.tvDetailUrgencyBadge)
        tvDueDate = findViewById(R.id.tvDetailDueDate)
        tvRepeat = findViewById(R.id.tvDetailRepeatCycle)
        tvNotes = findViewById(R.id.tvDetailNotes)

        val billId = intent.getIntExtra("bill_id", -1)
        bill = if (billId != -1) db.getBill(billId) else null

        if (bill == null) {
            Toast.makeText(this, "Bill not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        render()
        registerForContextMenu(findViewById(R.id.tvDetailBillTitle))

        findViewById<ImageButton>(R.id.btnBackDetail).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnTopEdit).setOnClickListener { openEditor() }
        findViewById<Button>(R.id.btnDetailEdit).setOnClickListener { openEditor() }
        findViewById<ImageButton>(R.id.btnTopEdit).setOnLongClickListener { anchor ->
            showBillPopup(anchor)
            true
        }

        findViewById<Button>(R.id.btnDetailMarkPaid).setOnClickListener {
            markPaid()
        }

        findViewById<Button>(R.id.btnDetailDelete).setOnClickListener {
            val b = bill ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete_bill))
                .setMessage("Delete ${b.provider}?")
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    db.deleteBill(b.id)
                    finish()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        findViewById<Button>(R.id.btnDetailSms).setOnClickListener {
            val b = bill ?: return@setOnClickListener
            ShareHelper.sendSms(this, b)
        }

        findViewById<Button>(R.id.btnDetailEmail).setOnClickListener {
            val b = bill ?: return@setOnClickListener
            ShareHelper.sendEmail(this, b)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!::db.isInitialized) return
        val billId = intent.getIntExtra("bill_id", -1)
        if (billId != -1) {
            bill = db.getBill(billId)
            if (bill == null) {
                finish()
                return
            }
            render()
        }
    }

    override fun onCreateContextMenu(
        menu: android.view.ContextMenu,
        v: android.view.View,
        menuInfo: android.view.ContextMenu.ContextMenuInfo?
    ) {
        super.onCreateContextMenu(menu, v, menuInfo)
        menu.setHeaderTitle(bill?.provider ?: "Bill")
        menuInflater.inflate(R.menu.menu_bill_item_actions, menu)
    }

    override fun onContextItemSelected(item: android.view.MenuItem): Boolean {
        return handleMenu(item.itemId) || super.onContextItemSelected(item)
    }

    private fun showBillPopup(anchor: android.view.View) {
        val popup = android.widget.PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_bill_item_actions, popup.menu)
        popup.setOnMenuItemClickListener { handleMenu(it.itemId) }
        popup.show()
    }

    private fun handleMenu(actionId: Int): Boolean {
        val b = bill ?: return false
        return when (actionId) {
            R.id.bill_action_edit -> {
                openEditor()
                true
            }
            R.id.bill_action_mark_paid -> {
                markPaid()
                true
            }
            R.id.bill_action_share -> {
                ShareHelper.shareChooser(this, b)
                true
            }
            R.id.bill_action_delete -> {
                findViewById<Button>(R.id.btnDetailDelete).performClick()
                true
            }
            else -> false
        }
    }

    private fun openEditor() {
        val b = bill ?: return
        startActivity(Intent(this, AddBillActivity::class.java).putExtra("bill_id", b.id))
    }

    private fun markPaid() {
        val b = bill ?: return
        if (b.status == "Paid") {
            Toast.makeText(this, "Already marked as paid", Toast.LENGTH_SHORT).show()
            return
        }
        val today = BillUtils.todayIso()
        val ok = db.markPaidAndRoll(b, today)
        if (!ok) {
            Toast.makeText(this, "Could not update this bill", Toast.LENGTH_SHORT).show()
            return
        }
        bill = db.getBill(b.id) ?: b.copy(status = "Paid", paidDate = today)
        render()
        Toast.makeText(this, "${b.provider} · ${getString(R.string.status_paid)}", Toast.LENGTH_SHORT).show()
    }

    private fun render() {
        val b = bill ?: return
        val status = BillUtils.statusFor(b)

        tvTitle.text = b.provider
        tvCategory.text = b.category
        tvAmount.text = b.amount
        tvDueDate.text = BillUtils.displayDate(b.dueDate)
        tvRepeat.text = b.repeatCycle
        tvNotes.text = b.notes.ifBlank { "No notes" }

        tvBadge.text = if (status == "Paid") {
            if (b.paidDate.isNotBlank()) "Paid on ${BillUtils.displayDate(b.paidDate)}"
            else getString(R.string.status_paid)
        } else {
            BillUtils.dueLabel(b.dueDate)
        }

        when (status) {
            "Overdue" -> {
                tvBadge.setBackgroundResource(R.drawable.bg_pill_red)
                tvBadge.setTextColor(getColor(R.color.status_red_text))
            }
            "Due Soon" -> {
                tvBadge.setBackgroundResource(R.drawable.bg_pill_amber)
                tvBadge.setTextColor(getColor(R.color.status_amber_text))
            }
            "Paid" -> {
                tvBadge.setBackgroundResource(R.drawable.bg_pill_green)
                tvBadge.setTextColor(getColor(R.color.status_green_text))
            }
            else -> {
                tvBadge.setBackgroundResource(R.drawable.bg_rounded_soft_blue)
                tvBadge.setTextColor(getColor(R.color.navy_primary))
            }
        }
    }

}