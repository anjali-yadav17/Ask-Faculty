package com.example.askfaculty.data.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.askfaculty.data.repository.FacultyDoubtRepository

class FacultyDoubtViewModelFactory(
    private val repository: FacultyDoubtRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FacultyDoubtViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FacultyDoubtViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}