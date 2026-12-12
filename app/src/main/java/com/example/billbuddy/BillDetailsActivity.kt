package com.example.billbuddy

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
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

        findViewById<ImageButton>(R.id.btnBackDetail).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnTopEdit).setOnClickListener { openEditAmountDialog() }
        findViewById<Button>(R.id.btnDetailEdit).setOnClickListener { openEditAmountDialog() }

        findViewById<Button>(R.id.btnDetailMarkPaid).setOnClickListener {
            val b = bill ?: return@setOnClickListener
            if (b.status == "Paid") {
                Toast.makeText(this, "Already marked as paid", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val today = BillUtils.todayIso()
            db.markPaidAndRoll(b, today)
            bill = b.copy(status = "Paid", paidDate = today)
            render()
            Toast.makeText(this, "${b.provider} · ${getString(R.string.status_paid)}", Toast.LENGTH_SHORT).show()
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
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:".toUri()
                putExtra("sms_body", "${b.provider} (${b.amount}) due on ${BillUtils.displayDate(b.dueDate)}")
            }
            if (smsIntent.resolveActivity(packageManager) != null) {
                startActivity(smsIntent)
            } else {
                Toast.makeText(this, getString(R.string.send_sms_alert), Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnDetailEmail).setOnClickListener {
            val b = bill ?: return@setOnClickListener
            val emailIntent = Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_SUBJECT, "BillBuddy Receipt: ${b.provider}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "${b.provider} — ${b.amount} (Due: ${BillUtils.displayDate(b.dueDate)})"
                )
            }
            startActivity(Intent.createChooser(emailIntent, getString(R.string.email_receipt)))
        }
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

    private fun openEditAmountDialog() {
        val b = bill ?: return
        val current = BillUtils.parseAmount(b.amount)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (current % 1.0 == 0.0) current.toLong().toString() else current.toString())
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.edit_bill))
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val value = input.text?.toString()?.replace(",", "")?.trim()?.toDoubleOrNull()
                if (value == null || value <= 0.0) {
                    Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show()
                } else {
                    val formatted = BillUtils.formatAmount(value)
                    db.updateBillAmount(b.id, formatted)
                    bill = b.copy(amount = formatted)
                    render()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}