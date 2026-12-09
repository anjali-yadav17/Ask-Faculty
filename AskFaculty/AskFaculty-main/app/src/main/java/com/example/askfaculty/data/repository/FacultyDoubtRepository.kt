package com.example.askfaculty.data.repository

import android.content.Context
import android.net.Uri
import com.example.askfaculty.data.local.FacultyDoubtDao
import com.example.askfaculty.data.remote.RemoteDoubtInsert
import com.example.askfaculty.data.remote.RemoteFacultyDoubt
import com.example.askfaculty.data.remote.RemoteProfile
import com.example.askfaculty.data.validation.AttachmentValidator
import com.example.askfaculty.data.remote.SupabaseClient
import com.example.askfaculty.ui.screens.FacultyDoubt
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.selectAsFlow
import io.github.jan.supabase.storage.UploadStatus
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.uploadAsFlow
import io.ktor.http.ContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

class FacultyDoubtRepository(
    private val dao: FacultyDoubtDao
) {
    private val supabase get() = SupabaseClient.client

    val allDoubts: Flow<List<FacultyDoubt>> = dao.getAllDoubts()

    suspend fun insertDoubt(doubt: FacultyDoubt) {
        dao.insertDoubt(doubt)
    }

    suspend fun updateDoubt(doubt: FacultyDoubt) {
        dao.updateDoubt(doubt)
    }

    suspend fun deleteDoubt(doubt: FacultyDoubt) {
        dao.deleteDoubt(doubt)
    }

    private suspend fun currentActor(): Pair<String, String> {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")
        val profile = supabase.from("profiles").select {
            filter { eq("id", userId) }
        }.decodeSingle<RemoteProfile>()
        val role = profile.role?.trim()?.lowercase().orEmpty()
        if (role !in setOf("student", "faculty")) {
            throw IllegalStateException("Your account role could not be verified.")
        }
        return userId to role
    }

    suspend fun submitDoubtToCloud(
        facultyId: String,
        subject: String,
        question: String,
        attachmentUrl: String? = null
    ) {
        val (userId, role) = currentActor()
        check(role == "student") { "Only student accounts can submit doubts." }
        require(facultyId.isNotBlank()) { "Select a faculty member first." }

        val profile = supabase.from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle<RemoteProfile>()

        supabase.from("faculty_doubts").insert(
            RemoteDoubtInsert(
                studentId = userId,
                studentName = profile.fullName.orEmpty(),
                facultyId = facultyId,
                subject = subject,
                question = question,
                attachmentUrl = attachmentUrl
            )
        )
    }

    suspend fun fetchCloudDoubts(): List<RemoteFacultyDoubt> {
        val (userId, role) = currentActor()
        val ownerColumn = if (role == "faculty") "faculty_id" else "student_id"
        return supabase.from("faculty_doubts")
            .select {
                filter {
                    eq(ownerColumn, userId)
                }
            }
            .decodeList<RemoteFacultyDoubt>()
    }

    suspend fun fetchCloudDoubt(id: Long): RemoteFacultyDoubt? {
        val (userId, role) = currentActor()
        val ownerColumn = if (role == "faculty") "faculty_id" else "student_id"
        return supabase.from("faculty_doubts").select {
            filter {
                eq("id", id)
                eq(ownerColumn, userId)
            }
        }.decodeList<RemoteFacultyDoubt>().firstOrNull()
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    fun observeCloudDoubts(): Flow<List<RemoteFacultyDoubt>> = flow {
        val (userId, role) = currentActor()
        val ownerColumn = if (role == "faculty") "faculty_id" else "student_id"
        emitAll(
            supabase.from("faculty_doubts")
                .selectAsFlow(
                    primaryKey = RemoteFacultyDoubt::id,
                    filter = FilterOperation(ownerColumn, FilterOperator.EQ, userId)
                )
        )
    }

    suspend fun updateCloudDoubt(
        id: Long,
        status: String,
        response: String
    ) {
        val (facultyId, role) = currentActor()
        check(role == "faculty") { "Only faculty accounts can respond to doubts." }
        supabase.from("faculty_doubts").update({
            set("status", status)
            set("response", response)
        }) {
            filter {
                eq("id", id)
                eq("faculty_id", facultyId)
            }
        }
    }

    suspend fun uploadAttachment(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): String {
        val (userId, role) = currentActor()
        check(role == "student") { "Only students can upload doubt attachments." }

        val mimeType = context.contentResolver.getType(uri)
            ?: throw IllegalArgumentException("Unsupported file type.")
        val extension = AttachmentValidator.extensionFor(mimeType)
            ?: throw IllegalArgumentException("Only JPG, PNG, WEBP and PDF files are allowed.")

        val descriptorSize = context.contentResolver
            .openAssetFileDescriptor(uri, "r")
            ?.use { it.length }
            ?: -1L
        val fileSize = if (descriptorSize >= 0L) {
            descriptorSize
        } else {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (sizeIndex >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                    cursor.getLong(sizeIndex)
                } else {
                    -1L
                }
            } ?: -1L
        }
        val validationError = AttachmentValidator.validate(mimeType, fileSize)
        require(validationError == null) { validationError.orEmpty() }

        val filePath = "$userId/${UUID.randomUUID()}.$extension"
        var uploaded = false

        supabase.storage.from("doubt-attachments")
            .uploadAsFlow(path = filePath, uri = uri) {
                upsert = false
                contentType = ContentType.parse(mimeType)
            }
            .collect { status ->
                when (status) {
                    is UploadStatus.Progress -> {
                        if (status.contentLength > 0L) {
                            onProgress(
                                (status.totalBytesSend.toFloat() / status.contentLength)
                                    .coerceIn(0f, 1f)
                            )
                        }
                    }
                    is UploadStatus.Success -> {
                        uploaded = true
                        onProgress(1f)
                    }
                }
            }

        check(uploaded) { "Upload did not complete." }
        return filePath
    }

    suspend fun getAttachmentSignedUrl(path: String): String {
        return supabase.storage
            .from("doubt-attachments")
            .createSignedUrl(
                path = path,
                expiresIn = 10.minutes
            )
    }
}
