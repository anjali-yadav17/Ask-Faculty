package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MyDoubtsScreen(
    padding: PaddingValues,
    doubts: List<FacultyDoubt>,
    onDoubtSelected: (FacultyDoubt) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }

    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    val filters = listOf("All", "Pending", "In Progress", "Answered")

    val filteredDoubts = if (selectedFilter == "All") {
        doubts
    } else {
        doubts.filter { it.status.equals(selectedFilter, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(padding)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        Text(
            text = "My Doubts",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Text(
            text = "Manage your academic questions",
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            filters.forEach { filter ->
                val selected = selectedFilter == filter

                Surface(
                    modifier = Modifier
                        .clickable { selectedFilter = filter },
                    shape = CircleShape,
                    color = if (selected) primaryOrange else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = filter,
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 11.dp
                        ),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else textPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (filteredDoubts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (doubts.isEmpty()) "No doubts submitted yet" else "No ${selectedFilter.lowercase()} doubts",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "Your submitted questions will appear here.",
                        fontSize = 13.sp,
                        color = textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    items = filteredDoubts,
                    key = { "${it.student}_${it.question}" }
                ) { doubt ->
                    MyDoubtCard(
                        doubt = doubt,
                        onClick = { onDoubtSelected(doubt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MyDoubtCard(
    doubt: FacultyDoubt,
    onClick: () -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surfaceVariant
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    val statusColor = when (doubt.status.lowercase()) {
        "answered" -> MaterialTheme.colorScheme.tertiary
        "in progress" -> MaterialTheme.colorScheme.secondary
        else -> primaryOrange
    }

    val statusBackground = when (doubt.status.lowercase()) {
        "answered" -> MaterialTheme.colorScheme.tertiaryContainer
        "in progress" -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = doubt.subject,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = primaryOrange,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = CircleShape,
                    color = statusBackground
                ) {
                    Text(
                        text = doubt.status,
                        modifier = Modifier.padding(
                            horizontal = 11.dp,
                            vertical = 7.dp
                        ),
                        fontSize = 9.sp,
                        color = statusColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = doubt.question,
                fontSize = 12.sp,
                color = textPrimary,
                lineHeight = 18.sp,
                maxLines = 2
            )

            if (doubt.response.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = "Faculty response",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )

                Text(
                    text = doubt.response,
                    fontSize = 12.sp,
                    color = textSecondary,
                    lineHeight = 18.sp
                )
            }

            Text(
                text = "${com.example.askfaculty.utils.TimeUtils.formatDisplayTime(doubt.time)}  •  Tap to view details",
                fontSize = 10.sp,
                color = textSecondary
            )
        }
    }
}
