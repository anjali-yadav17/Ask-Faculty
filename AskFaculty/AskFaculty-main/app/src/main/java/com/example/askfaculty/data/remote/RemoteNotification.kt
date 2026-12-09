package com.example.askfaculty.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteNotification(
    val id: Long,
    @SerialName("user_id")
    val userId: String,
    @SerialName("event_type")
    val eventType: String,
    val title: String,
    val body: String,
    @SerialName("related_doubt_id")
    val relatedDoubtId: Long? = null,
    @SerialName("related_conversation_id")
    val relatedConversationId: Long? = null,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("read_at")
    val readAt: String? = null
)
