package com.example.notes

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Ids are never reused and always grow, so they also give the order of creation. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
)
