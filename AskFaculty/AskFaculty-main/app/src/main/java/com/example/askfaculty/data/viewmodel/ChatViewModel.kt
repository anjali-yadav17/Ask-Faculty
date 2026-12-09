package com.example.askfaculty.data.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.askfaculty.data.remote.ChatDataSource
import com.example.askfaculty.data.remote.ChatMessage
import com.example.askfaculty.data.remote.ChatMessageReducer
import com.example.askfaculty.data.remote.MessageDeliveryState
import com.example.askfaculty.data.remote.UserConversationItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.seconds

class ChatViewModel(
    private val repository: ChatDataSource,
    private val externalScope: CoroutineScope? = null
) : ViewModel() {

    private data class QueuedSend(
        val conversationId: Long,
        val localId: String
    )

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val stateLock = Any()
    private val queueLock = Any()
    private val inFlightLocalIds = ConcurrentHashMap.newKeySet<String>()
    private val sendQueues = mutableMapOf<Long, Channel<QueuedSend>>()
    private val sendQueueJobs = mutableMapOf<Long, Job>()
    private val localSequence = AtomicLong(0L)

    private val _messagesByConversation = MutableStateFlow<Map<Long, List<ChatMessage>>>(emptyMap())

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow("")
    val errorMessage: StateFlow<String> = _errorMessage.asStateFlow()

    private val _userConversations = MutableStateFlow<List<UserConversationItem>>(emptyList())
    val userConversations: StateFlow<List<UserConversationItem>> = _userConversations.asStateFlow()

    private val _isConversationsLoading = MutableStateFlow(false)
    val isConversationsLoading: StateFlow<Boolean> = _isConversationsLoading.asStateFlow()

    private val _conversationsError = MutableStateFlow("")
    val conversationsError: StateFlow<String> = _conversationsError.asStateFlow()

    @Volatile
    private var activeConversationId: Long? = null

    @Volatile
    private var observingConversationId: Long? = null

    private var realtimeJob: Job? = null
    private var conversationsJob: Job? = null
    private var conversationsRequestId = 0
    private var loadedConversationsKey: Pair<String, Boolean>? = null

    fun loadUserConversations(
        userId: String,
        isFaculty: Boolean,
        onLoaded: ((List<UserConversationItem>) -> Unit)? = null
    ) {
        conversationsJob?.cancel()
        val requestId = ++conversationsRequestId
        val key = userId.trim().lowercase() to isFaculty
        if (loadedConversationsKey != key) {
            _userConversations.value = emptyList()
            loadedConversationsKey = key
        }
        if (_userConversations.value.isEmpty()) {
            _isConversationsLoading.value = true
        }
        _conversationsError.value = ""
        conversationsJob = scope.launch {
            try {
                val loaded = repository.getUserConversations(userId, isFaculty)
                _userConversations.value = loaded
                onLoaded?.invoke(loaded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _conversationsError.value = e.message ?: "Unable to load conversations."
            } finally {
                if (requestId == conversationsRequestId) {
                    _isConversationsLoading.value = false
                }
            }
        }
    }

    fun loadMessages(conversationId: Long) {
        val cached = synchronized(stateLock) {
            activeConversationId = conversationId
            val list = _messagesByConversation.value[conversationId].orEmpty()
            _messages.value = list
            list
        }

        if (realtimeJob?.isActive == true && observingConversationId == conversationId) {
            return
        }

        startObserving(conversationId, showLoader = cached.isEmpty())
    }

    fun retryObserveMessages(conversationId: Long) {
        val cached = synchronized(stateLock) {
            activeConversationId = conversationId
            val list = _messagesByConversation.value[conversationId].orEmpty()
            _messages.value = list
            list
        }
        startObserving(conversationId, showLoader = cached.isEmpty())
    }

    private fun startObserving(conversationId: Long, showLoader: Boolean) {
        realtimeJob?.cancel()
        observingConversationId = conversationId
        _isLoading.value = showLoader
        _errorMessage.value = ""

        realtimeJob = scope.launch {
            var backoff = INITIAL_RETRY_DELAY
            while (isActive && observingConversationId == conversationId) {
                try {
                    repository.observeMessages(conversationId).collect { remoteMessages ->
                        backoff = INITIAL_RETRY_DELAY
                        updateConversationMessages(conversationId) { current ->
                            ChatMessageReducer.mergeRemote(current, remoteMessages)
                        }
                        _isLoading.value = false
                        _errorMessage.value = ""
                    }
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _isLoading.value = false
                    _errorMessage.value = e.message ?: "Unable to load live messages."
                    if (e is IllegalStateException || e is IllegalArgumentException) {
                        break
                    }
                    delay(backoff)
                    backoff = (backoff * 2).coerceAtMost(MAX_RETRY_DELAY)
                }
            }
        }
    }

    fun stopObservingMessages() {
        realtimeJob?.cancel()
        realtimeJob = null
        observingConversationId = null
        synchronized(stateLock) {
            activeConversationId = null
            _messages.value = emptyList()
        }
        _isLoading.value = false
        _errorMessage.value = ""
    }

    fun sendMessage(
        conversationId: Long,
        senderId: String,
        content: String
    ): Boolean {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || senderId.isBlank()) return false

        val localId = synchronized(stateLock) {
            val existing = _messagesByConversation.value[conversationId].orEmpty()
            val baselineServerId = existing.mapNotNull { it.serverId }.maxOrNull() ?: 0L
            val seq = localSequence.incrementAndGet()
            val createdAt = ChatMessageReducer.nextOptimisticTimestamp(existing)
            val id = "local:$seq:${UUID.randomUUID()}"
            val optimistic = ChatMessage(
                localId = id,
                conversationId = conversationId,
                senderId = senderId,
                content = trimmed,
                createdAt = createdAt,
                serverId = null,
                readAt = null,
                deliveryState = MessageDeliveryState.SENDING,
                baselineServerId = baselineServerId,
                localOrder = seq
            )
            val updated = ChatMessageReducer.sorted(existing + optimistic)
            _messagesByConversation.value = _messagesByConversation.value + (conversationId to updated)
            if (activeConversationId == conversationId) {
                _messages.value = updated
            }
            id
        }

        enqueueToSendWorker(conversationId, localId)
        return true
    }

    fun retryMessage(
        conversationId: Long,
        localId: String
    ) {
        val canRetry = synchronized(stateLock) {
            val current = _messagesByConversation.value[conversationId].orEmpty()
            val target = current.firstOrNull { it.localId == localId }
            if (target == null || target.deliveryState != MessageDeliveryState.FAILED) {
                false
            } else {
                val updated = ChatMessageReducer.markSending(current, localId)
                _messagesByConversation.value = _messagesByConversation.value + (conversationId to updated)
                if (activeConversationId == conversationId) {
                    _messages.value = updated
                }
                true
            }
        }
        if (!canRetry) return

        scope.launch {
            dispatchSend(conversationId = conversationId, localId = localId, isRetry = true)
        }
    }

    fun clearSession() {
        realtimeJob?.cancel()
        realtimeJob = null
        observingConversationId = null
        conversationsJob?.cancel()
        conversationsJob = null
        synchronized(queueLock) {
            sendQueueJobs.values.forEach { it.cancel() }
            sendQueueJobs.clear()
            sendQueues.values.forEach { it.close() }
            sendQueues.clear()
        }
        inFlightLocalIds.clear()
        synchronized(stateLock) {
            activeConversationId = null
            _messagesByConversation.value = emptyMap()
            _messages.value = emptyList()
        }
        _userConversations.value = emptyList()
        loadedConversationsKey = null
        _isLoading.value = false
        _isConversationsLoading.value = false
        _errorMessage.value = ""
        _conversationsError.value = ""
        repository.clearCache()
    }

    override fun onCleared() {
        super.onCleared()
        realtimeJob?.cancel()
        conversationsJob?.cancel()
        synchronized(queueLock) {
            sendQueueJobs.values.forEach { it.cancel() }
            sendQueues.values.forEach { it.close() }
        }
    }

    private fun enqueueToSendWorker(
        conversationId: Long,
        localId: String
    ) {
        val channel = synchronized(queueLock) {
            val existingChannel = sendQueues[conversationId]
            if (existingChannel != null) {
                existingChannel
            } else {
                val created = Channel<QueuedSend>(Channel.UNLIMITED)
                sendQueues[conversationId] = created
                sendQueueJobs[conversationId] = scope.launch {
                    for (item in created) {
                        dispatchSend(
                            conversationId = item.conversationId,
                            localId = item.localId,
                            isRetry = false
                        )
                    }
                }
                created
            }
        }
        channel.trySend(QueuedSend(conversationId, localId))
    }

    private suspend fun dispatchSend(
        conversationId: Long,
        localId: String,
        isRetry: Boolean
    ) {
        if (!inFlightLocalIds.add(localId)) return
        try {
            val target = synchronized(stateLock) {
                _messagesByConversation.value[conversationId].orEmpty()
                    .firstOrNull { it.localId == localId }
            } ?: return

            if (target.serverId != null || target.deliveryState == MessageDeliveryState.SENT) {
                return
            }

            val remoteMessage = if (isRetry) {
                val claimedIds = synchronized(stateLock) {
                    _messagesByConversation.value[conversationId].orEmpty()
                        .mapNotNull { it.serverId }
                        .toSet()
                }
                val existingMatch = repository.findMatchingMessagesAfter(
                    conversationId = conversationId,
                    senderId = target.senderId,
                    content = target.content,
                    afterServerId = target.baselineServerId
                ).firstOrNull { it.id !in claimedIds }

                existingMatch ?: repository.sendMessage(
                    conversationId = conversationId,
                    senderId = target.senderId,
                    content = target.content
                )
            } else {
                repository.sendMessage(
                    conversationId = conversationId,
                    senderId = target.senderId,
                    content = target.content
                )
            }

            updateConversationMessages(conversationId) { current ->
                ChatMessageReducer.markSent(current, localId, remoteMessage)
            }
            updateConversationPreview(
                conversationId = conversationId,
                content = target.content,
                timestamp = remoteMessage?.createdAt ?: target.createdAt
            )
            if (activeConversationId == conversationId && (realtimeJob == null || realtimeJob?.isActive != true)) {
                startObserving(conversationId, showLoader = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateConversationMessages(conversationId) { current ->
                ChatMessageReducer.markFailed(current, localId)
            }
        } finally {
            inFlightLocalIds.remove(localId)
        }
    }

    private fun updateConversationMessages(
        conversationId: Long,
        transform: (List<ChatMessage>) -> List<ChatMessage>
    ): List<ChatMessage> {
        synchronized(stateLock) {
            val current = _messagesByConversation.value[conversationId].orEmpty()
            val updated = transform(current)
            _messagesByConversation.value = _messagesByConversation.value + (conversationId to updated)
            if (activeConversationId == conversationId) {
                _messages.value = updated
            }
            return updated
        }
    }

    private fun updateConversationPreview(
        conversationId: Long,
        content: String,
        timestamp: String
    ) {
        val current = _userConversations.value
        if (current.none { it.conversationId == conversationId }) return
        _userConversations.value = current.map { item ->
            if (item.conversationId == conversationId) {
                item.copy(lastMessage = content, lastMessageTime = timestamp)
            } else {
                item
            }
        }.sortedByDescending { it.lastMessageTime }
    }

    private companion object {
        val INITIAL_RETRY_DELAY = 2.seconds
        val MAX_RETRY_DELAY = 15.seconds
    }
}
