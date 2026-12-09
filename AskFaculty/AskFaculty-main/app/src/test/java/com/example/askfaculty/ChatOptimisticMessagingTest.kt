package com.example.askfaculty

import com.example.askfaculty.data.remote.ChatDataSource
import com.example.askfaculty.data.remote.ChatMessage
import com.example.askfaculty.data.remote.ChatMessageReducer
import com.example.askfaculty.data.remote.ConversationParticipantResolver
import com.example.askfaculty.data.remote.MessageDeliveryState
import com.example.askfaculty.data.remote.RemoteConversation
import com.example.askfaculty.data.remote.RemoteFacultyDoubt
import com.example.askfaculty.data.remote.RemoteMessage
import com.example.askfaculty.data.remote.RemoteProfile
import com.example.askfaculty.data.remote.UserConversationItem
import com.example.askfaculty.data.viewmodel.ChatViewModel
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

class ChatOptimisticMessagingTest {

    private class FakeChatDataSource : ChatDataSource {
        val realtimeFlow = MutableSharedFlow<List<RemoteMessage>>(replay = 1)
        val sentPayloads = CopyOnWriteArrayList<String>()
        val findAfterCalls = AtomicInteger(0)

        var observeFlowFactory: ((Long) -> Flow<List<RemoteMessage>>)? = null
        var sendHandler: (suspend (Long, String, String) -> RemoteMessage?)? = null
        var findAfterHandler: (suspend (Long, String, String, Long) -> List<RemoteMessage>)? = null
        var nextServerId = 100L
        var cacheCleared = false

        override suspend fun getOrCreateConversation(
            studentId: String,
            facultyId: String
        ): RemoteConversation = RemoteConversation(
            id = 1L,
            studentId = studentId,
            facultyId = facultyId,
            createdAt = "2026-12-01T10:00:00Z",
            lastMessageAt = "2026-12-01T10:00:00Z"
        )

        override suspend fun getUserConversations(
            userId: String,
            isFaculty: Boolean
        ): List<UserConversationItem> = emptyList()

        override suspend fun getMessages(conversationId: Long): List<RemoteMessage> = emptyList()

        override fun observeMessages(conversationId: Long): Flow<List<RemoteMessage>> {
            return observeFlowFactory?.invoke(conversationId) ?: realtimeFlow
        }

        override suspend fun sendMessage(
            conversationId: Long,
            senderId: String,
            content: String
        ): RemoteMessage? {
            sentPayloads.add(content)
            val custom = sendHandler
            if (custom != null) {
                return custom(conversationId, senderId, content)
            }
            val id = ++nextServerId
            return RemoteMessage(
                id = id,
                conversationId = conversationId,
                senderId = senderId,
                content = content,
                createdAt = "2026-12-01T10:00:${(id % 60).toString().padStart(2, '0')}Z"
            )
        }

        override suspend fun findMatchingMessagesAfter(
            conversationId: Long,
            senderId: String,
            content: String,
            afterServerId: Long
        ): List<RemoteMessage> {
            findAfterCalls.incrementAndGet()
            return findAfterHandler?.invoke(conversationId, senderId, content, afterServerId)
                ?: emptyList()
        }

        override fun clearCache() {
            cacheCleared = true
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 2_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            delay(10.milliseconds)
        }
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", condition())
    }

