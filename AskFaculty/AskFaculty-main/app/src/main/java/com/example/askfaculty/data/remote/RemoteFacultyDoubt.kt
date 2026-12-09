
package com.example.askfaculty.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteFacultyDoubt(
    val id: Long,
    @SerialName("student_id")
    val studentId: String = "",
    @SerialName("student_name")
    val studentName: String = "",
    @SerialName("faculty_id")
    val facultyId: String? = null,
    val subject: String = "",
    val question: String = "",
    val status: String = "Pending",
    val response: String = "",
    @SerialName("attachment_url")
    val attachmentUrl: String? = null,
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class RemoteDoubtInsert(
    @SerialName("student_id")
    val studentId: String,
    @SerialName("student_name")
    val studentName: String,
    @SerialName("faculty_id")
    val facultyId: String,
    val subject: String,
    val question: String,
    val status: String = "Pending",
    val response: String = "",
    @SerialName("attachment_url")
    val attachmentUrl: String? = null
)
