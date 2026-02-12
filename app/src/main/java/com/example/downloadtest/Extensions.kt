package com.example.downloadtest

import android.database.Cursor

fun Cursor.getIntOrNull(columnName: String): Int? {
    val index = getColumnIndex(columnName)
    return if (index != -1) getInt(index) else null
}
