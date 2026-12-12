package com.example.billbuddy.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHandler(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext: Context = context.applicationContext

    companion object {
        private const val DATABASE_VERSION = 5
        private const val DATABASE_NAME = "BillBuddyDatabase"

        // Bills table
        private const val TABLE_BILLS = "BillsTable"
        private const val KEY_ID = "_id"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_CATEGORY = "category"
        private const val KEY_AMOUNT = "amount"
        private const val KEY_DUE_DATE = "due_date"
        private const val KEY_REPEAT_CYCLE = "repeat_cycle"
        private const val KEY_NOTES = "notes"
        private const val KEY_STATUS = "status"
        private const val KEY_PAID_DATE = "paid_date"
        private const val KEY_OWNER = "owner_email"

        // Users table
        private const val TABLE_USERS = "UsersTable"
        private const val KEY_USER_ID = "_id"
        private const val KEY_USER_NAME = "name"
        private const val KEY_USER_EMAIL = "email"
        private const val KEY_USER_PASSWORD = "password"
        private const val KEY_USER_QUESTION = "security_question"
        private const val KEY_USER_ANSWER = "security_answer"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        val createBillsTable = (
                "CREATE TABLE " + TABLE_BILLS + "("
                        + KEY_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + KEY_PROVIDER + " TEXT,"
                        + KEY_CATEGORY + " TEXT,"
                        + KEY_AMOUNT + " TEXT,"
                        + KEY_DUE_DATE + " TEXT,"
                        + KEY_REPEAT_CYCLE + " TEXT,"
                        + KEY_NOTES + " TEXT,"
                        + KEY_STATUS + " TEXT,"
                        + KEY_PAID_DATE + " TEXT,"
                        + KEY_OWNER + " TEXT" + ")"
                )

        val createUsersTable = (
                "CREATE TABLE " + TABLE_USERS + "("
                        + KEY_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + KEY_USER_NAME + " TEXT,"
                        + KEY_USER_EMAIL + " TEXT UNIQUE,"
                        + KEY_USER_PASSWORD + " TEXT,"
                        + KEY_USER_QUESTION + " TEXT,"
                        + KEY_USER_ANSWER + " TEXT" + ")"
                )

        db?.execSQL(createBillsTable)
        db?.execSQL(createUsersTable)
    }

    // Upgrades keep existing users and bills. Add new steps here for later versions.
    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            db?.execSQL("ALTER TABLE $TABLE_BILLS ADD COLUMN $KEY_PAID_DATE TEXT")
        }
        if (oldVersion < 4) {
            db?.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $KEY_USER_QUESTION TEXT")
            db?.execSQL("ALTER TABLE $TABLE_USERS ADD COLUMN $KEY_USER_ANSWER TEXT")
        }
        if (oldVersion < 5) {
            db?.execSQL("ALTER TABLE $TABLE_BILLS ADD COLUMN $KEY_OWNER TEXT")
            // Bills made before bills had owners go to the first account on this phone.
            db?.execSQL(
                "UPDATE $TABLE_BILLS SET $KEY_OWNER = " +
                        "(SELECT $KEY_USER_EMAIL FROM $TABLE_USERS ORDER BY $KEY_USER_ID LIMIT 1) " +
                        "WHERE $KEY_OWNER IS NULL"
            )
        }
    }

    // Email of the logged-in person. Every bill read or write is limited to this account.
    private fun currentUser(): String =
        appContext.getSharedPreferences("BillBuddyLoginPrefs", Context.MODE_PRIVATE)
            .getString("session_email", "").orEmpty()

    private fun cursorToBill(c: Cursor): BillModelClass = BillModelClass(
        id = c.getInt(c.getColumnIndexOrThrow(KEY_ID)),
        provider = c.getString(c.getColumnIndexOrThrow(KEY_PROVIDER)) ?: "",
        category = c.getString(c.getColumnIndexOrThrow(KEY_CATEGORY)) ?: "",
        amount = c.getString(c.getColumnIndexOrThrow(KEY_AMOUNT)) ?: "",
        dueDate = c.getString(c.getColumnIndexOrThrow(KEY_DUE_DATE)) ?: "",
        repeatCycle = c.getString(c.getColumnIndexOrThrow(KEY_REPEAT_CYCLE)) ?: "",
        notes = c.getString(c.getColumnIndexOrThrow(KEY_NOTES)) ?: "",
        status = c.getString(c.getColumnIndexOrThrow(KEY_STATUS)) ?: "Unpaid",
        paidDate = c.getString(c.getColumnIndexOrThrow(KEY_PAID_DATE)) ?: ""
    )

    private fun normalizeAnswer(answer: String): String = answer.trim().lowercase()

    // ---------- Bills (only the logged-in account's bills) ----------

    fun addBill(bill: BillModelClass): Long {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply {
            put(KEY_PROVIDER, bill.provider)
            put(KEY_CATEGORY, bill.category)
            put(KEY_AMOUNT, bill.amount)
            put(KEY_DUE_DATE, bill.dueDate)
            put(KEY_REPEAT_CYCLE, bill.repeatCycle)
            put(KEY_NOTES, bill.notes)
            put(KEY_STATUS, bill.status)
            put(KEY_PAID_DATE, bill.paidDate)
            put(KEY_OWNER, currentUser())
        }
        return db.insert(TABLE_BILLS, null, contentValues)
    }

    fun viewBills(): ArrayList<BillModelClass> {
        val bills = ArrayList<BillModelClass>()
        val db = this.readableDatabase
        db.rawQuery(
            "SELECT * FROM $TABLE_BILLS WHERE $KEY_OWNER = ?",
            arrayOf(currentUser())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                bills.add(cursorToBill(cursor))
            }
        }
        return bills
    }

    fun getBill(id: Int): BillModelClass? {
        val db = this.readableDatabase
        var bill: BillModelClass? = null
        db.rawQuery(
            "SELECT * FROM $TABLE_BILLS WHERE $KEY_ID = ? AND $KEY_OWNER = ?",
            arrayOf(id.toString(), currentUser())
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                bill = cursorToBill(cursor)
            }
        }
        return bill
    }

    fun markBillPaid(id: Int, paidDateIso: String): Int {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply {
            put(KEY_STATUS, "Paid")
            put(KEY_PAID_DATE, paidDateIso)
        }
        return db.update(
            TABLE_BILLS,
            contentValues,
            "$KEY_ID = ? AND $KEY_OWNER = ?",
            arrayOf(id.toString(), currentUser())
        )
    }

    fun markPaidAndRoll(bill: BillModelClass, paidDateIso: String): Boolean {
        val db = this.writableDatabase
        db.beginTransaction()
        try {
            val updated = db.update(
                TABLE_BILLS,
                ContentValues().apply {
                    put(KEY_STATUS, "Paid")
                    put(KEY_PAID_DATE, paidDateIso)
                },
                "$KEY_ID = ? AND $KEY_OWNER = ?",
                arrayOf(bill.id.toString(), currentUser())
            )
            if (updated == 0) return false
            BillUtils.nextDueIso(bill.dueDate, bill.repeatCycle)?.let { next ->
                db.insert(
                    TABLE_BILLS,
                    null,
                    ContentValues().apply {
                        put(KEY_PROVIDER, bill.provider)
                        put(KEY_CATEGORY, bill.category)
                        put(KEY_AMOUNT, bill.amount)
                        put(KEY_DUE_DATE, next)
                        put(KEY_REPEAT_CYCLE, bill.repeatCycle)
                        put(KEY_NOTES, bill.notes)
                        put(KEY_STATUS, "Unpaid")
                        put(KEY_PAID_DATE, "")
                        put(KEY_OWNER, currentUser())
                    }
                )
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun updateBill(bill: BillModelClass): Int {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply {
            put(KEY_PROVIDER, bill.provider)
            put(KEY_CATEGORY, bill.category)
            put(KEY_AMOUNT, bill.amount)
            put(KEY_DUE_DATE, bill.dueDate)
            put(KEY_REPEAT_CYCLE, bill.repeatCycle)
            put(KEY_NOTES, bill.notes)
            put(KEY_STATUS, bill.status)
            put(KEY_PAID_DATE, bill.paidDate)
        }
        return db.update(
            TABLE_BILLS,
            contentValues,
            "$KEY_ID = ? AND $KEY_OWNER = ?",
            arrayOf(bill.id.toString(), currentUser())
        )
    }

    fun updateBillAmount(id: Int, newAmount: String): Int {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply { put(KEY_AMOUNT, newAmount) }
        return db.update(
            TABLE_BILLS,
            contentValues,
            "$KEY_ID = ? AND $KEY_OWNER = ?",
            arrayOf(id.toString(), currentUser())
        )
    }

    fun deleteBill(id: Int): Int {
        val db = this.writableDatabase
        return db.delete(
            TABLE_BILLS,
            "$KEY_ID = ? AND $KEY_OWNER = ?",
            arrayOf(id.toString(), currentUser())
        )
    }

    // ---------- Users ----------

    fun registerUser(
        name: String,
        email: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String
    ): Long {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply {
            put(KEY_USER_NAME, name)
            put(KEY_USER_EMAIL, email)
            put(KEY_USER_PASSWORD, PasswordHasher.hash(password))
            put(KEY_USER_QUESTION, securityQuestion)
            put(KEY_USER_ANSWER, PasswordHasher.hash(normalizeAnswer(securityAnswer)))
        }
        return db.insert(TABLE_USERS, null, contentValues)
    }

    fun hasUsers(): Boolean {
        val db = this.readableDatabase
        var exists = false
        db.rawQuery("SELECT COUNT(*) FROM $TABLE_USERS", null).use { cursor ->
            if (cursor.moveToFirst()) exists = cursor.getInt(0) > 0
        }
        return exists
    }

    fun checkUserCredentials(email: String, password: String): Boolean {
        val db = this.readableDatabase
        var isValid = false
        db.rawQuery(
            "SELECT $KEY_USER_PASSWORD FROM $TABLE_USERS WHERE $KEY_USER_EMAIL = ?",
            arrayOf(email)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                isValid = PasswordHasher.verify(password, cursor.getString(0) ?: "")
            }
        }
        return isValid
    }

    fun getUserName(email: String): String? {
        val db = this.readableDatabase
        var name: String? = null
        db.rawQuery(
            "SELECT $KEY_USER_NAME FROM $TABLE_USERS WHERE $KEY_USER_EMAIL = ?",
            arrayOf(email)
        ).use { cursor ->
            if (cursor.moveToFirst()) name = cursor.getString(0)
        }
        return name
    }

    // Null when the account doesn't exist or was created before security questions existed.
    fun getSecurityQuestion(email: String): String? {
        val db = this.readableDatabase
        var question: String? = null
        db.rawQuery(
            "SELECT $KEY_USER_QUESTION FROM $TABLE_USERS WHERE $KEY_USER_EMAIL = ?",
            arrayOf(email)
        ).use { cursor ->
            if (cursor.moveToFirst()) question = cursor.getString(0)
        }
        return question
    }

    fun checkSecurityAnswer(email: String, answer: String): Boolean {
        val db = this.readableDatabase
        var ok = false
        db.rawQuery(
            "SELECT $KEY_USER_ANSWER FROM $TABLE_USERS WHERE $KEY_USER_EMAIL = ?",
            arrayOf(email)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val stored = cursor.getString(0) ?: ""
                ok = stored.isNotEmpty() &&
                        PasswordHasher.verify(normalizeAnswer(answer), stored)
            }
        }
        return ok
    }

    fun updateUserName(email: String, newName: String): Int {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply { put(KEY_USER_NAME, newName) }
        return db.update(TABLE_USERS, contentValues, "$KEY_USER_EMAIL = ?", arrayOf(email))
    }

    fun updateUserPassword(email: String, newPassword: String): Int {
        val db = this.writableDatabase
        val contentValues = ContentValues().apply {
            put(KEY_USER_PASSWORD, PasswordHasher.hash(newPassword))
        }
        return db.update(TABLE_USERS, contentValues, "$KEY_USER_EMAIL = ?", arrayOf(email))
    }
}