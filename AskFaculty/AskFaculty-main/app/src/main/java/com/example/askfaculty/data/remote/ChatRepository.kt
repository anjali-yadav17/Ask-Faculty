package com.example.askfaculty.data.remote

import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.selectAsFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

data class UserConversationItem(
    val conversationId: Long,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserDepartment: String,
    val lastMessage: String,
    val lastMessageTime: String
)

object ConversationParticipantResolver {
    fun normalizeId(id: String): String = id.trim().lowercase()

    fun resolveOtherParticipantId(
        conversation: RemoteConversation,
        currentUserId: String,
        isFaculty: Boolean
    ): String {
        val normalizedCurrent = normalizeId(currentUserId)
        val studentId = conversation.studentId.trim()
        val facultyId = conversation.facultyId.trim()
        return when {
            studentId.lowercase() == normalizedCurrent -> facultyId
            facultyId.lowercase() == normalizedCurrent -> studentId
            isFaculty -> studentId
            else -> facultyId
        }
    }

    fun formatEmailPrefix(email: String?): String {
        val raw = email?.trim().orEmpty()
        if (raw.isBlank()) return ""
        return raw.substringBefore("@")
            .replace(".", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
    }

    fun resolveDisplayName(
        profile: RemoteProfile?,
        fallbackName: String?,
        isFaculty: Boolean
    ): String {
        val profileName = profile?.fullName?.trim().orEmpty()
        if (profileName.isNotBlank()) return profileName

        val resolvedFallback = fallbackName?.trim().orEmpty()
        if (resolvedFallback.isNotBlank()) return resolvedFallback

        val emailName = formatEmailPrefix(profile?.email)
        if (emailName.isNotBlank()) return emailName

        return if (isFaculty) "Unknown Student" else "Unknown Faculty"
    }

    fun resolveLatestDoubtStudentName(
        doubts: List<RemoteFacultyDoubt>,
        currentFacultyId: String
    ): String? {
        val normalizedFacultyId = normalizeId(currentFacultyId)
        val nonBlank = doubts
            .filter { it.studentName.isNotBlank() }
            .sortedWith(
                compareByDescending<RemoteFacultyDoubt> { it.createdAt }
                    .thenByDescending { it.id }
            )
        val assigned = nonBlank.firstOrNull {
            !it.facultyId.isNullOrBlank() && normalizeId(it.facultyId) == normalizedFacultyId
        }
        return (assigned ?: nonBlank.firstOrNull())?.studentName?.trim()
    }
}

interface ChatDataSource {
    suspend fun getOrCreateConversation(
        studentId: String,
        facultyId: String
    ): RemoteConversation

    suspend fun getUserConversations(
        userId: String,
        isFaculty: Boolean
    ): List<UserConversationItem>

    suspend fun getMessages(
        conversationId: Long
    ): List<RemoteMessage>

    fun observeMessages(conversationId: Long): Flow<List<RemoteMessage>>

    suspend fun sendMessage(
        conversationId: Long,
        senderId: String,
        content: String
    ): RemoteMessage?

    suspend fun findMatchingMessagesAfter(
        conversationId: Long,
        senderId: String,
        content: String,
        afterServerId: Long
    ): List<RemoteMessage>

    fun clearCache()
}

class ChatRepository(
    private val supabase: SupabaseClient
) : ChatDataSource {

    private data class CachedProfile(
        val profile: RemoteProfile,
        val cachedAtMs: Long
    )

    private data class CachedFallbackName(
        val name: String,
        val cachedAtMs: Long
    )

    private val profileCache = ConcurrentHashMap<String, CachedProfile>()
    private val fallbackNameCache = ConcurrentHashMap<String, CachedFallbackName>()

    @Volatile
    private var cachedOwnerUserId: String? = null

    private fun getCachedProfile(userId: String): RemoteProfile? {
        val key = ConversationParticipantResolver.normalizeId(userId)
        val entry = profileCache[key] ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMs > PROFILE_CACHE_TTL_MS) {
            profileCache.remove(key)
            return null
        }
        return entry.profile
    }

    private fun cacheProfile(profile: RemoteProfile) {
        val key = ConversationParticipantResolver.normalizeId(profile.id)
        val hasIdentity = !profile.fullName.isNullOrBlank() || !profile.email.isNullOrBlank()
        if (key.isNotBlank() && hasIdentity) {
            profileCache[key] = CachedProfile(profile, System.currentTimeMillis())
        }
    }

