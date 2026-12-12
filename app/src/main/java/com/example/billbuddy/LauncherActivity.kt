package com.example.billbuddy

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.billbuddy.database.DatabaseHandler

// Has no screen of its own. It only decides which screen to open first.
class LauncherActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
        val loggedIn = !prefs.getString("session_email", null).isNullOrEmpty()

        val target = when {
            loggedIn -> DashboardActivity::class.java
            DatabaseHandler(this).hasUsers() -> LoginActivity::class.java
            else -> SignUpActivity::class.java
        }

        startActivity(Intent(this, target))
        finish()
    }
}