package com.example.billbuddy

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.json.JSONArray
import org.json.JSONObject

class AddBillActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_bill)

        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        val btnScanBill = findViewById<Button>(R.id.btnScanBill)

        val tilProvider = findViewById<TextInputLayout>(R.id.tilProviderName)
        val tilCategory = findViewById<TextInputLayout>(R.id.tilCategory)
        val tilAmount = findViewById<TextInputLayout>(R.id.tilAmount)
        val tilDueDate = findViewById<TextInputLayout>(R.id.tilDueDate)
        val tilRepeatCycle = findViewById<TextInputLayout>(R.id.tilRepeatCycle)

        val etProvider = findViewById<TextInputEditText>(R.id.etProviderName)
        val actvCategory = findViewById<AutoCompleteTextView>(R.id.actvCategory)
        val etAmount = findViewById<TextInputEditText>(R.id.etAmount)
        val etDueDate = findViewById<TextInputEditText>(R.id.etDueDate)
        val actvRepeatCycle = findViewById<AutoCompleteTextView>(R.id.actvRepeatCycle)
        val etNotes = findViewById<TextInputEditText>(R.id.etNotes)

        val btnSaveBill = findViewById<Button>(R.id.btnSaveBill)
        val btnCancelBill = findViewById<Button>(R.id.btnCancelBill)

        val categories = listOf("Electricity", "Gas", "Internet", "Water", "Phone", "Other")
        actvCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        )

        val repeatCycles = listOf("One-time", "Weekly", "Monthly", "Quarterly", "Yearly")
        actvRepeatCycle.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, repeatCycles)
        )

        btnBack.setOnClickListener { finish() }
        btnCancelBill.setOnClickListener { finish() }

        btnScanBill.setOnClickListener {
            Toast.makeText(
                this,
                "Bill scanner ready—enter or verify bill details below",
                Toast.LENGTH_SHORT
            ).show()
        }

        btnSaveBill.setOnClickListener {
            tilProvider.error = null
            tilCategory.error = null
            tilAmount.error = null
            tilDueDate.error = null
            tilRepeatCycle.error = null

            val provider = etProvider.text?.toString()?.trim().orEmpty()
            val category = actvCategory.text?.toString()?.trim().orEmpty()
            val amountRaw = etAmount.text?.toString()?.trim().orEmpty()
            val dueDate = etDueDate.text?.toString()?.trim().orEmpty()
            val repeatCycle = actvRepeatCycle.text?.toString()?.trim().orEmpty().ifEmpty { "Monthly" }
            val notes = etNotes.text?.toString()?.trim().orEmpty()

            if (provider.isEmpty()) {
                tilProvider.error = "Provider name is required"
                return@setOnClickListener
            }
            if (category.isEmpty() || category == "Select category") {
                tilCategory.error = "Please select a category"
                return@setOnClickListener
            }
            if (amountRaw.isEmpty()) {
                tilAmount.error = "Amount is required"
                return@setOnClickListener
            }
            if (dueDate.isEmpty()) {
                tilDueDate.error = "Due date is required"
                return@setOnClickListener
            }

            saveBillRecord(
                provider = provider,
                category = category,
                amountFormatted = "Rs. $amountRaw",
                dueDate = dueDate,
                repeatCycle = repeatCycle,
                notes = notes,
                status = "Due Soon"
            )

            Toast.makeText(this, "$provider bill saved", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun saveBillRecord(
        provider: String,
        category: String,
        amountFormatted: String,
        dueDate: String,
        repeatCycle: String,
        notes: String,
        status: String
    ) {
        val prefs = getSharedPreferences("BillBuddyBillsPrefs", Context.MODE_PRIVATE)
        val existingJson = prefs.getString("bills_json", "[]") ?: "[]"
        val array = JSONArray(existingJson)

        val billObj = JSONObject().apply {
            put("title", provider)
            put("category", category)
            put("amount", amountFormatted)
            put("dueDate", dueDate)
            put("repeatCycle", repeatCycle)
            put("notes", notes)
            put("status", status)
        }
        array.put(billObj)

        prefs.edit().putString("bills_json", array.toString()).apply()
    }
}