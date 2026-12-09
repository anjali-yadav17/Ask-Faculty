package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.askfaculty.utils.TimeUtils

@Composable
fun FacultyDoubtDetailsScreen(
    studentName: String,
    subject: String,
    question: String,
    submittedTime: String,
    initialStatus: String,
    initialResponse: String,
    attachmentPath: String? = null,
    onBack: () -> Unit,
    onDoubtUpdated: (String, String, (String?) -> Unit) -> Unit,
    onOpenAttachment: () -> Unit = {}
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val iconBg = MaterialTheme.colorScheme.primaryContainer

    var status by remember(studentName, question) {
        mutableStateOf(initialStatus)
    }

    var response by remember(studentName, question) {
        mutableStateOf(initialResponse)
    }

    var submittedResponse by remember(studentName, question) {
        mutableStateOf(initialResponse)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }
    var isSaving by remember { mutableStateOf(false) }

    fun saveDoubt(nextStatus: String, nextResponse: String) {
        if (isSaving) return
        isSaving = true
        errorMessage = ""
        onDoubtUpdated(nextStatus, nextResponse) { error ->
            isSaving = false
            if (error == null) {
                status = nextStatus
                submittedResponse = nextResponse
                response = ""
            } else {
                errorMessage = error
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(primaryOrange)
        ) {
            Spacer(
                modifier = Modifier.statusBarsPadding()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Text(
                    "Doubt Details",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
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
                colors = CardDefaults.cardColors(
                    containerColor = cardBg
                )
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    iconBg,
                                    RoundedCornerShape(15.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = primaryOrange
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                studentName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = textPrimary
                            )
                            Text(
                                "Student",
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }

                        Text(
                            status,
                            color = if (status == "Answered") {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                primaryOrange
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .background(
                                    if (status == "Answered") {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        iconBg
                                    },
                                    RoundedCornerShape(20.dp)
                                )
                                .padding(
                                    horizontal = 10.dp,
                                    vertical = 6.dp
                                )
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(15.dp))

                    Text(
                        "SUBJECT",
                        fontSize = 11.sp,
                        color = textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        subject,
                        fontSize = 15.sp,
                        color = primaryOrange,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(18.dp))

                    Text(
                        "STUDENT'S QUESTION",
                        fontSize = 11.sp,
                        color = textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        question,
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = textPrimary
                    )

                    Spacer(Modifier.height(15.dp))

                    Text(
                        "Submitted ${TimeUtils.formatDisplayTime(submittedTime)}",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }
            }

            if (!attachmentPath.isNullOrBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = cardBg
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Student Attachment",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        Text(
                            "The student attached a file with this doubt.",
                            fontSize = 13.sp,
                            color = textSecondary
                        )

                        Button(
                            onClick = onOpenAttachment,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryOrange
                            )
                        ) {
                            Text("Open Attachment")
                        }
                    }
                }
            }

            if (status == "Pending") {
                Button(
                    onClick = {
                        saveDoubt("In Progress", submittedResponse)
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryOrange
                    )
                ) {
                    Text(
                        "Accept Doubt",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = cardBg
                )
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        "Your Response",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Spacer(Modifier.height(12.dp))

                    if (submittedResponse.isNotEmpty()) {
                        Text(
                            submittedResponse,
                            color = textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    if (status != "Answered") {
                        OutlinedTextField(
                            value = response,
                            onValueChange = {
                                response = it
                                errorMessage = ""
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 130.dp),
                            placeholder = {
                                Text("Write your explanation or answer...", color = textSecondary)
                            },
                            shape = RoundedCornerShape(12.dp),
                            minLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = primaryOrange,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            )
                        )

                        if (errorMessage.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (response.isBlank()) {
                                    errorMessage = "Please write a response first."
                                } else {
                                    saveDoubt("Answered", response.trim())
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryOrange
                            )
                        ) {
                            Text("Send Response")
                        }
                    } else {
                        Text(
                            "This doubt has been answered.",
                            color = MaterialTheme.colorScheme.tertiary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
