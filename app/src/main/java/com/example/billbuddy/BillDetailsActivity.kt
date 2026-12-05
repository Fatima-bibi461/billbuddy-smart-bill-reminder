package com.example.billbuddy

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

class BillDetailsActivity : AppCompatActivity() {

    private val billsPrefsName = "BillBuddyBillsPrefs"
    private var billIndex: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bill_details)

        val btnBackDetail = findViewById<ImageButton>(R.id.btnBackDetail)
        val btnTopEdit = findViewById<ImageButton>(R.id.btnTopEdit)

        val tvDetailBillTitle = findViewById<TextView>(R.id.tvDetailBillTitle)
        val tvDetailBillCategory = findViewById<TextView>(R.id.tvDetailBillCategory)
        val tvDetailAmountDue = findViewById<TextView>(R.id.tvDetailAmountDue)
        val tvDetailUrgencyBadge = findViewById<TextView>(R.id.tvDetailUrgencyBadge)
        val tvDetailDueDate = findViewById<TextView>(R.id.tvDetailDueDate)
        val tvDetailRepeatCycle = findViewById<TextView>(R.id.tvDetailRepeatCycle)
        val tvDetailNotes = findViewById<TextView>(R.id.tvDetailNotes)

        val btnDetailMarkPaid = findViewById<Button>(R.id.btnDetailMarkPaid)
        val btnDetailEdit = findViewById<Button>(R.id.btnDetailEdit)
        val btnDetailDelete = findViewById<Button>(R.id.btnDetailDelete)
        val btnDetailSms = findViewById<Button>(R.id.btnDetailSms)
        val btnDetailEmail = findViewById<Button>(R.id.btnDetailEmail)

        btnBackDetail.setOnClickListener { finish() }

        val prefs = getSharedPreferences(billsPrefsName, Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("bills_json", "[]") ?: "[]")

        billIndex = intent.getIntExtra("bill_index", -1)
        val savedObj: JSONObject? = if (billIndex in 0 until array.length()) {
            array.optJSONObject(billIndex)
        } else if (array.length() > 0 && intent.getStringExtra("bill_title") == null) {
            billIndex = array.length() - 1
            array.optJSONObject(billIndex)
        } else {
            null
        }

        var title = intent.getStringExtra("bill_title")
            ?: savedObj?.optString("title")
            ?: getString(R.string.sample_bill_iesco)
        var category = intent.getStringExtra("bill_category")
            ?: savedObj?.optString("category")
            ?: getString(R.string.category_electricity)
        var amount = intent.getStringExtra("bill_amount")
            ?: savedObj?.optString("amount")
            ?: getString(R.string.sample_amount_due)
        var dueDate = intent.getStringExtra("bill_due_date")
            ?: savedObj?.optString("dueDate")
            ?: getString(R.string.sample_due_date)
        var repeatCycle = intent.getStringExtra("bill_repeat_cycle")
            ?: savedObj?.optString("repeatCycle")
            ?: getString(R.string.sample_repeat_cycle)
        var notes = intent.getStringExtra("bill_notes")
            ?: savedObj?.optString("notes")
            ?: getString(R.string.sample_bill_notes)
        var status = savedObj?.optString("status") ?: "Due Soon"

        fun renderDetails() {
            tvDetailBillTitle.text = title
            tvDetailBillCategory.text = category
            tvDetailAmountDue.text = amount
            tvDetailDueDate.text = dueDate
            tvDetailRepeatCycle.text = repeatCycle
            tvDetailNotes.text = notes
            tvDetailUrgencyBadge.text = if (status == "Paid") {
                getString(R.string.status_paid)
            } else {
                getString(R.string.sample_urgency_badge)
            }
        }

        fun persistChanges() {
            val currentArray = JSONArray(prefs.getString("bills_json", "[]") ?: "[]")
            val obj = JSONObject().apply {
                put("title", title)
                put("category", category)
                put("amount", amount)
                put("dueDate", dueDate)
                put("repeatCycle", repeatCycle)
                put("notes", notes)
                put("status", status)
            }
            if (billIndex in 0 until currentArray.length()) {
                currentArray.put(billIndex, obj)
            } else {
                currentArray.put(obj)
                billIndex = currentArray.length() - 1
            }
            prefs.edit().putString("bills_json", currentArray.toString()).apply()
        }

        fun openEditAmountDialog() {
            val input = EditText(this).apply { setText(amount) }
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.edit_bill))
                .setView(input)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val updated = input.text?.toString()?.trim().orEmpty()
                    if (updated.isNotEmpty()) {
                        amount = updated
                        persistChanges()
                        renderDetails()
                        Toast.makeText(this, getString(R.string.edit_bill), Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        renderDetails()

        btnTopEdit.setOnClickListener { openEditAmountDialog() }
        btnDetailEdit.setOnClickListener { openEditAmountDialog() }

        btnDetailMarkPaid.setOnClickListener {
            status = "Paid"
            persistChanges()
            renderDetails()
            Toast.makeText(this, "$title · ${getString(R.string.status_paid)}", Toast.LENGTH_SHORT).show()
        }

        btnDetailDelete.setOnClickListener {
            val currentArray = JSONArray(prefs.getString("bills_json", "[]") ?: "[]")
            if (billIndex in 0 until currentArray.length()) {
                currentArray.remove(billIndex)
                prefs.edit().putString("bills_json", currentArray.toString()).apply()
            }
            Toast.makeText(this, getString(R.string.delete_bill), Toast.LENGTH_SHORT).show()
            finish()
        }

        btnDetailSms.setOnClickListener {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = android.net.Uri.parse("smsto:")
                putExtra("sms_body", "$title ($amount) due on $dueDate")
            }
            if (smsIntent.resolveActivity(packageManager) != null) {
                startActivity(smsIntent)
            } else {
                Toast.makeText(this, getString(R.string.send_sms_alert), Toast.LENGTH_SHORT).show()
            }
        }

        btnDetailEmail.setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_SUBJECT, "BillBuddy Receipt: $title")
                putExtra(Intent.EXTRA_TEXT, "$title — $amount (Due: $dueDate)")
            }
            startActivity(Intent.createChooser(emailIntent, getString(R.string.email_receipt)))
        }
    }
}