package com.example.billbuddy

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.billbuddy.database.BillUtils
import com.example.billbuddy.database.DatabaseHandler

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    companion object {
        const val CHANNEL_ID = "due_bill_reminders"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Due Bill Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Alerts for upcoming and overdue utility bills" }
                context.getSystemService(NotificationManager::class.java)
                    .createNotificationChannel(channel)
            }
        }
    }

    @SuppressLint("MissingPermission") // permission is checked below
    override fun doWork(): Result {
        val ctx = applicationContext
        val prefs = ctx.getSharedPreferences("BillBuddyProfilePrefs", Context.MODE_PRIVATE)

        if (!prefs.getBoolean("rem_enable", true)) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val want3Days = prefs.getBoolean("rem_3days", true)
        val want1Day = prefs.getBoolean("rem_1day", true)

        // Returns nothing when logged out, because bills are filtered by the saved session email.
        DatabaseHandler(ctx).viewBills().filter { it.status != "Paid" }.forEach { bill ->
            val whenText = when (BillUtils.daysUntil(bill.dueDate)) {
                3 -> if (want3Days) "due in 3 days" else null
                1 -> if (want1Day) "due tomorrow" else null
                0 -> "due today"
                else -> null
            } ?: return@forEach

            val tapIntent = PendingIntent.getActivity(
                ctx,
                bill.id,
                Intent(ctx, BillDetailsActivity::class.java).putExtra("bill_id", bill.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("${bill.provider} is $whenText")
                .setContentText("${bill.amount} · ${BillUtils.displayDate(bill.dueDate)}")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(tapIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(ctx).notify(bill.id, notification)
        }
        return Result.success()
    }
}