    @Test
    fun sendMessageAppearsImmediatelyInSendingStateThenTransitionsToSent() = runBlocking {
        val repo = FakeChatDataSource()
        val gate = CompletableDeferred<Unit>()
        repo.sendHandler = { convId, senderId, content ->
            gate.await()
            RemoteMessage(
                id = 55L,
                conversationId = convId,
                senderId = senderId,
                content = content,
                createdAt = "2026-12-01T10:05:00Z"
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            repo.realtimeFlow.emit(emptyList())
            waitUntil { !viewModel.isLoading.value }

            val queued = viewModel.sendMessage(1L, "student-1", "  Hello professor  ")
            assertTrue(queued)
            assertEquals(1, viewModel.messages.value.size)
            val optimistic = viewModel.messages.value.first()
            assertEquals("Hello professor", optimistic.content)
            assertEquals(MessageDeliveryState.SENDING, optimistic.deliveryState)

            gate.complete(Unit)
            waitUntil { viewModel.messages.value.firstOrNull()?.deliveryState == MessageDeliveryState.SENT }

            val confirmed = viewModel.messages.value.first()
            assertEquals(55L, confirmed.serverId)
            assertEquals(optimistic.localId, confirmed.localId)
            assertEquals(1, repo.sentPayloads.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blankMessageIsIgnored() = runBlocking {
        val repo = FakeChatDataSource()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            assertFalse(viewModel.sendMessage(1L, "student-1", "   "))
            assertTrue(viewModel.messages.value.isEmpty())
            assertTrue(repo.sentPayloads.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun failedMessagePersistsAndRetriesWithoutDuplicating() = runBlocking {
        val repo = FakeChatDataSource()
        var shouldFail = true
        repo.sendHandler = { convId, senderId, content ->
            if (shouldFail) {
                throw IOException("Network unavailable")
            }
            RemoteMessage(
                id = 77L,
                conversationId = convId,
                senderId = senderId,
                content = content,
                createdAt = "2026-12-01T10:06:00Z"
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            repo.realtimeFlow.emit(emptyList())
            waitUntil { !viewModel.isLoading.value }

            viewModel.sendMessage(1L, "student-1", "Retryable message")
            waitUntil { viewModel.messages.value.firstOrNull()?.deliveryState == MessageDeliveryState.FAILED }

            val failed = viewModel.messages.value.first()
            assertEquals("Retryable message", failed.content)

            shouldFail = false
            viewModel.retryMessage(1L, failed.localId)
            viewModel.retryMessage(1L, failed.localId)

            waitUntil { viewModel.messages.value.firstOrNull()?.deliveryState == MessageDeliveryState.SENT }
            assertEquals(1, viewModel.messages.value.size)
            assertEquals(77L, viewModel.messages.value.first().serverId)
            assertEquals(2, repo.sentPayloads.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retryDoesNotInsertDuplicateWhenServerAlreadyCommittedTimedOutRequest() = runBlocking {
        val repo = FakeChatDataSource()
        var firstAttempt = true
        val serverCommittedRow = RemoteMessage(
            id = 88L,
            conversationId = 1L,
            senderId = "student-1",
            content = "Timed out message",
            createdAt = "2026-12-01T10:07:00Z"
        )
        repo.sendHandler = { _, _, _ ->
            if (firstAttempt) {
                firstAttempt = false
                throw IOException("Socket timeout after server commit")
            }
            error("Should not insert a duplicate row")
        }
        repo.findAfterHandler = { _, _, _, _ ->
            listOf(serverCommittedRow)
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            repo.realtimeFlow.emit(emptyList())
            waitUntil { !viewModel.isLoading.value }

            viewModel.sendMessage(1L, "student-1", "Timed out message")
            waitUntil { viewModel.messages.value.firstOrNull()?.deliveryState == MessageDeliveryState.FAILED }

            val failed = viewModel.messages.value.first()
            viewModel.retryMessage(1L, failed.localId)

            waitUntil { viewModel.messages.value.firstOrNull()?.deliveryState == MessageDeliveryState.SENT }
            assertEquals(1, viewModel.messages.value.size)
            assertEquals(88L, viewModel.messages.value.first().serverId)
            assertEquals(1, repo.sentPayloads.size)
            assertEquals(1, repo.findAfterCalls.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun rapidMultipleMessagesQueueImmediatelyAndSendInOrder() = runBlocking {
        val repo = FakeChatDataSource()
        val firstSendGate = CompletableDeferred<Unit>()
        repo.sendHandler = { convId, senderId, content ->
            if (content == "First") {
                firstSendGate.await()
            }
            val id = ++repo.nextServerId
            RemoteMessage(
                id = id,
                conversationId = convId,
                senderId = senderId,
                content = content,
                createdAt = "2026-12-01T10:10:${(id % 60).toString().padStart(2, '0')}Z"
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            repo.realtimeFlow.emit(emptyList())
            waitUntil { !viewModel.isLoading.value }

            assertTrue(viewModel.sendMessage(1L, "student-1", "First"))
            assertTrue(viewModel.sendMessage(1L, "student-1", "Second"))
            assertTrue(viewModel.sendMessage(1L, "student-1", "Third"))

            assertEquals(
                listOf("First", "Second", "Third"),
                viewModel.messages.value.map { it.content }
            )
            assertTrue(viewModel.messages.value.all { it.deliveryState == MessageDeliveryState.SENDING })

            firstSendGate.complete(Unit)
            waitUntil {
                viewModel.messages.value.size == 3 &&
                    viewModel.messages.value.all { it.deliveryState == MessageDeliveryState.SENT }
            }

            assertEquals(listOf("First", "Second", "Third"), repo.sentPayloads.toList())
            assertEquals(
                listOf("First", "Second", "Third"),
                viewModel.messages.value.map { it.content }
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun realtimeUpdatesMergeWithoutDuplicatingOrDroppingFailedMessages() = runBlocking {
        val repo = FakeChatDataSource()
        val failOutgoing = true
        repo.sendHandler = { convId, senderId, content ->
            if (failOutgoing) throw IOException("Offline")
            RemoteMessage(
                id = 200L,
                conversationId = convId,
                senderId = senderId,
                content = content,
                createdAt = "2026-12-01T10:12:00Z"
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            val initial = RemoteMessage(
                id = 10L,
                conversationId = 1L,
                senderId = "faculty-1",
                content = "Hello",
                createdAt = "2026-12-01T10:00:00+00:00"
            )
            viewModel.loadMessages(1L)
            repo.realtimeFlow.emit(listOf(initial))
            waitUntil { viewModel.messages.value.size == 1 }

            viewModel.sendMessage(1L, "student-1", "Hello")
            waitUntil {
                viewModel.messages.value.any { it.deliveryState == MessageDeliveryState.FAILED }
            }

            val incomingReply = RemoteMessage(
                id = 11L,
                conversationId = 1L,
                senderId = "faculty-1",
                content = "How can I help?",
                createdAt = "2026-12-01T10:01:00.500Z"
            )
            repo.realtimeFlow.emit(listOf(initial, incomingReply))
            waitUntil { viewModel.messages.value.size == 3 }

            val messages = viewModel.messages.value
            assertEquals(2, messages.count { it.deliveryState == MessageDeliveryState.SENT })
            assertEquals(1, messages.count { it.deliveryState == MessageDeliveryState.FAILED })
            assertEquals("Hello", messages.last().content)

            viewModel.stopObservingMessages()
            viewModel.loadMessages(1L)
            assertEquals(3, viewModel.messages.value.size)
            assertEquals(1, viewModel.messages.value.count { it.deliveryState == MessageDeliveryState.FAILED })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun offlineObserveRecoversOnReconnectWithoutLosingMessages() = runBlocking {
        val repo = FakeChatDataSource()
        val attempts = AtomicInteger(0)
        val liveFlow = MutableSharedFlow<List<RemoteMessage>>(replay = 1)
        repo.observeFlowFactory = {
            flow {
                if (attempts.incrementAndGet() == 1) {
                    throw IOException("Connection lost")
                }
                liveFlow.collect { emit(it) }
            }
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            waitUntil { viewModel.errorMessage.value.isNotBlank() && !viewModel.isLoading.value }

            liveFlow.emit(
                listOf(
                    RemoteMessage(
                        id = 1L,
                        conversationId = 1L,
                        senderId = "faculty-1",
                        content = "Back online",
                        createdAt = "2026-12-01T10:20:00Z"
                    )
                )
            )
            waitUntil(timeoutMs = 5_000L) {
                viewModel.messages.value.size == 1 && viewModel.errorMessage.value.isEmpty()
            }
            assertEquals("Back online", viewModel.messages.value.first().content)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun reducerSortsMixedTimestampFormatsChronologicallyAndPreventsOldCollision() {
        val existing = ChatMessageReducer.fromRemote(
            RemoteMessage(
                id = 5L,
                conversationId = 1L,
                senderId = "student-1",
                content = "Same text",
                createdAt = "2026-12-01T09:00:00+00:00"
            )
        )
        val pending = ChatMessage(
            localId = "local:1",
            conversationId = 1L,
            senderId = "student-1",
            content = "Same text",
            createdAt = "2026-12-01T10:00:00.250Z",
            deliveryState = MessageDeliveryState.SENDING,
            baselineServerId = 5L,
            localOrder = 1L
        )
        val mergedBeforeInsertCompletes = ChatMessageReducer.mergeRemote(
            current = listOf(existing, pending),
            remote = listOf(
                RemoteMessage(
                    id = 5L,
                    conversationId = 1L,
                    senderId = "student-1",
                    content = "Same text",
                    createdAt = "2026-12-01T09:00:00+00:00"
                )
            )
        )
        assertEquals(2, mergedBeforeInsertCompletes.size)
        assertEquals(MessageDeliveryState.SENT, mergedBeforeInsertCompletes[0].deliveryState)
        assertEquals(MessageDeliveryState.SENDING, mergedBeforeInsertCompletes[1].deliveryState)
        assertNotNull(mergedBeforeInsertCompletes[0].serverId)
    }

    @Test
    fun clearSessionClearsCachedConversationsMessagesAndRepositoryCache() = runBlocking {
        val repo = FakeChatDataSource()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(repo, externalScope = scope)
        try {
            viewModel.loadMessages(1L)
            viewModel.sendMessage(1L, "student-1", "Draft")
            assertEquals(1, viewModel.messages.value.size)

            viewModel.clearSession()
            assertTrue(viewModel.messages.value.isEmpty())
            assertTrue(repo.cacheCleared)
            viewModel.loadMessages(1L)
            assertTrue(viewModel.messages.value.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun conversationParticipantResolverMatchesStudentAndFacultyCaseInsensitively() {
        val conv = RemoteConversation(
            id = 42L,
            studentId = "a1b2c3d4-0000-0000-0000-000000000001",
            facultyId = "f1e2d3c4-0000-0000-0000-000000000002",
            createdAt = "2026-12-01T10:00:00Z",
            lastMessageAt = "2026-12-01T10:00:00Z"
        )

        assertEquals(
            "f1e2d3c4-0000-0000-0000-000000000002",
            ConversationParticipantResolver.resolveOtherParticipantId(
                conversation = conv,
                currentUserId = "A1B2C3D4-0000-0000-0000-000000000001",
                isFaculty = false
            )
        )
        assertEquals(
            "a1b2c3d4-0000-0000-0000-000000000001",
            ConversationParticipantResolver.resolveOtherParticipantId(
                conversation = conv,
                currentUserId = "F1E2D3C4-0000-0000-0000-000000000002",
                isFaculty = true
            )
        )
    }

    @Test
    fun resolveDisplayNameUsesProfileThenFallbackThenEmailWithoutUnknownChat() {
        val withFullName = RemoteProfile(
            id = "u1",
            fullName = "  Komal Singh ",
            email = "komal.singh@college.edu"
        )
        assertEquals(
            "Komal Singh",
            ConversationParticipantResolver.resolveDisplayName(withFullName, "Fallback", isFaculty = false)
        )

        val withBlankName = RemoteProfile(
            id = "u2",
            fullName = "  ",
            email = "rohan_sharma@college.edu"
        )
        assertEquals(
            "Dr. Mehta",
            ConversationParticipantResolver.resolveDisplayName(withBlankName, "Dr. Mehta", isFaculty = false)
        )
        assertEquals(
            "Rohan Sharma",
            ConversationParticipantResolver.resolveDisplayName(withBlankName, null, isFaculty = true)
        )
        assertEquals(
            "Unknown Student",
            ConversationParticipantResolver.resolveDisplayName(null, null, isFaculty = true)
        )
        assertEquals(
            "Unknown Faculty",
            ConversationParticipantResolver.resolveDisplayName(null, null, isFaculty = false)
        )
    }

    @Test
    fun nullableSqlColumnsDecodeSafelyWithCoerceInputValues() {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
        val doubt = json.decodeFromString<RemoteFacultyDoubt>(
            """{"id":1,"student_id":"stu-1","student_name":null,"subject":"DBMS","question":"Help","status":"Pending","response":null,"created_at":"2026-12-01T10:00:00Z"}"""
        )
        assertEquals("stu-1", doubt.studentId)
        assertEquals("", doubt.studentName)
        assertEquals("", doubt.response)
    }

    @Test
    fun loadUserConversationsSeparatesStudentAndFacultyViewsAndRefreshesNames() = runBlocking {
        val studentItems = listOf(
            UserConversationItem(
                conversationId = 1L,
                otherUserId = "fac-1",
                otherUserName = "Komal Singh",
                otherUserDepartment = "Computer Science",
                lastMessage = "Hello",
                lastMessageTime = "2026-12-01T10:05:00Z"
            ),
            UserConversationItem(
                conversationId = 2L,
                otherUserId = "fac-2",
                otherUserName = "Dr. Alan Turing",
                otherUserDepartment = "Mathematics",
                lastMessage = "See you in lab",
                lastMessageTime = "2026-12-01T10:04:00Z"
            )
        )
        val facultyItems = listOf(
            UserConversationItem(
                conversationId = 1L,
                otherUserId = "stu-1",
                otherUserName = "Aarav Patel",
                otherUserDepartment = "CSE",
                lastMessage = "Hello",
                lastMessageTime = "2026-12-01T10:05:00Z"
            )
        )

        val multiRepo = object : ChatDataSource {
            override suspend fun getOrCreateConversation(studentId: String, facultyId: String) =
                FakeChatDataSource().getOrCreateConversation(studentId, facultyId)

            override suspend fun getUserConversations(userId: String, isFaculty: Boolean): List<UserConversationItem> =
                if (isFaculty) facultyItems else studentItems

            override suspend fun getMessages(conversationId: Long): List<RemoteMessage> = emptyList()
            override fun observeMessages(conversationId: Long): Flow<List<RemoteMessage>> = MutableSharedFlow()
            override suspend fun sendMessage(conversationId: Long, senderId: String, content: String): RemoteMessage? = null
            override suspend fun findMatchingMessagesAfter(
                conversationId: Long,
                senderId: String,
                content: String,
                afterServerId: Long
            ): List<RemoteMessage> = emptyList()

            override fun clearCache() {}
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel = ChatViewModel(multiRepo, externalScope = scope)
        try {
            viewModel.loadUserConversations("stu-1", isFaculty = false)
            waitUntil { viewModel.userConversations.value.size == 2 && !viewModel.isConversationsLoading.value }
            assertEquals(
                listOf("Komal Singh", "Dr. Alan Turing"),
                viewModel.userConversations.value.map { it.otherUserName }
            )

            viewModel.loadUserConversations("fac-1", isFaculty = true)
            waitUntil { viewModel.userConversations.value.size == 1 && !viewModel.isConversationsLoading.value }
            assertEquals("Aarav Patel", viewModel.userConversations.value.first().otherUserName)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun resolveLatestDoubtStudentNamePrefersAssignedAndNewestDoubtOverStaleRows() {
        val staleUnassigned1 = RemoteFacultyDoubt(
            id = 11L,
            studentId = "436f7a01-0714-43d7-81d7-8a2d3222fbb2",
            studentName = "Komal Singh",
            facultyId = null,
            createdAt = "2026-12-01T08:55:55.083756+00:00"
        )
        val staleUnassigned2 = RemoteFacultyDoubt(
            id = 12L,
            studentId = "436f7a01-0714-43d7-81d7-8a2d3222fbb2",
            studentName = "Komal Singh",
            facultyId = null,
            createdAt = "2026-12-01T10:48:36.725183+00:00"
        )
        val latestAssigned = RemoteFacultyDoubt(
            id = 14L,
            studentId = "436f7a01-0714-43d7-81d7-8a2d3222fbb2",
            studentName = "Anjali Chaya",
            facultyId = "9b5e5fc5-6b4a-44b3-9383-6df121f2b07c",
            createdAt = "2026-12-01T16:10:04.934864+00:00"
        )

        val resolved = ConversationParticipantResolver.resolveLatestDoubtStudentName(
            doubts = listOf(staleUnassigned1, staleUnassigned2, latestAssigned),
            currentFacultyId = "9b5e5fc5-6b4a-44b3-9383-6df121f2b07c"
        )
        assertEquals("Anjali Chaya", resolved)

        val resolvedUnassignedFallback = ConversationParticipantResolver.resolveLatestDoubtStudentName(
            doubts = listOf(staleUnassigned1, latestAssigned.copy(facultyId = null)),
            currentFacultyId = "9b5e5fc5-6b4a-44b3-9383-6df121f2b07c"
        )
        assertEquals("Anjali Chaya", resolvedUnassignedFallback)
    }
}
