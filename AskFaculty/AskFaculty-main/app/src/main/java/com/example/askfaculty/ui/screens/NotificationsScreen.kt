package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.askfaculty.data.remote.RemoteNotification
import com.example.askfaculty.data.viewmodel.NotificationViewModel
import com.example.askfaculty.data.validation.NotificationDisplayPolicy
import com.example.askfaculty.utils.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    userId: String,
    viewModel: NotificationViewModel,
    onBack: () -> Unit,
    onNotificationSelected: (RemoteNotification) -> Unit
) {
    val context = LocalContext.current
    val showDoubtNotifications = remember(userId) {
        context.getSharedPreferences("askfaculty_preferences", android.content.Context.MODE_PRIVATE)
            .getBoolean("doubt_notifications_enabled", true)
    }
    val notifications by viewModel.notifications.collectAsState()
    val visibleNotifications = notifications.filter {
        NotificationDisplayPolicy.shouldShow(it.eventType, showDoubtNotifications)
    }
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val isWorking by viewModel.isWorking.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(userId) {
        if (userId.isNotBlank()) viewModel.observe(userId)
    }
    DisposableEffect(userId) {
        onDispose { viewModel.stopObserving() }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear notifications?") },
            text = { Text("This removes all notifications from your account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearAll()
                    }
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.markAllAsRead() },
                        enabled = visibleNotifications.any { it.readAt == null } && !isWorking
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Mark all as read")
                    }
                    IconButton(
                        onClick = { confirmClear = true },
                        enabled = visibleNotifications.isNotEmpty() && !isWorking
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear notifications")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when {
            isLoading && visibleNotifications.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            error.isNotBlank() && visibleNotifications.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.observe(userId) }) { Text("Retry") }
                }
            }
            visibleNotifications.isEmpty() && notifications.isNotEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Doubt updates are hidden by your notification preferences.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            visibleNotifications.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("You're all caught up", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Updates about doubts and chats will appear here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if (error.isNotBlank()) {
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visibleNotifications, key = { it.id }) { item ->
                            NotificationCard(
                                item = item,
                                onClick = {
                                    if (item.readAt == null) viewModel.markAsRead(item.id)
                                    onNotificationSelected(item)
                                },
                                onDelete = { viewModel.delete(item.id) },
                                isWorking = isWorking
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: RemoteNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    isWorking: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !isWorking, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (item.readAt == null) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(10.dp)
                    .background(
                        if (item.readAt == null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        CircleShape
                    )
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(item.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    TimeUtils.formatDisplayTime(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, enabled = !isWorking) {
                Icon(Icons.Default.Delete, contentDescription = "Delete notification")
            }
        }
    }
}
