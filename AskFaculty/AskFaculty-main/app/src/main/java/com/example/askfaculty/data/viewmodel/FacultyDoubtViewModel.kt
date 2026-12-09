package com.example.askfaculty.data.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.askfaculty.data.repository.FacultyDoubtRepository
import com.example.askfaculty.data.remote.RemoteFacultyDoubt
import com.example.askfaculty.ui.screens.FacultyDoubt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FacultyDoubtViewModel(
    private val repository: FacultyDoubtRepository
) : ViewModel() {

    val doubts = repository.allDoubts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _cloudDoubts = MutableStateFlow<List<RemoteFacultyDoubt>>(emptyList())
    val cloudDoubts = _cloudDoubts.asStateFlow()

    private val _isCloudLoading = MutableStateFlow(false)
    val isCloudLoading = _isCloudLoading.asStateFlow()

    private val _cloudError = MutableStateFlow("")
    val cloudError = _cloudError.asStateFlow()

    private var cloudDoubtsJob: Job? = null

    fun observeCloudDoubts() {
        cloudDoubtsJob?.cancel()
        _cloudDoubts.value = emptyList()

        cloudDoubtsJob = viewModelScope.launch {
            _isCloudLoading.value = true
            _cloudError.value = ""

            try {
                repository.observeCloudDoubts().collect { doubts ->
                    _cloudDoubts.value = doubts
                    _cloudError.value = ""
                    _isCloudLoading.value = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _cloudError.value =
                    e.message ?: "Unable to receive realtime updates."
                _isCloudLoading.value = false
            }
        }
    }

    fun stopObservingCloudDoubts() {
        cloudDoubtsJob?.cancel()
        cloudDoubtsJob = null
        _cloudDoubts.value = emptyList()
    }

    suspend fun fetchCloudDoubt(id: Long): RemoteFacultyDoubt? =
        repository.fetchCloudDoubt(id)

    fun fetchCloudDoubts() {
        viewModelScope.launch {
            _isCloudLoading.value = true
            _cloudError.value = ""

            try {
                _cloudDoubts.value = repository.fetchCloudDoubts()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _cloudError.value = e.message ?: "Unable to fetch cloud doubts."
            } finally {
                _isCloudLoading.value = false
            }
        }
    }

    fun insertDoubt(doubt: FacultyDoubt) {
        viewModelScope.launch {
            repository.insertDoubt(doubt)
        }
    }

    fun updateDoubt(doubt: FacultyDoubt) {
        viewModelScope.launch {
            repository.updateDoubt(doubt)
        }
    }

    fun deleteDoubt(doubt: FacultyDoubt) {
        viewModelScope.launch {
            repository.deleteDoubt(doubt)
        }
    }

    fun submitDoubtToCloud(
        facultyId: String,
        subject: String,
        question: String,
        attachmentUrl: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.submitDoubtToCloud(
                    facultyId = facultyId,
                    subject = subject,
                    question = question,
                    attachmentUrl = attachmentUrl
                )
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Unable to submit doubt.")
            }
        }
    }

    fun updateCloudDoubt(
        id: Long,
        status: String,
        response: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.updateCloudDoubt(id, status, response)
                fetchCloudDoubts()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Unable to update cloud doubt.")
            }
        }
    }

    fun uploadAttachment(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val filePath = repository.uploadAttachment(context, uri, onProgress)
                onSuccess(filePath)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Unable to upload attachment.")
            }
        }
    }

    fun getAttachmentSignedUrl(
        path: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val url = repository.getAttachmentSignedUrl(path)
                onSuccess(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Unable to open attachment.")
            }
        }
    }
}
