package com.example.notes

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The ids always increase, so they also give the order in which the notes were added. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    /** Since version 2 of the database; the default is for the notes stored before. */
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
)
