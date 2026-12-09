package com.example.askfaculty.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.selectAsFlow
import kotlinx.coroutines.flow.Flow
import java.time.Instant

class NotificationRepository(
    private val supabase: SupabaseClient
) {
    private fun currentUserId(): String =
        supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please log in first.")

    suspend fun fetchNotifications(): List<RemoteNotification> {
        val userId = currentUserId()
        return supabase.from("app_notifications")
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<RemoteNotification>()
            .sortedByDescending { it.createdAt }
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    fun observeNotifications(expectedUserId: String): Flow<List<RemoteNotification>> {
        val userId = currentUserId()
        require(userId == expectedUserId) { "Cannot observe another account's notifications." }
        return supabase.from("app_notifications")
            .selectAsFlow(
                primaryKey = RemoteNotification::id,
                filter = FilterOperation("user_id", FilterOperator.EQ, userId)
            )
    }

    suspend fun markAsRead(notificationId: Long) {
        val userId = currentUserId()
        supabase.from("app_notifications").update({
            set("read_at", Instant.now().toString())
        }) {
            filter {
                eq("id", notificationId)
                eq("user_id", userId)
            }
        }
    }

    suspend fun markAllAsRead() {
        val userId = currentUserId()
        supabase.from("app_notifications").update({
            set("read_at", Instant.now().toString())
        }) {
            filter { eq("user_id", userId) }
        }
    }

    suspend fun delete(notificationId: Long) {
        val userId = currentUserId()
        supabase.from("app_notifications").delete {
            filter {
                eq("id", notificationId)
                eq("user_id", userId)
            }
        }
    }

    suspend fun clearAll() {
        val userId = currentUserId()
        supabase.from("app_notifications").delete {
            filter { eq("user_id", userId) }
        }
    }
}
