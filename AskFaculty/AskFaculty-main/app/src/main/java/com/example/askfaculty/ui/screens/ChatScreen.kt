package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.askfaculty.data.remote.UserConversationItem
import com.example.askfaculty.data.viewmodel.ChatViewModel

@Composable
fun ChatScreen(
    padding: PaddingValues,
    currentUserId: String,
    isFaculty: Boolean,
    chatViewModel: ChatViewModel,
    onConversationSelected: (UserConversationItem) -> Unit
) {
    val conversations by chatViewModel.userConversations.collectAsStateWithLifecycle()
    val isLoading by chatViewModel.isConversationsLoading.collectAsStateWithLifecycle()
    val errorMessage by chatViewModel.conversationsError.collectAsStateWithLifecycle()

    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    LaunchedEffect(currentUserId, isFaculty) {
        if (currentUserId.isNotBlank()) {
            chatViewModel.loadUserConversations(currentUserId, isFaculty)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(padding)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        Text(
            "Chats",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Spacer(Modifier.height(5.dp))

        Text(
            if (isFaculty) "Conversations with your students." else "Conversations with your faculty.",
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(18.dp))

        if (errorMessage.isNotBlank() && conversations.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { chatViewModel.loadUserConversations(currentUserId, isFaculty) }
                    ) {
                        Text(
                            "Retry",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        when {
            isLoading && conversations.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryOrange)
                }
            }

            errorMessage.isNotBlank() && conversations.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            errorMessage,
                            color = textSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                chatViewModel.loadUserConversations(currentUserId, isFaculty)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryOrange
                            )
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            conversations.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Chat,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "No conversations yet.",
                            color = textSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(
                        items = conversations,
                        key = { it.conversationId }
                    ) { item ->
                        ConversationCard(
                            item = item,
                            onClick = { onConversationSelected(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationCard(
    item: UserConversationItem,
    onClick: () -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val avatarBg = MaterialTheme.colorScheme.primaryContainer
    val cardBg = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.otherUserName.split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
                        .take(2)
                        .joinToString("")
                        .ifBlank { "?" },
                    color = primaryOrange,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.otherUserName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = com.example.askfaculty.utils.TimeUtils.formatShortTime(item.lastMessageTime),
                        fontSize = 11.sp,
                        color = textSecondary
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = item.lastMessage,
                    fontSize = 13.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
