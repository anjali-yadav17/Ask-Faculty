package com.example.askfaculty.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.askfaculty.ui.screens.FacultyDoubt

@Database(
    entities = [FacultyDoubt::class],
    version = 1,
    exportSchema = false
)
abstract class AskFacultyDatabase : RoomDatabase() {

    abstract fun facultyDoubtDao(): FacultyDoubtDao
}