package com.example.askfaculty.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.askfaculty.ui.screens.FacultyDoubt
import kotlinx.coroutines.flow.Flow

@Dao
interface FacultyDoubtDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoubt(doubt: FacultyDoubt)

    @Update
    suspend fun updateDoubt(doubt: FacultyDoubt)

    @Delete
    suspend fun deleteDoubt(doubt: FacultyDoubt)

    @Query("SELECT * FROM faculty_doubts ORDER BY id DESC")
    fun getAllDoubts(): Flow<List<FacultyDoubt>>

    @Query("SELECT * FROM faculty_doubts WHERE id = :doubtId")
    suspend fun getDoubtById(doubtId: Long): FacultyDoubt?

    @Query("DELETE FROM faculty_doubts")
    suspend fun deleteAllDoubts()
}