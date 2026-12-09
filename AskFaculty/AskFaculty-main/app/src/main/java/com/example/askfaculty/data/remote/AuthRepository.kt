package com.example.askfaculty.data.remote

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import com.example.askfaculty.data.validation.FacultyRegistrationValidator
import com.example.askfaculty.data.validation.FacultySignupGate
import com.example.askfaculty.data.validation.FacultySignupResult
import kotlinx.coroutines.CancellationException
import io.ktor.client.call.body
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class FacultyLoginRequest(
    val employeeId: String,
    val password: String
)

@Serializable
private data class FacultyLoginResponse(
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("refresh_token")
    val refreshToken: String
)

@Serializable
private data class ProfileNameUpdate(
    @SerialName("full_name")
    val fullName: String
)

class AuthRepository {

    private val supabase get() = SupabaseClient.client

    val sessionStatus: StateFlow<SessionStatus>
        get() = supabase.auth.sessionStatus

    suspend fun awaitInitialization() {
        supabase.auth.awaitInitialization()
    }

    fun currentSessionOrNull() = supabase.auth.currentSessionOrNull()

    fun currentUserOrNull() = supabase.auth.currentUserOrNull()

    suspend fun signUp(
        fullName: String,
        email: String,
        password: String,
        registrationNumber: String,
        department: String,
        course: String
    ) {
        supabase.auth.signUpWith(
            provider = Email,
            redirectUrl = "com.example.askfaculty://login-callback"
        ) {
            this.email = email
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName)
                put("registration_number", registrationNumber)
                put("department", department)
                put("course", course)
                put("role", "student")
                put("user_type", "student")
            }
        }
    }

    suspend fun signUpFaculty(
        fullName: String,
        email: String,
        password: String,
        employeeId: String,
        department: String,
        subjects: String
    ): FacultySignupResult {
        val validationError = FacultyRegistrationValidator.validate(
            FacultyRegistrationValidator.Input(
                fullName = fullName,
                email = email,
                employeeId = employeeId,
                department = department,
                subjects = subjects,
                password = password,
                confirmPassword = password,
                termsAccepted = true
            ),
            requireTerms = false
        )
        require(validationError == null) { validationError.orEmpty() }

        supabase.auth.signUpWith(
            provider = Email,
            redirectUrl = "com.example.askfaculty://login-callback"
        ) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName.trim())
                put("employee_id", employeeId.trim())
                put("department", department.trim())
                put("subjects", subjects.trim())
                put("role", "faculty")
                put("user_type", "faculty")
            }
        }

        val userId = supabase.auth.currentUserOrNull()?.id
            ?: return FacultySignupResult.forSession(sessionAvailable = false)

        try {
            val profile = fetchCurrentProfile()
            val application = fetchFacultyApplication()
            check(profile.id == userId && profile.role.equals("faculty", ignoreCase = true)) {
                "The account was created, but its faculty profile could not be verified. Contact your administrator before trying again."
            }
            check(application.userId == userId && application.employeeId.trim() == employeeId.trim()) {
                "The account was created, but its faculty application does not match your submitted details. Contact your administrator before trying again."
            }
            check(
                FacultySignupGate.isVerifiedPendingFaculty(
                    role = profile.role,
                    applicationStatus = application.approvalStatus,
                    profileStatus = profile.approvalStatus
                )
            ) {
                "The account was created, but its role or approval state is not a pending faculty application. Contact your administrator before trying again."
            }
        } catch (e: CancellationException) {
            runCatching { signOut() }
            throw e
        } catch (e: Exception) {
            runCatching { signOut() }
            if (e.message?.startsWith("The account was created,") == true) throw e
            throw IllegalStateException(
                "The account may have been created, but faculty profile/application provisioning could not be verified. Do not register again until an administrator checks the account.",
                e
            )
        }

        try {
            signOut()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw IllegalStateException(
                "Your faculty application was verified, but sign-out failed. Close the app and sign in only after checking the account status.",
                e
            )
        }
        return FacultySignupResult.forSession(sessionAvailable = true)
    }

    suspend fun signIn(
        email: String,
        password: String
    ) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    suspend fun signInFaculty(
        employeeId: String,
        password: String
    ) {
        val response = supabase.functions.invoke(
            function = "faculty-login",
            body = FacultyLoginRequest(
                employeeId = employeeId,
                password = password
            )
        )

        val session = response.body<FacultyLoginResponse>()

        supabase.auth.importAuthToken(
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            retrieveUser = true
        )
    }

    suspend fun fetchFacultyProfile(): RemoteProfile {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")

        return supabase.from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle()
    }

    suspend fun fetchCurrentProfile(): RemoteProfile {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")

        return supabase.from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle()
    }

    suspend fun fetchFacultyApplication(): RemoteFacultyApplication {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")

        return supabase.from("faculty_applications")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeSingle()
    }

    suspend fun updateCurrentProfileName(fullName: String): RemoteProfile {
        if (fullName.isBlank()) {
            throw IllegalArgumentException("Name cannot be empty.")
        }

        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")

        supabase.from("profiles").update(
            ProfileNameUpdate(fullName.trim())
        ) {
            filter {
                eq("id", userId)
            }
        }

        return fetchCurrentProfile()
    }

    suspend fun updateCurrentPassword(newPassword: String) {
        if (newPassword.isBlank()) {
            throw IllegalArgumentException("Password cannot be empty.")
        }

        supabase.auth.updateUser {
            password = newPassword
        }
    }

    suspend fun fetchApprovedFaculty(): List<RemoteFacultyMember> {
        val baseMembers = try {
            supabase.from("approved_faculty")
                .select()
                .decodeList<RemoteFacultyMember>()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            supabase.from("profiles")
                .select {
                    filter {
                        eq("role", "faculty")
                        eq("approval_status", "approved")
                    }
                }
                .decodeList<RemoteFacultyMember>()
        }

        val normalizedMembers = baseMembers.map { member ->
            member.copy(subjects = FacultySubjectsParser.parseList(member.subjects.orEmpty()))
        }

        val missingIds = normalizedMembers
            .filter { it.effectiveUserId.isNotBlank() && (it.subjects.isNullOrEmpty() || it.department.isNullOrBlank()) }
            .map { it.effectiveUserId }
            .distinct()

        if (missingIds.isEmpty()) {
            return normalizedMembers
        }

        val applicationsByUserId = try {
            supabase.from("faculty_applications")
                .select {
                    filter {
                        isIn("user_id", missingIds)
                    }
                }
                .decodeList<RemoteFacultyApplication>()
                .associateBy { it.userId }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }

        if (applicationsByUserId.isEmpty()) {
            return normalizedMembers
        }

        return normalizedMembers.map { member ->
            val application = applicationsByUserId[member.effectiveUserId]
            if (application == null) {
                member
            } else {
                val resolvedSubjects = if (member.subjects.isNullOrEmpty()) {
                    FacultySubjectsParser.parse(application.subjects)
                } else {
                    member.subjects
                }
                val resolvedDepartment = if (member.department.isNullOrBlank()) {
                    application.department
                } else {
                    member.department
                }
                member.copy(
                    department = resolvedDepartment,
                    subjects = resolvedSubjects
                )
            }
        }
    }

    suspend fun requestPasswordReset(email: String) {
        val normalizedEmail = email.trim().lowercase()
        require(normalizedEmail.isNotBlank()) { "Email address cannot be empty." }
        supabase.auth.resetPasswordForEmail(
            email = normalizedEmail,
            redirectUrl = "com.example.askfaculty://login-callback"
        )
    }

    suspend fun signOut() {
        supabase.auth.signOut()
    }
}
