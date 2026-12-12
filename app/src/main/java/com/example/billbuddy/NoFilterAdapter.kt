package com.example.billbuddy

import android.content.Context
import android.widget.ArrayAdapter
import android.widget.Filter

// Dropdown adapter that always lists every item, even after the screen is
// rotated and Android restores the selected text into the field.
class NoFilterAdapter(context: Context, private val items: List<String>) :
    ArrayAdapter<String>(context, android.R.layout.simple_dropdown_item_1line, items) {

    private val showAll = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults =
            FilterResults().apply { values = items; count = items.size }

        override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
            notifyDataSetChanged()
        }
    }

    override fun getFilter(): Filter = showAll
}