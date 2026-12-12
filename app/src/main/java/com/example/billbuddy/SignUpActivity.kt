package com.example.billbuddy

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.billbuddy.database.DatabaseHandler
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class SignUpActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        val dbHandler = DatabaseHandler(this)

        val tilName = findViewById<TextInputLayout>(R.id.tilName)
        val tilEmail = findViewById<TextInputLayout>(R.id.tilSignUpEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilSignUpPassword)
        val tilConfirmPassword = findViewById<TextInputLayout>(R.id.tilConfirmPassword)
        val tilQuestion = findViewById<TextInputLayout>(R.id.tilSecurityQuestion)
        val tilAnswer = findViewById<TextInputLayout>(R.id.tilSecurityAnswer)

        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etEmail = findViewById<TextInputEditText>(R.id.etSignUpEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etSignUpPassword)
        val etConfirmPassword = findViewById<TextInputEditText>(R.id.etConfirmPassword)
        val actvQuestion = findViewById<AutoCompleteTextView>(R.id.actvSecurityQuestion)
        val etAnswer = findViewById<TextInputEditText>(R.id.etSecurityAnswer)

        val btnSignUp = findViewById<Button>(R.id.btnSignUp)
        val tvGoToLogin = findViewById<TextView>(R.id.tvGoToLogin)

        val questions = listOf(
            "What was the name of your first school?",
            "What was your first pet's name?",
            "In which city were you born?",
            "What is your favourite teacher's name?",
            "What was the name of your childhood best friend?"
        )
        actvQuestion.setAdapter(NoFilterAdapter(this, questions))

        // Link to the login screen. Set up first so nothing below can get in its way.
        tvGoToLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        btnSignUp.setOnClickListener {
            tilName.error = null
            tilEmail.error = null
            tilPassword.error = null
            tilConfirmPassword.error = null
            tilQuestion.error = null
            tilAnswer.error = null

            val name = etName.text?.toString()?.trim().orEmpty()
            val email = etEmail.text?.toString()?.trim()?.lowercase().orEmpty()
            val password = etPassword.text?.toString().orEmpty()
            val confirmPassword = etConfirmPassword.text?.toString().orEmpty()
            val question = actvQuestion.text?.toString()?.trim().orEmpty()
            val answer = etAnswer.text?.toString()?.trim().orEmpty()

            if (name.isEmpty()) {
                tilName.error = "Full name is required"
                return@setOnClickListener
            }

            if (email.isEmpty()) {
                tilEmail.error = "Email is required"
                return@setOnClickListener
            } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilEmail.error = "Enter a valid email address"
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                tilPassword.error = "Password is required"
                return@setOnClickListener
            } else if (password.length < 8) {
                tilPassword.error = "Password must be at least 8 characters"
                return@setOnClickListener
            }

            if (confirmPassword != password) {
                tilConfirmPassword.error = "Passwords do not match"
                return@setOnClickListener
            }

            if (question.isEmpty()) {
                tilQuestion.error = "Choose a security question"
                return@setOnClickListener
            }

            if (answer.length < 2) {
                tilAnswer.error = "Enter your answer"
                return@setOnClickListener
            }

            val rowId = dbHandler.registerUser(
                name = name,
                email = email,
                password = password,
                securityQuestion = question,
                securityAnswer = answer
            )
            if (rowId == -1L) {
                tilEmail.error = "An account with this email already exists"
                Toast.makeText(this, "Email already registered", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Toast.makeText(this, "Account created! Please log in.", Toast.LENGTH_SHORT).show()

            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}