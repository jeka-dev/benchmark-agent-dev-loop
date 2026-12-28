package com.example.notes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids always increase (AUTOINCREMENT), so they also give the order of creation. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    // The default is what the notes stored before version 2 of the database get.
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
)