    private fun getCachedFallbackName(key: String): String? {
        val entry = fallbackNameCache[key] ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMs > PROFILE_CACHE_TTL_MS) {
            fallbackNameCache.remove(key)
            return null
        }
        return entry.name
    }

    override fun clearCache() {
        cachedOwnerUserId = null
        profileCache.clear()
        fallbackNameCache.clear()
    }

    override suspend fun getOrCreateConversation(
        studentId: String,
        facultyId: String
    ): RemoteConversation = withContext(Dispatchers.IO) {
        val currentUserId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")
        require(
            currentUserId.equals(studentId.trim(), ignoreCase = true) ||
                currentUserId.equals(facultyId.trim(), ignoreCase = true)
        ) {
            "You can only open a conversation you participate in."
        }
        val existing = supabase
            .from("conversations")
            .select {
                filter {
                    eq("student_id", studentId)
                    eq("faculty_id", facultyId)
                }
            }
            .decodeList<RemoteConversation>()
            .firstOrNull()

        if (existing != null) {
            return@withContext existing
        }

        val inserted = supabase.from("conversations").insert(
            ConversationInsert(
                studentId = studentId,
                facultyId = facultyId
            )
        ) {
            select()
        }.decodeSingleOrNull<RemoteConversation>()

        inserted ?: supabase
            .from("conversations")
            .select {
                filter {
                    eq("student_id", studentId)
                    eq("faculty_id", facultyId)
                }
            }
            .decodeList<RemoteConversation>()
            .firstOrNull()
            ?: throw IllegalStateException("Unable to create conversation.")
    }

    override suspend fun getUserConversations(
        userId: String,
        isFaculty: Boolean
    ): List<UserConversationItem> = withContext(Dispatchers.IO) {
        val currentUser = supabase.auth.currentUserOrNull()
            ?: throw IllegalStateException("Please log in first.")
        require(currentUser.id.equals(userId.trim(), ignoreCase = true)) {
            "Cannot load another account's conversations."
        }

        val normalizedOwnerId = ConversationParticipantResolver.normalizeId(userId)
        if (cachedOwnerUserId != null && cachedOwnerUserId != normalizedOwnerId) {
            clearCache()
        }
        cachedOwnerUserId = normalizedOwnerId

        val profile = getCachedProfile(userId) ?: supabase.from("profiles").select {
            filter { eq("id", userId) }
        }.decodeList<RemoteProfile>().firstOrNull()?.also { cacheProfile(it) }
            ?: throw IllegalStateException("Unable to verify your profile.")

        val role = profile.role?.trim()?.lowercase().orEmpty()
        require(role == if (isFaculty) "faculty" else "student") {
            "Account role does not match the selected chat view."
        }

        val conversations = if (isFaculty) {
            supabase.from("conversations")
                .select {
                    filter {
                        eq("faculty_id", userId)
                    }
                }
                .decodeList<RemoteConversation>()
        } else {
            supabase.from("conversations")
                .select {
                    filter {
                        eq("student_id", userId)
                    }
                }
                .decodeList<RemoteConversation>()
        }

        if (conversations.isEmpty()) {
            return@withContext emptyList()
        }

        val otherUserIds = conversations
            .map { ConversationParticipantResolver.resolveOtherParticipantId(it, userId, isFaculty) }
            .filter { it.isNotBlank() }
            .distinctBy { ConversationParticipantResolver.normalizeId(it) }
        val uncachedIds = otherUserIds.filter { getCachedProfile(it) == null }

        if (uncachedIds.isNotEmpty()) {
            var batchSucceeded = false
            try {
                supabase.from("profiles")
                    .select {
                        filter {
                            isIn("id", uncachedIds)
                        }
                    }
                    .decodeList<RemoteProfile>()
                    .forEach { cacheProfile(it) }
                batchSucceeded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ChatRepository", "Error batch fetching profiles", e)
            }

            if (!batchSucceeded) {
                coroutineScope {
                    uncachedIds.map { missingId ->
                        async {
                            try {
                                supabase.from("profiles")
                                    .select {
                                        filter { eq("id", missingId) }
                                        limit(1)
                                    }
                                    .decodeList<RemoteProfile>()
                                    .firstOrNull()
                                    ?.let { cacheProfile(it) }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.e("ChatRepository", "Error fetching profile for $missingId", e)
                            }
                        }
                    }.awaitAll()
                }
            }
        }

        val missingAfterProfiles = otherUserIds.any { id ->
            getCachedProfile(id)?.fullName.isNullOrBlank()
        }
        if (missingAfterProfiles) {
            try {
                supabase.postgrest
                    .rpc("get_conversation_participant_profiles")
                    .decodeList<RemoteProfile>()
                    .forEach { cacheProfile(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("ChatRepository", "Participant profile RPC unavailable: ${e.message}")
            }
        }

        val needsFacultyFallback = !isFaculty && otherUserIds.any { id ->
            val cached = getCachedProfile(id)
            cached?.fullName.isNullOrBlank() || cached.department.isNullOrBlank()
        }
        val approvedFacultyById = if (needsFacultyFallback) {
            try {
                supabase.from("approved_faculty")
                    .select()
                    .decodeList<RemoteFacultyMember>()
                    .filter { it.effectiveUserId.isNotBlank() }
                    .associateBy { ConversationParticipantResolver.normalizeId(it.effectiveUserId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ChatRepository", "Error fetching approved_faculty fallback", e)
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val conversationItems = coroutineScope {
            conversations.map { conv ->
                async {
                    val otherUserId = ConversationParticipantResolver.resolveOtherParticipantId(
                        conversation = conv,
                        currentUserId = userId,
                        isFaculty = isFaculty
                    )
                    val normalizedOtherId = ConversationParticipantResolver.normalizeId(otherUserId)
                    val otherProfile = getCachedProfile(otherUserId)
                    val facultyRecord = approvedFacultyById[normalizedOtherId]

                    val fallbackName = if (otherProfile?.fullName.isNullOrBlank()) {
                        val fallbackKey = "${if (isFaculty) "student" else "faculty"}:$normalizedOtherId"
                        val cachedFallback = if (!isFaculty) getCachedFallbackName(fallbackKey) else null
                        when {
                            cachedFallback != null -> cachedFallback
                            !isFaculty && facultyRecord != null && facultyRecord.fullName.isNotBlank() -> {
                                facultyRecord.fullName.trim().also {
                                    fallbackNameCache[fallbackKey] =
                                        CachedFallbackName(it, System.currentTimeMillis())
                                }
                            }
                            isFaculty -> {
                                try {
                                    val doubts = supabase.from("faculty_doubts")
                                        .select {
                                            filter {
                                                eq("student_id", otherUserId)
                                            }
                                            order("created_at", Order.DESCENDING)
                                            order("id", Order.DESCENDING)
                                        }
                                        .decodeList<RemoteFacultyDoubt>()
                                    ConversationParticipantResolver.resolveLatestDoubtStudentName(
                                        doubts = doubts,
                                        currentFacultyId = userId
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.e("ChatRepository", "Error fetching fallback student name for $otherUserId", e)
                                    null
                                }
                            }
                            else -> null
                        }
                    } else {
                        null
                    }

                    val displayName = ConversationParticipantResolver.resolveDisplayName(
                        profile = otherProfile,
                        fallbackName = fallbackName,
                        isFaculty = isFaculty
                    )
                    val department = otherProfile?.department?.takeIf { it.isNotBlank() }
                        ?: facultyRecord?.department.orEmpty()

                    val lastMsg = try {
                        supabase.from("messages")
                            .select {
                                filter {
                                    eq("conversation_id", conv.id)
                                }
                                order("created_at", Order.DESCENDING)
                                limit(1)
                            }
                            .decodeList<RemoteMessage>()
                            .firstOrNull()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("ChatRepository", "Error fetching last message for conversation ${conv.id}", e)
                        null
                    }

                    UserConversationItem(
                        conversationId = conv.id,
                        otherUserId = otherUserId,
                        otherUserName = displayName,
                        otherUserDepartment = department,
                        lastMessage = lastMsg?.content ?: "No messages yet",
                        lastMessageTime = lastMsg?.createdAt ?: conv.lastMessageAt
                    )
                }
            }.awaitAll()
        }

        conversationItems.sortedByDescending { it.lastMessageTime }
    }

    override suspend fun getMessages(
        conversationId: Long
    ): List<RemoteMessage> = withContext(Dispatchers.IO) {
        supabase
            .from("messages")
            .select {
                filter {
                    eq("conversation_id", conversationId)
                }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<RemoteMessage>()
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    override fun observeMessages(conversationId: Long): Flow<List<RemoteMessage>> {
        return supabase.from("messages")
            .selectAsFlow(
                primaryKey = RemoteMessage::id,
                filter = FilterOperation(
                    column = "conversation_id",
                    operator = FilterOperator.EQ,
                    value = conversationId
                )
            )
            .map { list -> list.sortedBy { it.createdAt } }
    }

    override suspend fun sendMessage(
        conversationId: Long,
        senderId: String,
        content: String
    ): RemoteMessage? = withContext(Dispatchers.IO) {
        val trimmedContent = content.trim()
        if (trimmedContent.isBlank()) {
            throw IllegalArgumentException("Message cannot be empty.")
        }
        val currentUserId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")
        require(senderId == currentUserId) {
            "Message sender must match the signed-in account."
        }

        withTimeout(SEND_TIMEOUT) {
            supabase.from("messages").insert(
                MessageInsert(
                    conversationId = conversationId,
                    senderId = senderId,
                    content = trimmedContent
                )
            ) {
                select()
            }.decodeSingleOrNull<RemoteMessage>()
        }
    }

    override suspend fun findMatchingMessagesAfter(
        conversationId: Long,
        senderId: String,
        content: String,
        afterServerId: Long
    ): List<RemoteMessage> = withContext(Dispatchers.IO) {
        withTimeout(SEND_TIMEOUT) {
            supabase.from("messages")
                .select {
                    filter {
                        eq("conversation_id", conversationId)
                        eq("sender_id", senderId)
                        eq("content", content)
                        gt("id", afterServerId)
                    }
                    order("id", Order.ASCENDING)
                }
                .decodeList<RemoteMessage>()
        }
    }

    private companion object {
        const val PROFILE_CACHE_TTL_MS = 5 * 60_000L
        val SEND_TIMEOUT = 15.seconds
    }
}

@Serializable
private data class ConversationInsert(
    @SerialName("student_id")
    val studentId: String,
    @SerialName("faculty_id")
    val facultyId: String
)

@Serializable
private data class MessageInsert(
    @SerialName("conversation_id")
    val conversationId: Long,
    @SerialName("sender_id")
    val senderId: String,
    val content: String
)
