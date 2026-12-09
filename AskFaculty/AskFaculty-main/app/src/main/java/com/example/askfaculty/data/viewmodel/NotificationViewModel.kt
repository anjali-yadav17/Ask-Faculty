package com.example.askfaculty.data.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.askfaculty.data.remote.NotificationRepository
import com.example.askfaculty.data.remote.RemoteNotification
import com.example.askfaculty.data.validation.NotificationStateReducer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationViewModel(
    private val repository: NotificationRepository
) : ViewModel() {
    private val _notifications = MutableStateFlow<List<RemoteNotification>>(emptyList())
    val notifications = _notifications.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow("")
    val error = _error.asStateFlow()

    private val _isWorking = MutableStateFlow(false)
    val isWorking = _isWorking.asStateFlow()

    private var observationJob: Job? = null
    private var observedUserId: String? = null

    fun observe(userId: String) {
        if (observedUserId == userId && observationJob?.isActive == true) return
        observationJob?.cancel()
        observedUserId = userId
        _notifications.value = emptyList()
        observationJob = viewModelScope.launch {
            _isLoading.value = true
            _error.value = ""
            try {
                repository.observeNotifications(userId).collect { items ->
                    _notifications.value = items.sortedByDescending { it.createdAt }
                    _isLoading.value = false
                    _error.value = ""
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.message ?: "Unable to load notifications."
            }
        }
    }

    fun stopObserving() {
        observationJob?.cancel()
        observationJob = null
        observedUserId = null
        _notifications.value = emptyList()
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = ""
            try {
                _notifications.value = repository.fetchNotifications()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = e.message ?: "Unable to refresh notifications."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun markAsRead(id: Long) = runAction {
        repository.markAsRead(id)
        _notifications.value = NotificationStateReducer.markAsRead(
            items = _notifications.value,
            id = id,
            readAt = java.time.Instant.now().toString()
        )
    }

    fun markAllAsRead() = runAction {
        repository.markAllAsRead()
        val now = java.time.Instant.now().toString()
        _notifications.value = NotificationStateReducer.markAllAsRead(_notifications.value, now)
    }

    fun delete(id: Long) = runAction {
        repository.delete(id)
        _notifications.value = NotificationStateReducer.delete(_notifications.value, id)
    }

    fun clearAll() = runAction {
        repository.clearAll()
        _notifications.value = NotificationStateReducer.clear()
    }

    private fun runAction(action: suspend () -> Unit) {
        viewModelScope.launch {
            if (_isWorking.value) return@launch
            _isWorking.value = true
            _error.value = ""
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = e.message ?: "Unable to update notifications."
            } finally {
                _isWorking.value = false
            }
        }
    }

    override fun onCleared() {
        observationJob?.cancel()
    }
}
