package com.example.billbuddy

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.example.billbuddy.database.DatabaseHandler

class ProfileSettingsActivity : AppCompatActivity() {

    private val prefsName = "BillBuddyProfilePrefs"

    // Android 13+ needs the person's OK before reminders can show.
    private val askNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile_settings)

        val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val loginPrefs = getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
        val dbHandler = DatabaseHandler(this)

        val tvProfileName = findViewById<TextView>(R.id.tvProfileName)
        val tvProfileEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val tvAvatarInitial = findViewById<TextView>(R.id.tvAvatarInitial)

        val savedEmail = loginPrefs.getString("session_email", "").orEmpty()
        val savedName = loginPrefs.getString("user_name", "User").orEmpty()

        tvProfileName.text = savedName
        tvProfileEmail.text = savedEmail
        tvAvatarInitial.text = savedName.take(2).uppercase()

        findViewById<View>(R.id.btnEditProfile).setOnClickListener {
            val input = EditText(this).apply { setText(tvProfileName.text) }
            AlertDialog.Builder(this)
                .setTitle("Edit Display Name")
                .setView(input)
                .setPositiveButton("Save") { _, _ ->
                    val newName = input.text?.toString()?.trim().orEmpty()
                        .ifEmpty { tvProfileName.text.toString() }
                    dbHandler.updateUserName(savedEmail, newName)
                    loginPrefs.edit().putString("user_name", newName).apply()
                    tvProfileName.text = newName
                    tvAvatarInitial.text = newName.take(2).uppercase()
                    Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        val btnLight = findViewById<TextView>(R.id.btnThemeLight)
        val btnDark = findViewById<TextView>(R.id.btnThemeDark)
        val btnSystem = findViewById<TextView>(R.id.btnThemeSystem)

        fun selectThemePill(selected: String) {
            prefs.edit().putString("theme_mode", selected).apply()
            val map = mapOf("Light" to btnLight, "Dark" to btnDark, "System" to btnSystem)
            map.forEach { (label, tv) ->
                val active = label == selected
                tv.setBackgroundResource(
                    if (active) R.drawable.bg_filter_selected else R.drawable.bg_rounded_soft_blue
                )
                tv.setTextColor(getColor(if (active) R.color.white else R.color.navy_primary))
            }
        }

        selectThemePill(prefs.getString("theme_mode", "Light") ?: "Light")

        btnLight.setOnClickListener {
            selectThemePill("Light")
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        btnDark.setOnClickListener {
            selectThemePill("Dark")
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
        btnSystem.setOnClickListener {
            selectThemePill("System")
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }

        val cbEnable = findViewById<CheckBox>(R.id.cbEnableReminders)
        val cb3Days = findViewById<CheckBox>(R.id.cbRemind3Days)
        val cb1Day = findViewById<CheckBox>(R.id.cbRemind1Day)

        cbEnable.isChecked = prefs.getBoolean("rem_enable", true)
        cb3Days.isChecked = prefs.getBoolean("rem_3days", true)
        cb1Day.isChecked = prefs.getBoolean("rem_1day", true)

        cbEnable.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("rem_enable", checked).apply()
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Toast.makeText(
                this,
                "Bill reminders ${if (checked) "enabled" else "disabled"}",
                Toast.LENGTH_SHORT
            ).show()
        }
        cb3Days.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("rem_3days", checked).apply()
        }
        cb1Day.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("rem_1day", checked).apply()
        }

        findViewById<View>(R.id.rowPersonalInfo).setOnClickListener {
            Toast.makeText(this, "Signed in as $savedEmail", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.rowChangePassword).setOnClickListener {
            showChangePasswordDialog(savedEmail, dbHandler)
        }
        findViewById<View>(R.id.rowAboutBillBuddy).setOnClickListener {
            Toast.makeText(this, "BillBuddy v1.0 · Smart Utility Tracker", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.rowPrivacyPolicy).setOnClickListener {
            Toast.makeText(this, "All bill data is stored locally on device", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.rowLogout).setOnClickListener {
            loginPrefs.edit().clear().apply()
            Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }

        val ratingBar = findViewById<RatingBar>(R.id.ratingBarBillBuddy)
        val tvRatingStatus = findViewById<TextView>(R.id.tvRatingStatus)
        val savedRating = prefs.getFloat("app_rating", 4.5f)
        ratingBar.rating = savedRating
        tvRatingStatus.text = "Rated $savedRating / 5.0 stars"

        ratingBar.setOnRatingBarChangeListener { _, rating, fromUser ->
            if (fromUser) {
                prefs.edit().putFloat("app_rating", rating).apply()
                tvRatingStatus.text = "Thanks! You rated BillBuddy $rating / 5.0 stars"
                Toast.makeText(this, "Rating submitted: $rating ★", Toast.LENGTH_SHORT).show()
            }
        }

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

        findViewById<ImageView>(R.id.ivNavHistory).setColorFilter(inactiveColor)
        findViewById<TextView>(R.id.tvNavHistory).apply {
            setTextColor(inactiveColor)
            setTypeface(null, Typeface.NORMAL)
        }

        findViewById<ImageView>(R.id.ivNavProfile).setColorFilter(activeColor)
        findViewById<TextView>(R.id.tvNavProfile).apply {
            setTextColor(activeColor)
            setTypeface(null, Typeface.BOLD)
        }

        findViewById<View>(R.id.navDashboard).setOnClickListener {
            Nav.go(this, DashboardActivity::class.java)
        }
        findViewById<View>(R.id.navUpcoming).setOnClickListener {
            Nav.go(this, UpcomingBillsActivity::class.java)
        }
        findViewById<View>(R.id.navHistory).setOnClickListener {
            Nav.go(this, PaymentHistoryActivity::class.java)
        }
        findViewById<View>(R.id.navProfile).setOnClickListener {
            // Already on Profile & Settings
        }
        findViewById<View>(R.id.fabAddBill).setOnClickListener {
            startActivity(Intent(this, AddBillActivity::class.java))
        }
    }

    private fun showChangePasswordDialog(email: String, db: DatabaseHandler) {
        fun passwordField(label: String) = EditText(this).apply {
            hint = label
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val etOld = passwordField("Current password")
        val etNew = passwordField("New password (min 8 chars)")
        val etConfirm = passwordField("Confirm new password")

        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(etOld)
            addView(etNew)
            addView(etConfirm)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Change Password")
            .setView(box)
            .setPositiveButton("Update", null)   // set below so a mistake keeps the dialog open
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val oldPw = etOld.text.toString()
                val newPw = etNew.text.toString()
                val confirmPw = etConfirm.text.toString()

                when {
                    !db.checkUserCredentials(email, oldPw) -> etOld.error = "Current password is wrong"
                    newPw.length < 8 -> etNew.error = "At least 8 characters"
                    newPw == oldPw -> etNew.error = "Choose a different password"
                    newPw != confirmPw -> etConfirm.error = "Passwords do not match"
                    else -> {
                        db.updateUserPassword(email, newPw)
                        Toast.makeText(this, "Password updated", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }
}