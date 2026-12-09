package com.example.askfaculty.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteFacultyApplication(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("employee_id")
    val employeeId: String = "",
    val department: String? = null,
    val subjects: String? = null,
    @SerialName("approval_status")
    val approvalStatus: String = "pending"
)
