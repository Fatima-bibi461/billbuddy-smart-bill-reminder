package com.example.billbuddy

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.billbuddy.database.DatabaseHandler
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class LoginActivity : AppCompatActivity() {

    private lateinit var dbHandler: DatabaseHandler
    private var failedResetAttempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val sharedPref = getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
        dbHandler = DatabaseHandler(this)

        val tilEmail = findViewById<TextInputLayout>(R.id.tilEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilPassword)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)
        val tvSavedInfo = findViewById<TextView>(R.id.tvSavedInfo)
        val tvGoToSignUp = findViewById<TextView>(R.id.tvGoToSignUp)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnShow = findViewById<Button>(R.id.btnShow)
        val btnClear = findViewById<Button>(R.id.btnClear)



        tvGoToSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
            finish()
        }

        tvForgotPassword.setOnClickListener {
            tilEmail.error = null
            tilPassword.error = null

            val email = etEmail.text?.toString()?.trim()?.lowercase().orEmpty()

            if (email.isEmpty()) {
                tilEmail.error = "Enter your email first"
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilEmail.error = "Enter a valid email address"
                return@setOnClickListener
            }

            val question = dbHandler.getSecurityQuestion(email)
            if (question.isNullOrEmpty()) {
                // Same message whether the email is unknown or has no question set.
                Toast.makeText(
                    this,
                    "Password reset isn't available for this account",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }

            showResetDialog(email, question) {
                etEmail.setText(email)
                etPassword.setText("")
                tvSavedInfo.visibility = View.VISIBLE
                tvSavedInfo.text = "Password updated for $email. You can log in now."
            }
        }

        btnLogin.setOnClickListener {
            tilEmail.error = null
            tilPassword.error = null

            val email = etEmail.text?.toString()?.trim()?.lowercase().orEmpty()
            val password = etPassword.text?.toString().orEmpty()

            if (email.isEmpty()) {
                tilEmail.error = "Email is required"
                Toast.makeText(this, "Please enter email", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilEmail.error = "Enter a valid email address"
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                tilPassword.error = "Password is required"
                Toast.makeText(this, "Please enter password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val isValidUser = dbHandler.checkUserCredentials(email, password)
            if (!isValidUser) {
                tilPassword.error = "Invalid email or password"
                Toast.makeText(this, "Invalid email or password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val name = dbHandler.getUserName(email) ?: "User"
            sharedPref.edit()
                .putString("email", email)
                .putString("session_email", email)
                .putString("user_name", name)
                .apply()

            Toast.makeText(this, "Welcome, $name", Toast.LENGTH_SHORT).show()

            val intent = Intent(this, DashboardActivity::class.java).apply {
                putExtra("user_email", email)
            }
            startActivity(intent)
            finish()
        }

        btnShow.setOnClickListener {
            val savedEmail = sharedPref.getString("email", "Not saved")

            tvSavedInfo.visibility = View.VISIBLE
            tvSavedInfo.text = "Saved Email: $savedEmail"
            Toast.makeText(this, "Email: $savedEmail", Toast.LENGTH_SHORT).show()
        }

        btnClear.setOnClickListener {
            sharedPref.edit().clear().apply()

            etEmail.setText("")
            etPassword.setText("")
            tilEmail.error = null
            tilPassword.error = null
            tvSavedInfo.text = ""
            tvSavedInfo.visibility = View.GONE

            Toast.makeText(this, "Session data cleared", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showResetDialog(email: String, question: String, onSuccess: () -> Unit) {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }

        val tvQuestion = TextView(this).apply {
            text = question
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        val etAnswer = EditText(this).apply {
            hint = "Your answer"
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val etNewPassword = EditText(this).apply {
            hint = "New password (min 8 chars)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etConfirm = EditText(this).apply {
            hint = "Confirm new password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        container.addView(tvQuestion)
        container.addView(etAnswer)
        container.addView(etNewPassword)
        container.addView(etConfirm)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setView(container)
            .setPositiveButton("Update", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            // Set here so a mistake keeps the dialog open instead of closing it.
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (failedResetAttempts >= 3) {
                    Toast.makeText(
                        this,
                        "Too many wrong answers. Close and reopen the app to try again.",
                        Toast.LENGTH_LONG
                    ).show()
                    dialog.dismiss()
                    return@setOnClickListener
                }

                val answer = etAnswer.text?.toString().orEmpty()
                val newPassword = etNewPassword.text?.toString().orEmpty()
                val confirm = etConfirm.text?.toString().orEmpty()

                if (answer.isBlank()) {
                    etAnswer.error = "Enter your answer"
                    return@setOnClickListener
                }
                if (newPassword.length < 8) {
                    etNewPassword.error = "At least 8 characters"
                    return@setOnClickListener
                }
                if (newPassword != confirm) {
                    etConfirm.error = "Passwords do not match"
                    return@setOnClickListener
                }

                if (!dbHandler.checkSecurityAnswer(email, answer)) {
                    failedResetAttempts++
                    etAnswer.error = "That answer doesn't match"
                    return@setOnClickListener
                }

                dbHandler.updateUserPassword(email, newPassword)
                failedResetAttempts = 0
                Toast.makeText(this, "Password updated successfully", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                onSuccess()
            }
        }

        dialog.show()
    }
}