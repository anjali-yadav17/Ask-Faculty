package com.example.askfaculty.data.remote

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

enum class MessageDeliveryState {
    SENDING,
    SENT,
    FAILED
}

data class ChatMessage(
    val localId: String,
    val conversationId: Long,
    val senderId: String,
    val content: String,
    val createdAt: String,
    val serverId: Long? = null,
    val readAt: String? = null,
    val deliveryState: MessageDeliveryState,
    val baselineServerId: Long = 0L,
    val localOrder: Long = 0L
)

object ChatMessageReducer {
    fun fromRemote(message: RemoteMessage): ChatMessage = ChatMessage(
        localId = "server:${message.id}",
        conversationId = message.conversationId,
        senderId = message.senderId,
        content = message.content,
        createdAt = message.createdAt,
        serverId = message.id,
        readAt = message.readAt,
        deliveryState = MessageDeliveryState.SENT,
        baselineServerId = message.id,
        localOrder = 0L
    )

    fun nextOptimisticTimestamp(
        existing: List<ChatMessage>,
        now: Instant = Instant.now()
    ): String {
        val maxExisting = existing.mapNotNull { parseInstantOrNull(it.createdAt) }.maxOrNull()
        val effective = if (maxExisting != null && !now.isAfter(maxExisting)) {
            maxExisting.plusMillis(1)
        } else {
            now
        }
        return effective.toString()
    }

    fun markSending(
        current: List<ChatMessage>,
        localId: String
    ): List<ChatMessage> = sorted(
        current.map { message ->
            if (message.localId == localId && message.deliveryState == MessageDeliveryState.FAILED) {
                message.copy(deliveryState = MessageDeliveryState.SENDING)
            } else {
                message
            }
        }
    )

    fun markSent(
        current: List<ChatMessage>,
        localId: String,
        remote: RemoteMessage?
    ): List<ChatMessage> {
        if (remote == null) {
            return sorted(
                current.map { message ->
                    if (message.localId == localId) {
                        message.copy(deliveryState = MessageDeliveryState.SENT)
                    } else {
                        message
                    }
                }
            )
        }

        val alreadyClaimedByOther = current.any {
            it.serverId == remote.id && it.localId != localId
        }
        val updated = if (alreadyClaimedByOther) {
            current.filterNot { it.localId == localId }.map { message ->
                if (message.serverId == remote.id) {
                    message.copy(
                        createdAt = remote.createdAt,
                        readAt = remote.readAt,
                        deliveryState = MessageDeliveryState.SENT
                    )
                } else {
                    message
                }
            }
        } else {
            current.map { message ->
                if (message.localId == localId) {
                    message.copy(
                        serverId = remote.id,
                        createdAt = remote.createdAt,
                        readAt = remote.readAt,
                        deliveryState = MessageDeliveryState.SENT
                    )
                } else {
                    message
                }
            }
        }
        return sorted(updated)
    }

    fun markFailed(
        current: List<ChatMessage>,
        localId: String
    ): List<ChatMessage> = sorted(
        current.map { message ->
            if (
                message.localId == localId &&
                message.serverId == null &&
                message.deliveryState != MessageDeliveryState.SENT
            ) {
                message.copy(deliveryState = MessageDeliveryState.FAILED)
            } else {
                message
            }
        }
    )

    fun mergeRemote(
        current: List<ChatMessage>,
        remote: List<RemoteMessage>
    ): List<ChatMessage> {
        val existingByServerId = current
            .mapNotNull { message -> message.serverId?.let { id -> id to message } }
            .toMap()
        val pendingLocals = current
            .filter { it.serverId == null }
            .toMutableList()

        val mergedRemote = remote
            .distinctBy { it.id }
            .map { serverMessage ->
                val existing = existingByServerId[serverMessage.id]
                if (existing != null) {
                    existing.copy(
                        conversationId = serverMessage.conversationId,
                        senderId = serverMessage.senderId,
                        content = serverMessage.content,
                        createdAt = serverMessage.createdAt,
                        readAt = serverMessage.readAt,
                        deliveryState = MessageDeliveryState.SENT
                    )
                } else {
                    val serverInstant = parseInstantOrNull(serverMessage.createdAt)
                    val matchIndex = pendingLocals.indexOfFirst { pending ->
                        val matchesContent = pending.conversationId == serverMessage.conversationId &&
                            pending.senderId == serverMessage.senderId &&
                            pending.content == serverMessage.content
                        if (!matchesContent) {
                            false
                        } else if (pending.baselineServerId > 0L) {
                            serverMessage.id > pending.baselineServerId
                        } else {
                            val pendingInstant = parseInstantOrNull(pending.createdAt)
                            serverInstant == null ||
                                pendingInstant == null ||
                                !serverInstant.isBefore(pendingInstant.minusSeconds(120))
                        }
                    }
                    if (matchIndex < 0) {
                        fromRemote(serverMessage)
                    } else {
                        val local = pendingLocals.removeAt(matchIndex)
                        local.copy(
                            serverId = serverMessage.id,
                            createdAt = serverMessage.createdAt,
                            readAt = serverMessage.readAt,
                            deliveryState = MessageDeliveryState.SENT
                        )
                    }
                }
            }

        return sorted(mergedRemote + pendingLocals)
    }

    fun sorted(messages: List<ChatMessage>): List<ChatMessage> =
        messages.sortedWith(
            compareBy<ChatMessage> { parseInstantOrNull(it.createdAt)?.toEpochMilli() ?: Long.MAX_VALUE }
                .thenBy { it.createdAt }
                .thenBy { it.serverId ?: Long.MAX_VALUE }
                .thenBy { it.localOrder }
                .thenBy { it.localId }
        )

    internal fun parseInstantOrNull(rawTimestamp: String): Instant? {
        if (rawTimestamp.isBlank()) return null
        return try {
            OffsetDateTime.parse(rawTimestamp).toInstant()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(rawTimestamp.take(19)).toInstant(ZoneOffset.UTC)
            } catch (_: Exception) {
                null
            }
        }
    }
}
