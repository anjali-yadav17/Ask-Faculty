package com.example.askfaculty.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteProfile(
    val id: String = "",
    @SerialName("full_name")
    val fullName: String? = null,
    val email: String? = null,
    val role: String? = null,
    @SerialName("approval_status")
    val approvalStatus: String? = null,
    @SerialName("registration_number")
    val registrationNumber: String? = null,
    val department: String? = null,
    val course: String? = null
)
