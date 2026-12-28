package com.example.notes

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A note. The ids are never reused, so that they give the order of creation. */
@Entity(tableName = "notes")
data class Note(
    val text: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)
