package com.example.askfaculty.ui.screens

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "faculty_doubts")
data class FacultyDoubt(
    val student: String,
    val subject: String,
    val question: String,
    val time: String,
    val status: String,
    val response: String = "",
    val attachmentUri: String? = null,
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L
)