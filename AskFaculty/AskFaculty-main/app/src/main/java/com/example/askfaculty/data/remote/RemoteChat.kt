package com.example.askfaculty.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteConversation(
    val id: Long,
    @SerialName("student_id")
    val studentId: String,
    @SerialName("faculty_id")
    val facultyId: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("last_message_at")
    val lastMessageAt: String
)

@Serializable
data class RemoteMessage(
    val id: Long,
    @SerialName("conversation_id")
    val conversationId: Long,
    @SerialName("sender_id")
    val senderId: String,
    val content: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("read_at")
    val readAt: String? = null
)