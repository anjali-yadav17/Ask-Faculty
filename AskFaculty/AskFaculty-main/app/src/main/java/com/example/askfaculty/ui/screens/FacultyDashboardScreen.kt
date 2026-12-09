package com.example.askfaculty.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.askfaculty.data.viewmodel.ChatViewModel
import com.example.askfaculty.data.remote.UserConversationItem
import com.example.askfaculty.ui.theme.ThemeMode

@Composable
fun FacultyDashboardScreen(
    doubts: List<FacultyDoubt>,
    facultyName: String = "",
    employeeId: String = "",
    email: String = "",
    department: String = "",
    subjects: String = "",
    currentUserId: String = "",
    selectedTab: Int = 0,
    onSelectedTabChange: (Int) -> Unit = {},
    chatViewModel: ChatViewModel? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onConversationSelected: (UserConversationItem) -> Unit = {},
    onEditProfile: () -> Unit = {},
    onHelpSupport: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onNotificationsSelected: () -> Unit = {},
    onDoubtSelected: (FacultyDoubt) -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val containerBg = MaterialTheme.colorScheme.background
    val surfaceBg = MaterialTheme.colorScheme.surface
    val chipContainer = MaterialTheme.colorScheme.primaryContainer

    Scaffold(
        containerColor = containerBg,
        bottomBar = {
            NavigationBar(containerColor = surfaceBg) {
                val labels = listOf("Home", "Doubts", "Chats", "Profile")
                val icons = listOf(
                    Icons.Outlined.Home,
                    Icons.Outlined.QuestionAnswer,
                    Icons.Outlined.Chat,
                    Icons.Outlined.Person
                )

                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { onSelectedTabChange(index) },
                        icon = {
                            Icon(icons[index], contentDescription = label)
                        },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = primaryOrange,
                            selectedTextColor = primaryOrange,
                            indicatorColor = chipContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> FacultyHomeContent(
                padding = padding,
                doubts = doubts,
                facultyName = facultyName,
                onViewDoubts = { onSelectedTabChange(1) },
                onNotificationsSelected = onNotificationsSelected,
                onDoubtSelected = onDoubtSelected
            )

            1 -> FacultyDoubtsContent(
                padding = padding,
                doubts = doubts,
                onDoubtSelected = onDoubtSelected
            )

            2 -> {
                val vm = chatViewModel
                if (vm != null && currentUserId.isNotBlank()) {
                    ChatScreen(
                        padding = padding,
                        currentUserId = currentUserId,
                        isFaculty = true,
                        chatViewModel = vm,
                        onConversationSelected = onConversationSelected
                    )
                } else {
                    FacultyChatsContent(padding)
                }
            }

            3 -> FacultyProfileContent(
                padding = padding,
                facultyName = facultyName,
                employeeId = employeeId,
                email = email,
                department = department,
                subjects = subjects,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onEditProfile = onEditProfile,
                onHelpSupport = onHelpSupport,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun FacultyHomeContent(
    padding: PaddingValues,
    doubts: List<FacultyDoubt>,
    facultyName: String,
    onViewDoubts: () -> Unit,
    onNotificationsSelected: () -> Unit,
    onDoubtSelected: (FacultyDoubt) -> Unit
) {
    val total = doubts.size
    val pending = doubts.count { it.status == "Pending" }
    val inProgress = doubts.count { it.status == "In Progress" }
    val answered = doubts.count { it.status == "Answered" }

    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val iconContainer = MaterialTheme.colorScheme.primaryContainer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Good Morning 👋", fontSize = 13.sp, color = textSecondary)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "Hello, ${facultyName.ifBlank { "Professor" }}",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Here's your teaching overview.",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNotificationsSelected) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = primaryOrange)
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(iconContainer, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = "Profile",
                            tint = primaryOrange,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Overview",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FacultyStatCard(
                        "Total Doubts", total.toString(),
                        "All student questions", Modifier.weight(1f)
                    )
                    FacultyStatCard(
                        "Pending", pending.toString(),
                        "Awaiting response", Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FacultyStatCard(
                        "In Progress", inProgress.toString(),
                        "Currently handling", Modifier.weight(1f)
                    )
                    FacultyStatCard(
                        "Answered", answered.toString(),
                        "Resolved questions", Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Recent Doubt Requests",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                TextButton(onClick = onViewDoubts) {
                    Text("View All", color = primaryOrange)
                }
            }
        }

        if (doubts.isEmpty()) {
            item {
                FacultyEmptyState("No doubt requests yet.")
            }
        } else {
            items(doubts.take(3)) { doubt ->
                FacultyDoubtCard(
                    doubt = doubt,
                    onClick = { onDoubtSelected(doubt) }
                )
            }
        }
    }
}

@Composable
private fun FacultyDoubtsContent(
    padding: PaddingValues,
    doubts: List<FacultyDoubt>,
    onDoubtSelected: (FacultyDoubt) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val chipContainer = MaterialTheme.colorScheme.primaryContainer

    val filters = listOf("All", "Pending", "In Progress", "Answered")

    val filteredDoubts = doubts.filter { doubt ->
        val matchesSearch =
            doubt.student.contains(searchQuery, ignoreCase = true) ||
                    doubt.subject.contains(searchQuery, ignoreCase = true) ||
                    doubt.question.contains(searchQuery, ignoreCase = true)

        val matchesFilter =
            selectedFilter == "All" || doubt.status == selectedFilter

        matchesSearch && matchesFilter
    }

    val pending = doubts.count { it.status == "Pending" }
    val inProgress = doubts.count { it.status == "In Progress" }
    val answered = doubts.count { it.status == "Answered" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        Text(
            "Student Doubts",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "Review and manage student questions.",
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(17.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search student, subject or question...", color = textSecondary) },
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

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FacultyMiniCount("Pending", pending)
            FacultyMiniCount("In Progress", inProgress)
            FacultyMiniCount("Answered", answered)
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            filters.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(filter, fontSize = 10.sp)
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

        Text(
            "${filteredDoubts.size} doubts found",
            fontSize = 12.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(10.dp))

        if (filteredDoubts.isEmpty()) {
            FacultyEmptyState(
                if (searchQuery.isNotBlank()) {
                    "No doubts match your search."
                } else {
                    "No doubts in this category."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(filteredDoubts) { doubt ->
                    FacultyDoubtCard(
                        doubt = doubt,
                        onClick = { onDoubtSelected(doubt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FacultyStatCard(
    title: String,
    value: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(13.dp)) {
            Text(title, fontSize = 11.sp, color = textSecondary)
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = primaryOrange
            )
            Spacer(Modifier.height(4.dp))
            Text(description, fontSize = 9.sp, color = textSecondary)
        }
    }
}

@Composable
private fun FacultyMiniCount(
    title: String,
    count: Int
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .background(bg, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            count.toString(),
            color = primaryOrange,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(title, color = textSecondary, fontSize = 9.sp)
    }
}

@Composable
private fun FacultyDoubtCard(
    doubt: FacultyDoubt,
    onClick: () -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    doubt.student,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    fontSize = 14.sp
                )
                FacultyStatusLabel(doubt.status)
            }

            Spacer(Modifier.height(8.dp))

            Text(
                doubt.subject,
                fontSize = 11.sp,
                color = primaryOrange,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                doubt.question,
                fontSize = 12.sp,
                color = textPrimary,
                lineHeight = 18.sp,
                maxLines = 3
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(com.example.askfaculty.utils.TimeUtils.formatDisplayTime(doubt.time), fontSize = 10.sp, color = textSecondary)

                Text(
                    "View Details →",
                    fontSize = 10.sp,
                    color = primaryOrange,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FacultyStatusLabel(status: String) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer

    val background = when (status) {
        "Answered" -> MaterialTheme.colorScheme.tertiaryContainer
        "In Progress" -> MaterialTheme.colorScheme.secondaryContainer
        else -> container
    }

    val foreground = when (status) {
        "Answered" -> MaterialTheme.colorScheme.onTertiaryContainer
        "In Progress" -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> primaryOrange
    }

    Text(
        status,
        modifier = Modifier
            .background(background, RoundedCornerShape(20.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        color = foreground,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun FacultyEmptyState(message: String) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 35.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.QuestionAnswer,
                contentDescription = null,
                tint = primaryOrange,
                modifier = Modifier.size(42.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                message,
                fontSize = 13.sp,
                color = textSecondary
            )
        }
    }
}

@Composable
private fun FacultyChatsContent(padding: PaddingValues) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Student Chats",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Your conversations with students will appear here.",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(90.dp))

        Icon(
            Icons.Outlined.Chat,
            contentDescription = null,
            tint = primaryOrange,
            modifier = Modifier.size(55.dp)
        )

        Spacer(Modifier.height(15.dp))

        Text(
            "No conversations yet",
            fontWeight = FontWeight.SemiBold,
            color = textPrimary
        )

        Spacer(Modifier.height(6.dp))

        Text(
            "Student messages will appear here.",
            fontSize = 13.sp,
            color = textSecondary
        )
    }
}

@Composable
private fun FacultyProfileContent(
    padding: PaddingValues,
    facultyName: String,
    employeeId: String,
    email: String,
    department: String,
    subjects: String,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onEditProfile: () -> Unit,
    onHelpSupport: () -> Unit,
    onSignOut: () -> Unit
) {
    val primaryOrange = MaterialTheme.colorScheme.primary
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val iconBg = MaterialTheme.colorScheme.primaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .size(90.dp)
                .background(iconBg, RoundedCornerShape(30.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Person,
                contentDescription = null,
                tint = primaryOrange,
                modifier = Modifier.size(50.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = facultyName.ifBlank { "Faculty Name" },
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )

        Text(
            text = department.ifBlank { "Department" },
            fontSize = 13.sp,
            color = textSecondary
        )

        Spacer(Modifier.height(18.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Appearance",
                        tint = primaryOrange,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Appearance",
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            fontSize = 15.sp
                        )

                        Text(
                            "Choose system, light, or dark mode",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                ThemeModeSelector(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        FacultyProfileItem("Employee ID", employeeId.ifBlank { "Not available" })
        FacultyProfileItem("Email", email.ifBlank { "Not available" })
        FacultyProfileItem("Department", department.ifBlank { "Not available" })
        FacultyProfileItem("Subjects", subjects.ifBlank { "Not available" })

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = onEditProfile,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Edit Personal Information")
        }

        OutlinedButton(
            onClick = onHelpSupport,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Help and Support")
        }

            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryOrange
            )
        ) {
            Text(
                "Sign Out",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FacultyProfileItem(label: String, value: String) {
    val textPrimary = MaterialTheme.colorScheme.onBackground
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(label, fontSize = 12.sp, color = textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = textPrimary
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = dividerColor)
    }
}
