package com.example.billbuddy.database

data class BillModelClass(
    val id: Int,
    val provider: String,
    val category: String,
    val amount: String,
    val dueDate: String,
    val repeatCycle: String,
    val notes: String,
    val status: String = "Unpaid",
    val paidDate: String = ""
)