package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.askfaculty.utils.TimeUtils

@Composable
fun StudentDoubtDetailsScreen(
    doubt: FacultyDoubt,
    onBack: () -> Unit,
    onOpenAttachment: () -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(primaryOrange)
                .statusBarsPadding()
                .height(58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }

            Text(
                text = "Doubt Details",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SUBJECT",
                        fontSize = 11.sp,
                        color = textSecondary
                    )

                    Text(
                        text = doubt.subject,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryOrange
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Text(
                        text = "YOUR QUESTION",
                        fontSize = 11.sp,
                        color = textSecondary
                    )

                    Text(
                        text = doubt.question,
                        fontSize = 15.sp,
                        color = textPrimary,
                        lineHeight = 23.sp
                    )

                    Text(
                        text = "Submitted ${TimeUtils.formatDisplayTime(doubt.time)}",
                        fontSize = 11.sp,
                        color = textSecondary
                    )
                }
            }

            if (!doubt.attachmentUri.isNullOrBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your Attachment", fontWeight = FontWeight.Bold, color = textPrimary)
                        Button(onClick = onOpenAttachment, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Attachment")
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Current Status",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Text(
                        text = doubt.status,
                        color = when (doubt.status.lowercase()) {
                            "answered" -> MaterialTheme.colorScheme.tertiary
                            "in progress" -> MaterialTheme.colorScheme.secondary
                            else -> primaryOrange
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Faculty Response",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Text(
                        text = if (doubt.response.isBlank()) {
                            "Your faculty has not responded yet. Check back later."
                        } else {
                            doubt.response
                        },
                        fontSize = 14.sp,
                        color = textSecondary,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}
