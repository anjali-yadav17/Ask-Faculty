package com.example.askfaculty

import com.example.askfaculty.data.validation.AttachmentValidator
import com.example.askfaculty.data.validation.ChatBackNavigation
import com.example.askfaculty.data.validation.FacultyRegistrationValidator
import com.example.askfaculty.data.validation.FacultySignupGate
import com.example.askfaculty.data.validation.FacultySignupResult
import com.example.askfaculty.data.validation.NotificationDisplayPolicy
import com.example.askfaculty.data.validation.NotificationStateReducer
import com.example.askfaculty.data.remote.FacultySubjectsParser
import com.example.askfaculty.data.remote.RemoteFacultyMember
import com.example.askfaculty.data.remote.RemoteNotification
import com.example.askfaculty.ui.theme.ThemeMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskFacultyRulesTest {
    @Test
    fun facultyRegistrationRequiresValidFieldsAndConsent() {
        val validInput = FacultyRegistrationValidator.Input(
            fullName = "  Ada Lovelace ",
            email = " ada@example.edu ",
            employeeId = " F-100 ",
            department = "Mathematics",
            subjects = "Algorithms",
            password = "secret1",
            confirmPassword = "secret1",
            termsAccepted = true
        )
        assertNull(FacultyRegistrationValidator.validate(validInput))
        assertEquals(
            "Please accept the Terms and Conditions.",
            FacultyRegistrationValidator.validate(validInput.copy(termsAccepted = false))
        )
        assertEquals(
            "Passwords do not match.",
            FacultyRegistrationValidator.validate(validInput.copy(confirmPassword = "different"))
        )
        assertEquals(
            "Please enter a valid email address.",
            FacultyRegistrationValidator.validate(validInput.copy(email = "invalid-email"))
        )
    }

    @Test
    fun facultySignupRequiresFacultyRoleAndPendingApplication() {
        assertTrue(FacultySignupGate.isVerifiedPendingFaculty("FACULTY", "pending", null))
        assertFalse(FacultySignupGate.isVerifiedPendingFaculty("student", "pending", null))
        assertFalse(FacultySignupGate.isVerifiedPendingFaculty("faculty", "approved", "pending"))
        assertFalse(FacultySignupGate.isVerifiedPendingFaculty("faculty", "pending", "approved"))
        assertEquals(
            FacultySignupResult.EMAIL_CONFIRMATION_REQUIRED,
            FacultySignupResult.forSession(sessionAvailable = false)
        )
        assertEquals(
            FacultySignupResult.VERIFIED_PENDING_APPROVAL,
            FacultySignupResult.forSession(sessionAvailable = true)
        )
    }

    @Test
    fun notificationPreferenceOnlyFiltersDoubtEvents() {
        assertFalse(NotificationDisplayPolicy.shouldShow("new_doubt", doubtUpdatesEnabled = false))
        assertFalse(NotificationDisplayPolicy.shouldShow("doubt_update", doubtUpdatesEnabled = false))
        assertTrue(NotificationDisplayPolicy.shouldShow("chat_message", doubtUpdatesEnabled = false))
        assertTrue(NotificationDisplayPolicy.shouldShow("new_doubt", doubtUpdatesEnabled = true))
    }

    @Test
    fun notificationActionsPreserveExistingReadStateAndRemoveOnlyRequestedRows() {
        val notifications = listOf(
            notification(id = 1L, readAt = null),
            notification(id = 2L, readAt = "already-read")
        )

        val marked = NotificationStateReducer.markAsRead(notifications, 1L, "now")
        assertEquals("now", marked[0].readAt)
        assertEquals("already-read", marked[1].readAt)

        val allRead = NotificationStateReducer.markAllAsRead(marked, "later")
        assertEquals("now", allRead[0].readAt)
        assertEquals("already-read", allRead[1].readAt)
        assertEquals(listOf(2L), NotificationStateReducer.delete(allRead, 1L).map { it.id })
        assertTrue(NotificationStateReducer.clear().isEmpty())
    }

    private fun notification(id: Long, readAt: String?) = RemoteNotification(
        id = id,
        userId = "user-id",
        eventType = "chat_message",
        title = "Title",
        body = "Body",
        createdAt = "2026-12-01T00:00:00Z",
        readAt = readAt
    )

    @Test
    fun attachmentValidationChecksMimeAndBounds() {
        assertEquals("pdf", AttachmentValidator.extensionFor("application/pdf"))
        assertNull(AttachmentValidator.validate("image/jpeg", AttachmentValidator.MAX_BYTES))
        assertTrue(AttachmentValidator.validate("text/plain", 12L) != null)
        assertTrue(AttachmentValidator.validate("image/png", -1L) != null)
        assertTrue(AttachmentValidator.validate("image/png", AttachmentValidator.MAX_BYTES + 1L) != null)
    }

    @Test
    fun themeAndChatNavigationRestoreExpectedModesAndDestinations() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStoredValue(null))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStoredValue("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStoredValue("unknown"))
        assertEquals("student_faculty_profile", ChatBackNavigation.destination(false, true))
        assertEquals("dashboard", ChatBackNavigation.destination(false, false))
        assertEquals("faculty_dashboard", ChatBackNavigation.destination(true, true))
    }

    @Test
    fun facultySubjectsParserAndRemoteMemberDecodeStringAndArrayFormats() {
        val json = Json { ignoreUnknownKeys = true }

        val fromString = json.decodeFromString<RemoteFacultyMember>(
            """{"user_id":"fac-1","full_name":"Komal Singh","department":"Computer Science","subjects":"Data Structures, Algorithms, DBMS","email":"komal@example.edu"}"""
        )
        assertEquals("fac-1", fromString.effectiveUserId)
        assertEquals(listOf("Data Structures", "Algorithms", "DBMS"), fromString.subjects)

        val fromArray = json.decodeFromString<RemoteFacultyMember>(
            """{"id":"fac-2","full_name":"Ada Lovelace","subjects":["Operating Systems","Computer Networks"]}"""
        )
        assertEquals("fac-2", fromArray.effectiveUserId)
        assertEquals(listOf("Operating Systems", "Computer Networks"), fromArray.subjects)

        val fromNull = json.decodeFromString<RemoteFacultyMember>(
            """{"id":"fac-3","full_name":"Grace Hopper","subjects":null}"""
        )
        assertNull(fromNull.subjects)

        assertEquals(listOf("Java", "DBMS"), FacultySubjectsParser.parse("Java; DBMS\nJava"))
        assertTrue(FacultySubjectsParser.parse("   ").isEmpty())
        assertEquals(listOf("OS", "CN"), FacultySubjectsParser.parseList(listOf("OS, CN", "OS")))
    }
}
