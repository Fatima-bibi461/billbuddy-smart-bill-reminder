package com.example.billbuddy

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import com.example.billbuddy.database.BillModelClass
import com.example.billbuddy.database.BillUtils

object ShareHelper {

    fun summary(bill: BillModelClass): String =
        "${bill.provider} (${bill.amount}) due on ${BillUtils.displayDate(bill.dueDate)}" +
            if (bill.notes.isBlank()) "" else "\n${bill.notes}"

    fun sendSms(context: Context, bill: BillModelClass) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "smsto:".toUri()
            putExtra("sms_body", summary(bill))
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, context.getString(R.string.send_sms_alert), Toast.LENGTH_SHORT).show()
        }
    }

    fun sendEmail(context: Context, bill: BillModelClass) {
        val subject = "BillBuddy: ${bill.provider}"
        val body = summary(bill)
        val mailto = Intent(Intent.ACTION_SENDTO).apply {
            data = "mailto:".toUri()
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(mailto)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_EMAIL, arrayOf(""))
            }
            try {
                context.startActivity(Intent.createChooser(fallback, context.getString(R.string.email_receipt)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shareChooser(context: Context, bill: BillModelClass) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "BillBuddy: ${bill.provider}")
            putExtra(Intent.EXTRA_TEXT, summary(bill))
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_bill)))
    }
}
