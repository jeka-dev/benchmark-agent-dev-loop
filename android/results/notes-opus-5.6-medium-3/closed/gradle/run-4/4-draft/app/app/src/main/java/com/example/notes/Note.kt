package com.example.notes

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids always increase, so they also give the order in which the notes were added. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    /** Added in version 2 of the database: the notes of version 1 are not pinned. */
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
)
