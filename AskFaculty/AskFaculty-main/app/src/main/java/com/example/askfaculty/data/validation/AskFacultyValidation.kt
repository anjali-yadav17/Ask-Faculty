package com.example.askfaculty.data.validation

object FacultyRegistrationValidator {
    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    data class Input(
        val fullName: String,
        val email: String,
        val employeeId: String,
        val department: String,
        val subjects: String,
        val password: String,
        val confirmPassword: String,
        val termsAccepted: Boolean
    )

    fun validate(input: Input, requireTerms: Boolean = true): String? = when {
        input.fullName.trim().isBlank() -> "Please enter your full name."
        input.email.trim().isBlank() -> "Please enter your college email."
        !emailPattern.matches(input.email.trim()) -> "Please enter a valid email address."
        input.employeeId.trim().isBlank() -> "Please enter your employee ID."
        input.department.trim().isBlank() -> "Please select or enter your department."
        input.subjects.trim().isBlank() -> "Please enter the subjects you teach."
        input.password.length < 6 -> "Password must contain at least 6 characters."
        input.confirmPassword != input.password -> "Passwords do not match."
        requireTerms && !input.termsAccepted -> "Please accept the Terms and Conditions."
        else -> null
    }
}

object AttachmentValidator {
    const val MAX_BYTES = 10L * 1024L * 1024L

    private val extensionsByMimeType = mapOf(
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "application/pdf" to "pdf"
    )

    fun extensionFor(mimeType: String?): String? =
        mimeType?.substringBefore(";")?.trim()?.lowercase()?.let(extensionsByMimeType::get)

    fun validate(mimeType: String?, sizeBytes: Long): String? = when {
        extensionFor(mimeType) == null ->
            "Only JPG, PNG, WEBP and PDF files are allowed."
        sizeBytes < 0L -> "Unable to determine file size for this document."
        sizeBytes == 0L -> "The selected file is empty."
        sizeBytes > MAX_BYTES -> "File size must be 10 MB or less."
        else -> null
    }
}

enum class FacultySignupResult {
    EMAIL_CONFIRMATION_REQUIRED,
    VERIFIED_PENDING_APPROVAL;

    companion object {
        fun forSession(sessionAvailable: Boolean): FacultySignupResult =
            if (sessionAvailable) VERIFIED_PENDING_APPROVAL else EMAIL_CONFIRMATION_REQUIRED
    }
}

object FacultySignupGate {
    fun isVerifiedPendingFaculty(
        role: String?,
        applicationStatus: String?,
        profileStatus: String?
    ): Boolean =
        role.equals("faculty", ignoreCase = true) &&
            applicationStatus.equals("pending", ignoreCase = true) &&
            !profileStatus.equals("approved", ignoreCase = true)
}

object NotificationDisplayPolicy {
    fun shouldShow(eventType: String, doubtUpdatesEnabled: Boolean): Boolean =
        doubtUpdatesEnabled || eventType !in setOf("new_doubt", "doubt_update")
}

object NotificationStateReducer {
    fun markAsRead(items: List<com.example.askfaculty.data.remote.RemoteNotification>, id: Long, readAt: String) =
        items.map { if (it.id == id && it.readAt == null) it.copy(readAt = readAt) else it }

    fun markAllAsRead(items: List<com.example.askfaculty.data.remote.RemoteNotification>, readAt: String) =
        items.map { if (it.readAt == null) it.copy(readAt = readAt) else it }

    fun delete(items: List<com.example.askfaculty.data.remote.RemoteNotification>, id: Long) =
        items.filterNot { it.id == id }

    fun clear() = emptyList<com.example.askfaculty.data.remote.RemoteNotification>()
}

object ChatBackNavigation {
    fun destination(isFaculty: Boolean, openedFromFacultyProfile: Boolean = false): String = when {
        isFaculty -> "faculty_dashboard"
        openedFromFacultyProfile -> "student_faculty_profile"
        else -> "dashboard"
    }
}
