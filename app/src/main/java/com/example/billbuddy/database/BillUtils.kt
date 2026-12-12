package com.example.billbuddy.database

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object BillUtils {

    // A bill counts as "Due Soon" when it is due within this many days.
    const val DUE_SOON_DAYS = 3

    private const val ISO = "yyyy-MM-dd"
    private val PARSE_FORMATS = listOf("yyyy-MM-dd", "d/M/yyyy", "d-M-yyyy")

    fun parseDate(raw: String): Date? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        for (pattern in PARSE_FORMATS) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val pos = ParsePosition(0)
            val date = fmt.parse(text, pos)
            if (date != null && pos.index == text.length) {
                val year = Calendar.getInstance().apply { time = date }.get(Calendar.YEAR)
                if (year in 2000..2100) return date
            }
        }
        return null
    }

    fun toIso(date: Date): String = SimpleDateFormat(ISO, Locale.US).format(date)

    fun todayIso(): String = toIso(Date())

    // "22 Nov 2026". Falls back to the raw text if it can't be read as a date.
    fun displayDate(raw: String): String {
        val date = parseDate(raw) ?: return raw
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
    }

    private fun midnight(date: Date): Calendar = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    // Whole days from today to the due date. Negative means overdue. Null if the date is unreadable.
    fun daysUntil(raw: String): Int? {
        val due = parseDate(raw) ?: return null
        val diff = midnight(due).timeInMillis - midnight(Date()).timeInMillis
        return (diff / 86400000.0).roundToInt()
    }

    // The status shown in the app. Only "Paid" is stored; the rest is worked out from the date.
    fun statusFor(bill: BillModelClass): String {
        if (bill.status == "Paid") return "Paid"
        val days = daysUntil(bill.dueDate) ?: return "Upcoming"
        return when {
            days < 0 -> "Overdue"
            days <= DUE_SOON_DAYS -> "Due Soon"
            else -> "Upcoming"
        }
    }

    fun dueLabel(raw: String): String {
        val days = daysUntil(raw) ?: return "Due date unknown"
        return when {
            days < -1 -> "${-days} days overdue"
            days == -1 -> "1 day overdue"
            days == 0 -> "Due today"
            days == 1 -> "Due tomorrow"
            else -> "Due in $days days"
        }
    }

    // Unpaid bills first, soonest due date first, paid bills at the bottom.
    fun dueSorted(bills: List<BillModelClass>): List<BillModelClass> =
        bills.sortedWith(
            compareBy<BillModelClass>(
                { it.status == "Paid" },
                { parseDate(it.dueDate)?.time ?: Long.MAX_VALUE }
            )
        )

    // Pulls the first number out of text like "Rs. 4,500" or "4500.50".
    fun parseAmount(raw: String): Double {
        val match = Regex("[0-9][0-9,]*(\\.[0-9]+)?").find(raw) ?: return 0.0
        return match.value.replace(",", "").toDoubleOrNull() ?: 0.0
    }

    fun formatAmount(value: Double): String =
        if (value % 1.0 == 0.0) String.format(Locale.US, "Rs. %,.0f", value)
        else String.format(Locale.US, "Rs. %,.2f", value)

    fun nextDueIso(dueIso: String, cycle: String): String? {
        val due = parseDate(dueIso) ?: return null
        val cal = Calendar.getInstance().apply { time = due }
        when (cycle) {
            "Weekly" -> cal.add(Calendar.DAY_OF_YEAR, 7)
            "Monthly" -> cal.add(Calendar.MONTH, 1)
            "Quarterly" -> cal.add(Calendar.MONTH, 3)
            "Yearly" -> cal.add(Calendar.YEAR, 1)
            else -> return null            // "One-time"
        }
        return toIso(cal.time)
    }



    private val AMOUNT_RX = Regex("""\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?""")
    private val DATE_RX = Regex("""(\d{1,2})[\s/\-.]+([A-Za-z]{3,9}|\d{1,2})[\s/\-.]+(\d{4}|\d{2})""")
    private val MONTHS = listOf("jan","feb","mar","apr","may","jun","jul","aug","sep","oct","nov","dec")
    private val PROVIDERS = listOf("IESCO","LESCO","FESCO","GEPCO","MEPCO","K-Electric","SNGPL","SSGC","PTCL","Nayatel","Jazz","Zong","WASA")

    fun findAmount(text: String): Double? {
        val lines = text.lines()
        val keys = listOf("within due date", "amount due", "total amount", "net payable", "total payable", "payable")
        for (key in keys) {
            val i = lines.indexOfFirst { it.contains(key, ignoreCase = true) }
            if (i < 0) continue
            for (line in listOfNotNull(lines[i], lines.getOrNull(i + 1))) {
                val v = AMOUNT_RX.findAll(line)
                    .mapNotNull { it.value.replace(",", "").toDoubleOrNull() }
                    .firstOrNull { it > 0 }
                if (v != null) return v
            }
        }
        return null
    }

    fun findDueDateIso(text: String): String? {
        val lines = text.lines()
        for (i in lines.indices.filter { lines[it].contains("due", ignoreCase = true) }) {
            for (line in listOfNotNull(lines[i], lines.getOrNull(i + 1))) {
                val m = DATE_RX.find(line) ?: continue
                val d = m.groupValues[1].toInt()
                val mon = m.groupValues[2].toIntOrNull() ?: (MONTHS.indexOf(m.groupValues[2].take(3).lowercase()) + 1)
                var y = m.groupValues[3].toInt(); if (y < 100) y += 2000
                if (mon !in 1..12 || d !in 1..31) continue
                try {
                    val cal = Calendar.getInstance().apply { isLenient = false; clear(); set(y, mon - 1, d) }
                    return toIso(cal.time)
                } catch (e: IllegalArgumentException) { /* e.g. 31 Nov, try next */ }
            }
        }
        return null
    }

    fun findProvider(text: String): String? = PROVIDERS.firstOrNull { text.contains(it, ignoreCase = true) }

    fun categoryFor(provider: String): String? = when {
        listOf("IESCO", "LESCO", "FESCO", "GEPCO", "MEPCO", "K-Electric")
            .any { provider.equals(it, ignoreCase = true) } -> "Electricity"
        listOf("SNGPL", "SSGC").any { provider.equals(it, ignoreCase = true) } -> "Gas"
        listOf("PTCL", "Nayatel").any { provider.equals(it, ignoreCase = true) } -> "Internet"
        provider.equals("WASA", ignoreCase = true) -> "Water"
        listOf("Jazz", "Zong").any { provider.equals(it, ignoreCase = true) } -> "Phone"
        else -> null
    }

    private val REF_RX = Regex(
        """(?:consumer|reference|account|customer)\s*(?:no|number|#|id)?\.?\s*[:\-]?\s*(\d[\d -]{6,20}\d)""",
        RegexOption.IGNORE_CASE
    )

    fun findReference(text: String): String? =
        REF_RX.find(text)?.groupValues?.get(1)?.trim()
}

