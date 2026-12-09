package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class FacultyMember(
    val userId: String,
    val name: String,
    val department: String,
    val subjects: List<String>,
    val email: String,
    val available: Boolean = true,
    val experience: String = "Faculty Member"
)

@Composable
fun FacultyDirectoryScreen(
    faculty: List<FacultyMember> = emptyList(),
    isLoading: Boolean = false,
    errorMessage: String = "",
    onRetry: () -> Unit = {},
    onFacultySelected: (FacultyMember) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDepartment by remember { mutableStateOf("All") }

    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val chipContainer = MaterialTheme.colorScheme.primaryContainer

    val departments = remember(faculty) {
        listOf("All") + faculty
            .map { it.department.ifBlank { "Department not provided" } }
            .distinct()
            .sorted()
    }

    val filteredFaculty = remember(faculty, searchQuery, selectedDepartment) {
        faculty.filter { member ->
            val deptName = member.department.ifBlank { "Department not provided" }
            val matchesSearch =
                member.name.contains(searchQuery, true) ||
                        deptName.contains(searchQuery, true) ||
                        member.subjects.any { it.contains(searchQuery, true) }

            val matchesDepartment =
                selectedDepartment == "All" ||
                        deptName == selectedDepartment

            matchesSearch && matchesDepartment
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        Text(
            "Find Faculty",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "Connect with faculty and clear your doubts.",
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(18.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Search name, department or subject...", color = textSecondary)
            },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = "Search", tint = textSecondary)
            },
            singleLine = true,
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primaryOrange,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = textPrimary,
                unfocusedTextColor = textPrimary
            )
        )

        Spacer(Modifier.height(15.dp))

        Text(
            "Departments",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = textPrimary
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(departments) { department ->
                FilterChip(
                    selected = selectedDepartment == department,
                    onClick = { selectedDepartment = department },
                    label = {
                        Text(department, fontSize = 11.sp)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = chipContainer,
                        selectedLabelColor = primaryOrange,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = textSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryOrange)
                }
            }

            errorMessage.isNotBlank() -> {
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
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryOrange
                            )
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            else -> {
                Text(
                    "${filteredFaculty.size} faculty members found",
                    fontSize = 12.sp,
                    color = textSecondary
                )

                Spacer(Modifier.height(10.dp))

                if (filteredFaculty.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (faculty.isEmpty()) {
                                "No approved faculty members found."
                            } else {
                                "No faculty members found."
                            },
                            color = textSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(
                            items = filteredFaculty,
                            key = { it.userId }
                        ) { member ->
                            FacultyDirectoryCard(
                                faculty = member,
                                onClick = { onFacultySelected(member) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FacultyDirectoryCard(
    faculty: FacultyMember,
    onClick: () -> Unit
) {
    val displayDepartment = faculty.department.ifBlank { "Department not provided" }
    val displaySubjects = faculty.subjects.joinToString("  •  ").ifBlank { "No subjects listed" }

    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val iconContainer = MaterialTheme.colorScheme.primaryContainer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            iconContainer,
                            RoundedCornerShape(15.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        tint = primaryOrange,
                        modifier = Modifier.size(27.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        faculty.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        displayDepartment,
                        fontSize = 11.sp,
                        color = textSecondary
                    )
                }
            }

            Spacer(Modifier.height(13.dp))

            Text(
                "SUBJECTS",
                fontSize = 10.sp,
                color = textSecondary,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                displaySubjects,
                fontSize = 12.sp,
                color = textPrimary,
                lineHeight = 19.sp
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    faculty.email.ifBlank { "No email provided" },
                    fontSize = 11.sp,
                    color = textSecondary
                )

                Text(
                    "View Profile →",
                    fontSize = 11.sp,
                    color = primaryOrange,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
