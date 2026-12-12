package com.example.billbuddy

import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.example.billbuddy.database.BillModelClass
import com.example.billbuddy.database.BillUtils
import com.example.billbuddy.database.DatabaseHandler
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.IOException
import java.util.Calendar

class AddBillActivity : AppCompatActivity() {

    // Kept as yyyy-MM-dd so bills can be sorted and compared by date.
    private var selectedDueIso = ""

    // Where the camera app writes the bill photo.
    private var photoUri: Uri? = null

    private val takePhoto =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            if (saved) photoUri?.let { runOcr(it) }
        }

    private val pickPhoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { runOcr(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_bill)

        // Restore what the screen rotation would otherwise wipe.
        selectedDueIso = savedInstanceState?.getString("due_iso").orEmpty()
        photoUri = savedInstanceState?.getString("photo_uri")?.let { Uri.parse(it) }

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
        val cbMarkPaid = findViewById<CheckBox>(R.id.cbMarkPaid)

        val editingId = intent.getIntExtra("bill_id", -1)
        val dbHandler = DatabaseHandler(this)
        val existing = if (editingId != -1) dbHandler.getBill(editingId) else null

        if (existing != null) {
            findViewById<TextView>(R.id.tvAddBillTitle).text = getString(R.string.edit_bill)
            findViewById<TextView>(R.id.tvAddBillSubtitle).text = "Update details or mark this bill as paid."
            btnSaveBill.text = "Save Changes"
            etProvider.setText(existing.provider)
            actvCategory.setText(existing.category, false)
            etAmount.setText(BillUtils.parseAmount(existing.amount).let { v ->
                if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
            })
            selectedDueIso = existing.dueDate
            etDueDate.setText(BillUtils.displayDate(existing.dueDate))
            actvRepeatCycle.setText(existing.repeatCycle, false)
            etNotes.setText(existing.notes)
            cbMarkPaid.isChecked = existing.status == "Paid"
        }

        val categories = listOf("Electricity", "Gas", "Internet", "Water", "Phone", "Other")
        actvCategory.setAdapter(NoFilterAdapter(this, categories))

        val repeatCycles = listOf("One-time", "Weekly", "Monthly", "Quarterly", "Yearly")
        actvRepeatCycle.setAdapter(NoFilterAdapter(this, repeatCycles))

        fun openDatePicker() {
            val cal = Calendar.getInstance()
            BillUtils.parseDate(selectedDueIso)?.let { cal.time = it }
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    val chosen = Calendar.getInstance().apply { set(year, month, day, 0, 0, 0) }
                    selectedDueIso = BillUtils.toIso(chosen.time)
                    etDueDate.setText(BillUtils.displayDate(selectedDueIso))
                    tilDueDate.error = null
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        etDueDate.hint = "Pick a date"
        etDueDate.inputType = InputType.TYPE_NULL
        etDueDate.isFocusable = false
        etDueDate.setOnClickListener { openDatePicker() }
        tilDueDate.setEndIconOnClickListener { openDatePicker() }
        btnScanBill.setOnClickListener { showScanOptions() }

// Dashboard ke "Scan Bill" se aaye hon to menu apne aap khul jaye
        if (savedInstanceState == null && intent.getBooleanExtra("auto_scan", false)) {
            showScanOptions()
        }

        btnCancelBill.setOnClickListener { finish() }

        btnScanBill.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Scan your bill")
                .setItems(arrayOf("Take photo", "Choose from gallery")) { _, which ->
                    if (which == 0) startCamera() else {
                        pickPhoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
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
            val repeatCycle = actvRepeatCycle.text?.toString()?.trim().orEmpty().ifEmpty { "Monthly" }
            val notes = etNotes.text?.toString()?.trim().orEmpty()

            if (provider.isEmpty()) {
                tilProvider.error = "Provider name is required"
                return@setOnClickListener
            }
            if (category.isEmpty()) {
                tilCategory.error = "Please select a category"
                return@setOnClickListener
            }

            val amountValue = amountRaw.replace(",", "").toDoubleOrNull()
            if (amountRaw.isEmpty()) {
                tilAmount.error = "Amount is required"
                return@setOnClickListener
            }
            if (amountValue == null || amountValue <= 0.0) {
                tilAmount.error = "Enter a valid amount"
                return@setOnClickListener
            }

            if (selectedDueIso.isEmpty()) {
                tilDueDate.error = "Pick a due date"
                return@setOnClickListener
            }

            // Stops a fast double tap from saving the same bill twice.
            btnSaveBill.isEnabled = false

            val markPaid = cbMarkPaid.isChecked
            val bill = BillModelClass(
                id = existing?.id ?: 0,
                provider = provider,
                category = category,
                amount = BillUtils.formatAmount(amountValue),
                dueDate = selectedDueIso,
                repeatCycle = repeatCycle,
                notes = notes,
                status = if (markPaid) "Paid" else "Unpaid",
                paidDate = if (markPaid) {
                    existing?.paidDate?.ifBlank { BillUtils.todayIso() } ?: BillUtils.todayIso()
                } else {
                    ""
                }
            )

            val ok = if (existing != null) {
                if (markPaid && existing.status != "Paid") {
                    dbHandler.updateBill(bill.copy(status = "Unpaid", paidDate = ""))
                    dbHandler.markPaidAndRoll(bill.copy(status = "Unpaid"), BillUtils.todayIso())
                } else {
                    dbHandler.updateBill(bill) > 0
                }
            } else {
                dbHandler.addBill(bill) > -1
            }

            if (ok) {
                Toast.makeText(this, "$provider bill saved", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                btnSaveBill.isEnabled = true
                Toast.makeText(this, "Could not save bill", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("due_iso", selectedDueIso)
        outState.putString("photo_uri", photoUri?.toString())
    }

    private fun startCamera() {
        try {
            val dir = File(cacheDir, "images").apply { mkdirs() }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", File(dir, "scan.jpg"))
            photoUri = uri
            takePhoto.launch(uri)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show()
        } catch (e: IllegalArgumentException) {
            Toast.makeText(this, "Camera setup is incomplete (check file_paths.xml)", Toast.LENGTH_LONG).show()
        }
    }

    private fun showScanOptions() {
        AlertDialog.Builder(this)
            .setTitle("Scan your bill")
            .setItems(arrayOf("Take photo", "Choose from gallery")) { _, which ->
                if (which == 0) startCamera() else {
                    pickPhoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }



    private fun runOcr(uri: Uri) {
        val image = try {
            InputImage.fromFilePath(this, uri)
        } catch (e: IOException) {
            Toast.makeText(this, "Couldn't open the image", Toast.LENGTH_SHORT).show()
            return
        }

        Toast.makeText(this, "Reading bill...", Toast.LENGTH_SHORT).show()

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { result -> fillFromScan(result.text) }
            .addOnFailureListener {
                Toast.makeText(this, "Couldn't read the bill. Enter details manually.", Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener { recognizer.close() }
    }

    // Best-effort guesses. Anything not found is left empty for the person to fill in.
    private fun fillFromScan(text: String) {
        var found = 0

        BillUtils.findProvider(text)?.let { provider ->
            findViewById<TextInputEditText>(R.id.etProviderName).setText(provider)
            BillUtils.categoryFor(provider)?.let { category ->
                findViewById<AutoCompleteTextView>(R.id.actvCategory).setText(category, false)
            }
            found++
        }
        BillUtils.findReference(text)?.let {
            findViewById<TextInputEditText>(R.id.etNotes).setText("Ref: $it")
            found++
        }
        BillUtils.findAmount(text)?.let {
            val shown = if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            findViewById<TextInputEditText>(R.id.etAmount).setText(shown)
            found++
        }
        BillUtils.findDueDateIso(text)?.let {
            selectedDueIso = it
            findViewById<TextInputEditText>(R.id.etDueDate).setText(BillUtils.displayDate(it))
            findViewById<TextInputLayout>(R.id.tilDueDate).error = null
            found++
        }

        val message = if (found == 0) {
            "Nothing recognised. Please enter the details manually."
        } else {
            "Please check the scanned details before saving."
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}