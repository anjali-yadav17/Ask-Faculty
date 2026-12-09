package com.example.askfaculty.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(
    onBack: () -> Unit,
    onContactSupport: () -> Unit
) {
    val faqs = listOf(
        "How do I submit a doubt?" to
                "Open Ask Doubt, select the subject, enter your question and submit it.",

        "How can I track my doubts?" to
                "Open My Doubts to view your submitted questions and their current status.",

        "How will I receive a faculty response?" to
                "Faculty members can review your questions and submit their responses.",

        "How can I change my password?" to
                "Go to Profile, open Settings, select Change Password and enter your new password.",

        "Why is my faculty account pending?" to
                "Faculty registrations require administrator verification before login is approved."
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Help and Support",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Frequently Asked Questions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Find answers to common questions about AskFaculty.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            faqs.forEach { faq ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            faq.first,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            faq.second,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onContactSupport,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Contact Support")
            }
        }
    }
}
