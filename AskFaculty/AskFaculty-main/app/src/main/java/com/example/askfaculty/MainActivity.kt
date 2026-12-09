package com.example.askfaculty

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import com.example.askfaculty.data.local.AskFacultyDatabase
import com.example.askfaculty.data.remote.AuthRepository
import com.example.askfaculty.data.remote.ChatRepository
import com.example.askfaculty.data.validation.ChatBackNavigation
import com.example.askfaculty.data.remote.RemoteFacultyApplication
import com.example.askfaculty.data.remote.RemoteProfile
import com.example.askfaculty.data.remote.NotificationRepository
import com.example.askfaculty.data.remote.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import com.example.askfaculty.data.repository.FacultyDoubtRepository
import com.example.askfaculty.data.viewmodel.ChatViewModel
import com.example.askfaculty.data.viewmodel.ChatViewModelFactory
import com.example.askfaculty.data.viewmodel.FacultyDoubtViewModel
import com.example.askfaculty.data.viewmodel.FacultyDoubtViewModelFactory
import com.example.askfaculty.data.viewmodel.NotificationViewModel
import com.example.askfaculty.data.viewmodel.NotificationViewModelFactory
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.askfaculty.ui.screens.AskDoubtScreen
import com.example.askfaculty.ui.screens.ChatConversationScreen
import com.example.askfaculty.ui.screens.ChatScreen
import com.example.askfaculty.ui.screens.FacultyDashboardScreen
import com.example.askfaculty.ui.screens.FacultyDirectoryScreen
import com.example.askfaculty.ui.screens.FacultyDoubt
import com.example.askfaculty.ui.screens.FacultyDoubtDetailsScreen
import com.example.askfaculty.ui.screens.FacultyMember
import com.example.askfaculty.ui.screens.FacultyProfileScreen
import com.example.askfaculty.ui.screens.StudentDoubtDetailsScreen
import com.example.askfaculty.ui.screens.AboutScreen
import com.example.askfaculty.ui.screens.AcademicDetailsScreen
import com.example.askfaculty.ui.screens.ChangePasswordScreen
import com.example.askfaculty.ui.screens.DepartmentScreen
import com.example.askfaculty.ui.screens.HelpSupportScreen
import com.example.askfaculty.ui.screens.MyDoubtsScreen
import com.example.askfaculty.ui.screens.NotificationSettingsScreen
import com.example.askfaculty.ui.screens.NotificationsScreen
import com.example.askfaculty.ui.screens.PersonalInformationScreen
import com.example.askfaculty.ui.screens.SettingsScreen
import com.example.askfaculty.ui.screens.auth.*

import com.example.askfaculty.ui.theme.AskFacultyTheme
import com.example.askfaculty.ui.theme.ThemeMode


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SupabaseClient.client.handleDeeplinks(intent)
        val recoveryLink = intent?.data?.let { uri ->
            uri.getQueryParameter("type").equals("recovery", ignoreCase = true) ||
                uri.fragment.orEmpty().split('&').any { part ->
                    part.substringBefore('=').equals("type", ignoreCase = true) &&
                        part.substringAfter('=', "").equals("recovery", ignoreCase = true)
                }
        } == true
        val themePreferences = getSharedPreferences("askfaculty_preferences", MODE_PRIVATE)
        setContent {
            var themeModeName by rememberSaveable {
                mutableStateOf(
                    ThemeMode.fromStoredValue(
                        themePreferences.getString("theme_mode", null)
                    ).name
                )
            }
            val themeMode = ThemeMode.fromStoredValue(themeModeName)
            val isDarkMode = when (themeMode) {
                ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AskFacultyTheme(
                darkTheme = isDarkMode,
                dynamicColor = false
            ) {
                SideEffect {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !isDarkMode
                        isAppearanceLightNavigationBars = !isDarkMode
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AskFacultyApp(
                        themeMode = themeMode,
                        startInPasswordRecovery = recoveryLink,
                        onThemeModeChange = { mode ->
                            themeModeName = mode.name
                            themePreferences.edit()
                                .putString("theme_mode", mode.name)
                                .apply()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        SupabaseClient.client.handleDeeplinks(intent)
    }
}

private val AUTH_ENTRY_DESTINATIONS = setOf(
    "splash",
    "welcome",
    "student_login",
    "faculty_login"
)

private val UNAUTHENTICATED_STAY_DESTINATIONS = setOf(
    "register",
    "faculty_register",
    "student_forgot_password",
    "faculty_forgot_password",
    "password_recovery"
)

private val FacultyMemberSaver = Saver<FacultyMember?, ArrayList<Any>>(
    save = { member ->
        if (member == null) {
            arrayListOf()
        } else {
            arrayListOf(
                member.userId,
                member.name,
                member.department,
                ArrayList(member.subjects),
                member.email,
                member.available,
                member.experience
            )
        }
    },
    restore = { saved ->
        if (saved.isEmpty()) {
            null
        } else {
            @Suppress("UNCHECKED_CAST")
            FacultyMember(
                userId = saved[0] as String,
                name = saved[1] as String,
                department = saved[2] as String,
                subjects = (saved[3] as? List<String>).orEmpty(),
                email = saved[4] as String,
                available = saved[5] as Boolean,
                experience = saved[6] as String
            )
        }
    }
)

@Composable
fun AskFacultyApp(
    themeMode: ThemeMode,
    startInPasswordRecovery: Boolean = false,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current

    val database = remember(context) {
        Room.databaseBuilder(
            context.applicationContext,
            AskFacultyDatabase::class.java,
            "askfaculty_database"
        ).build()
    }

    val repository = remember(database) {
        FacultyDoubtRepository(database.facultyDoubtDao())
    }

    val factory = remember(repository) {
        FacultyDoubtViewModelFactory(repository)
    }

    val doubtViewModel: FacultyDoubtViewModel = viewModel(factory = factory)
    val facultyDoubts by doubtViewModel.doubts.collectAsState()
    val cloudDoubts by doubtViewModel.cloudDoubts.collectAsState()

    val chatRepository = remember {
        ChatRepository(SupabaseClient.client)
    }

    val chatFactory = remember(chatRepository) {
        ChatViewModelFactory(chatRepository)
    }

    val chatViewModel: ChatViewModel = viewModel(
        factory = chatFactory
    )

    val authRepository = remember { AuthRepository() }
    val notificationRepository = remember { NotificationRepository(SupabaseClient.client) }
    val notificationFactory = remember(notificationRepository) { NotificationViewModelFactory(notificationRepository) }
    val notificationViewModel: NotificationViewModel = viewModel(factory = notificationFactory)
    val coroutineScope = rememberCoroutineScope()

    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf("") }
    var passwordResetLoading by remember { mutableStateOf(false) }
    var passwordResetError by remember { mutableStateOf("") }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var notificationBackDestination by rememberSaveable { mutableStateOf("dashboard") }
    var helpSupportBackDestination by rememberSaveable { mutableStateOf("dashboard") }
    var chatBackDestination by rememberSaveable { mutableStateOf("dashboard") }
    var facultyDashboardTab by rememberSaveable { mutableIntStateOf(0) }
    var passwordRecoveryPending by rememberSaveable { mutableStateOf(startInPasswordRecovery) }
    var authDestination by rememberSaveable {
        mutableStateOf(if (startInPasswordRecovery) "password_recovery" else "splash")
    }
    var selectedFaculty by rememberSaveable(stateSaver = FacultyMemberSaver) {
        mutableStateOf<FacultyMember?>(null)
    }
    var selectedDoubt by remember { mutableStateOf<FacultyDoubt?>(null) }

    var selectedConversationId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    var chatOpening by remember {
        mutableStateOf(false)
    }

    var chatError by remember {
        mutableStateOf("")
    }
    var isSubmittingDoubt by remember { mutableStateOf(false) }
    var doubtUploadProgress by remember { mutableStateOf<Float?>(null) }

    var approvedFaculty by remember {
        mutableStateOf<List<FacultyMember>>(emptyList())
    }

    var facultyLoading by remember {
        mutableStateOf(false)
    }

    var facultyError by remember {
        mutableStateOf("")
    }

    var studentProfile by remember { mutableStateOf<RemoteProfile?>(null) }
    var facultyProfile by remember { mutableStateOf<RemoteProfile?>(null) }
    var facultyApplication by remember { mutableStateOf<RemoteFacultyApplication?>(null) }

    var profileSaving by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf("") }
    var profileSuccess by remember { mutableStateOf("") }

    var passwordUpdating by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf("") }
    var passwordSuccess by remember { mutableStateOf("") }

    val navItems = listOf("Home", "Faculty", "Chats", "Doubts", "Profile")
    val navIcons = listOf("🏠", "👨‍🏫", "💬", "❓", "👤")

    var startupLoading by remember { mutableStateOf(true) }
    var startupError by remember { mutableStateOf("") }
    var startupRetryCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(startupRetryCount) {
        val collectorJob = coroutineScope.launch {
            authRepository.sessionStatus.collect { status ->
                if (authLoading && authDestination == "faculty_register") return@collect
                when (status) {
                    is SessionStatus.Initializing -> {
                        startupLoading = true
                        startupError = ""
                    }
                    is SessionStatus.Authenticated -> {
                        if (passwordRecoveryPending) {
                            startupLoading = false
                            authDestination = "password_recovery"
                            return@collect
                        }
                        startupLoading = true
                        try {
                            val profile = authRepository.fetchCurrentProfile()
                            val userRole = profile.role?.lowercase() ?: ""
                            val shouldAutoRoute = authDestination in AUTH_ENTRY_DESTINATIONS

                            when (userRole) {
                                "faculty" -> {
                                    facultyProfile = profile
                                    val application = try {
                                        authRepository.fetchFacultyApplication()
                                    } catch (e: Exception) {
                                        android.util.Log.w("MainActivity", "Faculty application fetch exception", e)
                                        null
                                    }
                                    facultyApplication = application
                                    val isApproved =
                                        profile.approvalStatus.equals("approved", ignoreCase = true) ||
                                            application?.approvalStatus.equals("approved", ignoreCase = true)
                                    if (isApproved) {
                                        doubtViewModel.observeCloudDoubts()
                                        if (shouldAutoRoute) {
                                            authDestination = "faculty_dashboard"
                                        }
                                    } else if (shouldAutoRoute) {
                                        authDestination = "faculty_pending"
                                    }
                                }
                                "student" -> {
                                    studentProfile = profile
                                    doubtViewModel.observeCloudDoubts()
                                    if (shouldAutoRoute) {
                                        selectedTab = 0
                                        authDestination = "dashboard"
                                    }
                                }
                                else -> {
                                    authRepository.signOut()
                                    authDestination = "welcome"
                                }
                            }
                            startupError = ""
                        } catch (e: Exception) {
                            android.util.Log.e("MainActivity", "Error fetching profile during session restore", e)
                            val message = e.message ?: ""
                            val isAuthError = message.contains("JWT", ignoreCase = true) ||
                                    message.contains("unauthorized", ignoreCase = true) ||
                                    message.contains("invalid", ignoreCase = true) ||
                                    message.contains("refresh_token_not_found", ignoreCase = true)

                            if (isAuthError) {
                                try { authRepository.signOut() } catch (_: Exception) {}
                                authDestination = "welcome"
                            } else if (authDestination in AUTH_ENTRY_DESTINATIONS) {
                                authDestination = "splash"
                                startupError = "Unable to verify your account. Check your connection and retry."
                            }
                        } finally {
                            startupLoading = false
                        }
                    }
                    is SessionStatus.NotAuthenticated -> {
                        startupLoading = false
                        if (authDestination !in UNAUTHENTICATED_STAY_DESTINATIONS) {
                            authDestination = "welcome"
                        }
                    }
                    is SessionStatus.RefreshFailure -> {
                        val user = authRepository.currentUserOrNull()
                        if (user != null) {
                            try {
                                val profile = authRepository.fetchCurrentProfile()
                                val shouldAutoRoute = authDestination in AUTH_ENTRY_DESTINATIONS
                                when (profile.role?.lowercase()) {
                                    "faculty" -> {
                                        val application = authRepository.fetchFacultyApplication()
                                        facultyProfile = profile
                                        facultyApplication = application
                                        val approved =
                                            profile.approvalStatus.equals("approved", ignoreCase = true) ||
                                                application.approvalStatus.equals("approved", ignoreCase = true)
                                        if (approved) {
                                            doubtViewModel.observeCloudDoubts()
                                            if (shouldAutoRoute) {
                                                facultyDashboardTab = 0
                                                authDestination = "faculty_dashboard"
                                            }
                                        } else {
                                            doubtViewModel.stopObservingCloudDoubts()
                                            if (shouldAutoRoute) {
                                                authDestination = "faculty_pending"
                                            }
                                        }
                                    }
                                    "student" -> {
                                        studentProfile = profile
                                        doubtViewModel.observeCloudDoubts()
                                        if (shouldAutoRoute) {
                                            authDestination = "dashboard"
                                        }
                                    }
                                    else -> {
                                        authRepository.signOut()
                                        authDestination = "welcome"
                                    }
                                }
                            } catch (e: Exception) {
                                if (authDestination in AUTH_ENTRY_DESTINATIONS) {
                                    startupError = "Network error. Please check your internet connection."
                                }
                            }
                        } else if (authDestination !in UNAUTHENTICATED_STAY_DESTINATIONS) {
                            authDestination = "welcome"
                        }
                        startupLoading = false
                    }
                }
            }
        }

        kotlinx.coroutines.delay(2000L)
        if (authDestination == "splash" && startupError.isBlank()) {
            val session = authRepository.currentSessionOrNull()
            if (session == null) {
                startupLoading = false
                authDestination = "welcome"
            }
        }
    }

    val canHandleBack =
        authDestination != "splash" &&
        authDestination != "welcome" &&
        authDestination != "faculty_dashboard" &&
        (authDestination != "dashboard" || selectedTab != 0)

    BackHandler(
        enabled = canHandleBack &&
            !(authDestination == "student_ask_doubt" && isSubmittingDoubt)
    ) {
        when (authDestination) {
            "student_login",
            "faculty_login",
            "register",
            "faculty_pending" -> {
                authDestination = "welcome"
            }

            "faculty_register" -> {
                authDestination = "faculty_login"
            }

            "student_forgot_password" -> {
                authDestination = "student_login"
            }

            "password_recovery" -> {
                passwordRecoveryPending = false
                authDestination = "welcome"
            }

            "faculty_forgot_password" -> {
                authDestination = "faculty_login"
            }

            "student_chat_conversation",
            "faculty_chat_conversation" -> {
                authDestination = chatBackDestination
            }

            "notifications" -> {
                authDestination = notificationBackDestination
            }

            "student_faculty_profile" -> {
                selectedFaculty = null
                selectedTab = 1
                authDestination = "dashboard"
            }

            "student_ask_doubt" -> {
                authDestination =
                    if (selectedFaculty != null) {
                        "student_faculty_profile"
                    } else {
                        "dashboard"
                    }
            }

            "student_doubt_details" -> {
                selectedTab = 3
                authDestination = "dashboard"
            }

            "faculty_doubt_details" -> {
                selectedDoubt = null
                doubtViewModel.fetchCloudDoubts()
                authDestination = "faculty_dashboard"
            }

            "faculty_personal_information" -> {
                facultyDashboardTab = 3
                authDestination = "faculty_dashboard"
            }

            "personal_information",
            "department",
            "academic_details" -> {
                selectedTab = 4
                authDestination = "dashboard"
            }

            "help_support" -> {
                if (helpSupportBackDestination == "faculty_dashboard") {
                    facultyDashboardTab = 3
                } else {
                    selectedTab = 4
                }
                authDestination = helpSupportBackDestination
            }

            "settings" -> {
                selectedTab = 4
                authDestination = "dashboard"
            }

            "notification_settings",
            "change_password",
            "about" -> {
                authDestination = "settings"
            }

            "dashboard" -> { selectedTab = 0 }

            else -> {
                authDestination = "welcome"
            }
        }
    }

    LaunchedEffect(authDestination) {
        if (authDestination == "faculty_dashboard") {
            doubtViewModel.fetchCloudDoubts()
        }
    }

    LaunchedEffect(authDestination, selectedTab, studentProfile?.id) {
        if (authDestination == "dashboard" && selectedTab == 1) {
            facultyLoading = true
            facultyError = ""

            try {
                approvedFaculty = authRepository.fetchApprovedFaculty().map { member ->
                    FacultyMember(
                        userId = member.effectiveUserId,
                        name = member.fullName,
                        department = member.department.orEmpty(),
                        subjects = member.subjects.orEmpty(),
                        email = member.email.orEmpty()
                    )
                }
            } catch (e: Exception) {
                facultyError = e.message ?: "Unable to load faculty."
            } finally {
                facultyLoading = false
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (authDestination == "dashboard") {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    navItems.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                selectedTab = index
                                selectedFaculty = null
                            },
                            icon = { Text(navIcons[index]) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        when (authDestination) {
            "splash" -> SplashScreen(
                isLoading = startupLoading,
                errorMessage = startupError,
                onRetry = {
                    startupRetryCount++
                },
                onContinueToWelcome = {
                    authDestination = "welcome"
                }
            )

            "welcome" -> WelcomeScreen(
                onStudentLogin = { authDestination = "student_login" },
                onFacultyLogin = { authDestination = "faculty_login" },
                onCreateAccount = { authDestination = "register" }
            )

            "student_login" -> StudentLoginScreen(
                onBack = { authDestination = "welcome" },
                onLogin = { email, password ->
                    coroutineScope.launch {
                        authLoading = true
                        authError = ""

                        try {
                            authRepository.signIn(email, password)
                            val profile = authRepository.fetchCurrentProfile()
                            if (!profile.role.equals("student", ignoreCase = true)) {
                                authRepository.signOut()
                                throw IllegalStateException("This account is not registered as a student.")
                            }
                            studentProfile = profile
                            doubtViewModel.observeCloudDoubts()
                            selectedTab = 0
                            authDestination = "dashboard"
                        } catch (e: Exception) {
                            authError = e.message ?: "Login failed. Please try again."
                        } finally {
                            authLoading = false
                        }
                    }
                },
                onForgotPassword = {
                    passwordResetError = ""
                    authDestination = "student_forgot_password"
                },
                onCreateAccount = {
                    authError = ""
                    authDestination = "register"
                },
                isLoading = authLoading,
                authError = authError,
                onClearAuthError = { authError = "" }
            )

            "faculty_login" -> FacultyLoginScreen(
                onBack = {
                    authError = ""
                    authDestination = "welcome"
                },
                onLogin = { employeeId, password ->
                    coroutineScope.launch {
                        authLoading = true
                        authError = ""

                        try {
                            authRepository.signInFaculty(
                                employeeId = employeeId,
                                password = password
                            )

                            val profile = authRepository.fetchFacultyProfile()
                            if (!profile.role.equals("faculty", ignoreCase = true)) {
                                authRepository.signOut()
                                throw IllegalStateException("This account is not registered as faculty.")
                            }
                            val application = authRepository.fetchFacultyApplication()
                            facultyProfile = profile
                            facultyApplication = application
                            val approved =
                                profile.approvalStatus.equals("approved", ignoreCase = true) ||
                                    application.approvalStatus.equals("approved", ignoreCase = true)
                            if (approved) {
                                doubtViewModel.observeCloudDoubts()
                                authDestination = "faculty_dashboard"
                            } else {
                                doubtViewModel.stopObservingCloudDoubts()
                                authDestination = "faculty_pending"
                            }
                        } catch (e: Exception) {
                            authError = e.message ?: "Faculty login failed. Please try again."
                        } finally {
                            authLoading = false
                        }
                    }
                },
                onForgotPassword = {
                    authError = ""
                    passwordResetError = ""
                    authDestination = "faculty_forgot_password"
                },
                onCreateAccount = {
                    authError = ""
                    authDestination = "faculty_register"
                },
                isLoading = authLoading,
                authError = authError,
                onClearAuthError = { authError = "" }
            )

            "student_forgot_password" -> ForgotPasswordScreen(
                onBack = { authDestination = "student_login" },
                isLoading = passwordResetLoading,
                requestError = passwordResetError,
                onRequestReset = { email, complete ->
                    coroutineScope.launch {
                        passwordResetLoading = true
                        passwordResetError = ""
                        try {
                            authRepository.requestPasswordReset(email)
                            complete(null)
                        } catch (e: Exception) {
                            val message = e.message ?: "Unable to send reset instructions."
                            passwordResetError = message
                            complete(message)
                        } finally {
                            passwordResetLoading = false
                        }
                    }
                }
            )

            "faculty_forgot_password" -> ForgotPasswordScreen(
                onBack = { authDestination = "faculty_login" },
                isLoading = passwordResetLoading,
                requestError = passwordResetError,
                onRequestReset = { email, complete ->
                    coroutineScope.launch {
                        passwordResetLoading = true
                        passwordResetError = ""
                        try {
                            authRepository.requestPasswordReset(email)
                            complete(null)
                        } catch (e: Exception) {
                            val message = e.message ?: "Unable to send reset instructions."
                            passwordResetError = message
                            complete(message)
                        } finally {
                            passwordResetLoading = false
                        }
                    }
                }
            )

            "register" -> StudentRegisterScreen(
                onBack = {
                    authError = ""
                    authDestination = "welcome"
                },
                onRegister = { fullName, email, password, registrationNumber, department, course ->
                    coroutineScope.launch {
                        authLoading = true
                        authError = ""

                        try {
                            authRepository.signUp(
                                fullName = fullName,
                                email = email,
                                password = password,
                                registrationNumber = registrationNumber,
                                department = department,
                                course = course
                            )
                            if (authRepository.currentSessionOrNull() == null) {
                                Toast.makeText(
                                    context,
                                    "Account created. Confirm your email, then log in.",
                                    Toast.LENGTH_LONG
                                ).show()
                                authDestination = "student_login"
                            } else {
                                val profile = authRepository.fetchCurrentProfile()
                                if (!profile.role.equals("student", ignoreCase = true)) {
                                    authRepository.signOut()
                                    throw IllegalStateException("Student profile was not created correctly.")
                                }
                                studentProfile = profile
                                doubtViewModel.observeCloudDoubts()
                                selectedTab = 0
                                authDestination = "dashboard"
                            }
                        } catch (e: Exception) {
                            authError = e.message ?: "Registration failed. Please try again."
                        } finally {
                            authLoading = false
                        }
                    }
                },
                onLogin = {
                    authError = ""
                    authDestination = "student_login"
                },
                isLoading = authLoading,
                authError = authError,
                onClearAuthError = { authError = "" }
            )

            "faculty_register" -> FacultyRegisterScreen(
                onBack = {
                    authError = ""
                    authDestination = "faculty_login"
                },
                onRegister = { fullName, email, password, employeeId, department, subjects ->
                    coroutineScope.launch {
                        authLoading = true
                        authError = ""

                        try {
                            val signupResult = authRepository.signUpFaculty(
                                fullName = fullName,
                                email = email,
                                password = password,
                                employeeId = employeeId,
                                department = department,
                                subjects = subjects
                            )

                            val confirmationRequired =
                                signupResult == com.example.askfaculty.data.validation.FacultySignupResult.EMAIL_CONFIRMATION_REQUIRED
                            Toast.makeText(
                                context,
                                if (confirmationRequired) {
                                    "Faculty account created. Confirm your email, then sign in. Faculty access remains pending admin approval."
                                } else {
                                    "Faculty application verified and submitted. Please wait for admin approval before logging in."
                                },
                                Toast.LENGTH_LONG
                            ).show()

                            authDestination = "faculty_login"
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            authError = e.message ?: "Faculty registration failed."
                        } finally {
                            authLoading = false
                        }
                    }
                },
                onLogin = {
                    authError = ""
                    authDestination = "faculty_login"
                },
                isLoading = authLoading,
                authError = authError,
                onClearAuthError = { authError = "" }
            )

            "faculty_pending" -> FacultyPendingScreen(
                onBack = { authDestination = "welcome" }
            )

            "notifications" -> {
                val profile = studentProfile ?: facultyProfile
                if (profile != null) {
                    NotificationsScreen(
                        userId = profile.id,
                        viewModel = notificationViewModel,
                        onBack = { authDestination = notificationBackDestination },
                        onNotificationSelected = { notification ->
                            coroutineScope.launch {
                                val isFaculty = profile.role.equals("faculty", ignoreCase = true)
                                try {
                                    when {
                                        notification.relatedDoubtId != null -> {
                                            val remote = cloudDoubts.firstOrNull {
                                                it.id == notification.relatedDoubtId
                                            } ?: doubtViewModel.fetchCloudDoubt(notification.relatedDoubtId)
                                            if (remote == null) {
                                                Toast.makeText(context, "This doubt is no longer available.", Toast.LENGTH_LONG).show()
                                            } else {
                                                selectedDoubt = FacultyDoubt(
                                                    id = remote.id,
                                                    student = if (isFaculty) remote.studentName else "You",
                                                    subject = remote.subject,
                                                    question = remote.question,
                                                    time = remote.createdAt,
                                                    status = remote.status,
                                                    response = remote.response,
                                                    attachmentUri = remote.attachmentUrl
                                                )
                                                authDestination = if (isFaculty) {
                                                    "faculty_doubt_details"
                                                } else {
                                                    "student_doubt_details"
                                                }
                                            }
                                        }
                                        notification.relatedConversationId != null -> {
                                            val conversation = chatRepository.getUserConversations(
                                                userId = profile.id,
                                                isFaculty = isFaculty
                                            ).firstOrNull {
                                                it.conversationId == notification.relatedConversationId
                                            }
                                            if (conversation == null) {
                                                Toast.makeText(context, "This conversation is no longer available.", Toast.LENGTH_LONG).show()
                                            } else {
                                                chatBackDestination = ChatBackNavigation.destination(isFaculty = isFaculty)
                                                if (isFaculty) facultyDashboardTab = 2 else selectedTab = 2
                                                selectedConversationId = conversation.conversationId
                                                selectedFaculty = FacultyMember(
                                                    userId = conversation.otherUserId,
                                                    name = conversation.otherUserName,
                                                    department = conversation.otherUserDepartment,
                                                    subjects = emptyList(),
                                                    email = ""
                                                )
                                                authDestination = if (isFaculty) {
                                                    "faculty_chat_conversation"
                                                } else {
                                                    "student_chat_conversation"
                                                }
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    if (e is kotlinx.coroutines.CancellationException) throw e
                                    Toast.makeText(
                                        context,
                                        e.message ?: "Unable to open this notification.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    )
                } else {
                    authDestination = "welcome"
                }
            }

            "faculty_dashboard" -> FacultyDashboardScreen(
                doubts = cloudDoubts.map { remote ->
                    FacultyDoubt(
                        id = remote.id,
                        student = remote.studentName,
                        subject = remote.subject,
                        question = remote.question,
                        time = remote.createdAt,
                        status = remote.status,
                        response = remote.response,
                        attachmentUri = remote.attachmentUrl
                    )
                },
                facultyName = facultyProfile?.fullName.orEmpty(),
                employeeId = facultyApplication?.employeeId.orEmpty(),
                email = facultyProfile?.email.orEmpty(),
                department = facultyApplication?.department.orEmpty(),
                subjects = facultyApplication?.subjects.orEmpty(),
                currentUserId = facultyProfile?.id.orEmpty(),
                selectedTab = facultyDashboardTab,
                onSelectedTabChange = { facultyDashboardTab = it },
                chatViewModel = chatViewModel,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onConversationSelected = { conversation ->
                    chatBackDestination = ChatBackNavigation.destination(isFaculty = true)
                    facultyDashboardTab = 2
                    selectedConversationId = conversation.conversationId
                    selectedFaculty = FacultyMember(
                        userId = conversation.otherUserId,
                        name = conversation.otherUserName,
                        department = conversation.otherUserDepartment,
                        subjects = emptyList(),
                        email = ""
                    )
                    authDestination = "faculty_chat_conversation"
                },
                onHelpSupport = {
                    helpSupportBackDestination = "faculty_dashboard"
                    authDestination = "help_support"
                },
                onEditProfile = {
                    profileError = ""
                    profileSuccess = ""
                    facultyDashboardTab = 3
                    authDestination = "faculty_personal_information"
                },
                onSignOut = {
                    coroutineScope.launch {
                        try {
                            doubtViewModel.stopObservingCloudDoubts()
                            chatViewModel.clearSession()
                            authRepository.signOut()
                            facultyProfile = null
                            facultyApplication = null
                            selectedDoubt = null
                            selectedFaculty = null
                            selectedConversationId = null
                            selectedTab = 0
                            facultyDashboardTab = 0
                            authError = ""
                            authDestination = "welcome"
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(
                                context,
                                e.message ?: "Unable to sign out.",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                onNotificationsSelected = {
                    notificationBackDestination = "faculty_dashboard"
                    authDestination = "notifications"
                },
                onDoubtSelected = { doubt ->
                    selectedDoubt = doubt
                    authDestination = "faculty_doubt_details"
                }
            )

            "faculty_doubt_details" -> {
                val doubt = selectedDoubt

                if (doubt != null) {
                    FacultyDoubtDetailsScreen(
                        studentName = doubt.student,
                        subject = doubt.subject,
                        question = doubt.question,
                        submittedTime = doubt.time,
                        initialStatus = doubt.status,
                        initialResponse = doubt.response,
                        attachmentPath = doubt.attachmentUri,
                        onOpenAttachment = {
                            val path = doubt.attachmentUri

                            if (!path.isNullOrBlank()) {
                                doubtViewModel.getAttachmentSignedUrl(
                                    path = path,
                                    onSuccess = { signedUrl ->
                                        try {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(signedUrl)
                                            )
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "No app available to open this attachment.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    },
                                    onError = { error ->
                                        Toast.makeText(
                                            context,
                                            error,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        },
                        onBack = {
                            authDestination = "faculty_dashboard"
                            doubtViewModel.fetchCloudDoubts()
                        },
                        onDoubtUpdated = { newStatus, newResponse, complete ->
                            doubtViewModel.updateCloudDoubt(
                                id = doubt.id,
                                status = newStatus,
                                response = newResponse,
                                onSuccess = {
                                    selectedDoubt = doubt.copy(
                                        status = newStatus,
                                        response = newResponse
                                    )
                                    complete(null)
                                    Toast.makeText(
                                        context,
                                        "Response saved successfully",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onError = { error ->
                                    complete(error)
                                }
                            )
                        }
                    )
                } else {
                    authDestination = "faculty_dashboard"
                }
            }

            "student_faculty_profile" -> {
                val faculty = selectedFaculty

                if (faculty != null) {
                    FacultyProfileScreen(
                        faculty = faculty,
                        onBack = {
                            selectedFaculty = null
                            authDestination = "dashboard"
                        },
                        onAskDoubt = {
                            authDestination = "student_ask_doubt"
                        },
                        onChat = {
                            chatBackDestination = ChatBackNavigation.destination(isFaculty = false, openedFromFacultyProfile = true)
                            val studentId = studentProfile?.id

                            if (studentId == null) {
                                Toast.makeText(
                                    context,
                                    "Please log in again.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                coroutineScope.launch {
                                    chatOpening = true
                                    chatError = ""

                                    try {
                                        val conversation = chatRepository.getOrCreateConversation(
                                            studentId = studentId,
                                            facultyId = faculty.userId
                                        )

                                        selectedConversationId = conversation.id
                                        authDestination = "student_chat_conversation"
                                    } catch (e: Exception) {
                                        chatError = e.message ?: "Unable to open chat."

                                        Toast.makeText(
                                            context,
                                            chatError,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } finally {
                                        chatOpening = false
                                    }
                                }
                            }
                        }
                    )
                } else {
                    authDestination = "dashboard"
                }
            }

            "student_chat_conversation" -> {
                val conversationId = selectedConversationId
                val studentId = studentProfile?.id

                if (conversationId != null && studentId != null && selectedFaculty != null) {
                    ChatConversationScreen(
                        conversationId = conversationId,
                        senderId = studentId,
                        receiverName = selectedFaculty!!.name,
                        chatViewModel = chatViewModel,
                        onBack = {
                            authDestination = chatBackDestination
                        }
                    )
                } else {
                    authDestination = "dashboard"
                }
            }

            "faculty_chat_conversation" -> {
                val conversationId = selectedConversationId
                val facultyId = facultyProfile?.id

                if (conversationId != null && facultyId != null && selectedFaculty != null) {
                    ChatConversationScreen(
                        conversationId = conversationId,
                        senderId = facultyId,
                        receiverName = selectedFaculty!!.name,
                        chatViewModel = chatViewModel,
                        onBack = {
                            authDestination = chatBackDestination
                        }
                    )
                } else {
                    authDestination = "faculty_dashboard"
                }
            }

            "student_ask_doubt" -> {
                AskDoubtScreen(
                    faculty = selectedFaculty,
                    onBack = {
                        if (selectedFaculty != null) {
                            authDestination = "student_faculty_profile"
                        } else {
                            authDestination = "dashboard"
                        }
                    },
                    isSubmitting = isSubmittingDoubt,
                    uploadProgress = doubtUploadProgress,
                    onSubmit = { subject, question, attachmentUri ->
                        val targetFacultyId = selectedFaculty?.userId
                        if (targetFacultyId.isNullOrBlank()) {
                            Toast.makeText(context, "Choose a faculty member first.", Toast.LENGTH_LONG).show()
                        } else {
                            isSubmittingDoubt = true
                            doubtUploadProgress = if (attachmentUri != null) 0f else null

                            fun submitToCloud(attachmentPath: String?) {
                                doubtViewModel.submitDoubtToCloud(
                                    facultyId = targetFacultyId,
                                    subject = subject,
                                    question = question,
                                    attachmentUrl = attachmentPath,
                                    onSuccess = {
                                        isSubmittingDoubt = false
                                        doubtUploadProgress = null
                                        doubtViewModel.fetchCloudDoubts()
                                        selectedFaculty = null
                                        selectedTab = 3
                                        authDestination = "dashboard"
                                    },
                                    onError = {
                                        isSubmittingDoubt = false
                                        doubtUploadProgress = null
                                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                    }
                                )
                            }

                            if (attachmentUri != null) {
                                doubtViewModel.uploadAttachment(
                                    context = context,
                                    uri = Uri.parse(attachmentUri),
                                    onProgress = { progress -> doubtUploadProgress = progress },
                                    onSuccess = { uploadedPath -> submitToCloud(uploadedPath) },
                                    onError = {
                                        isSubmittingDoubt = false
                                        doubtUploadProgress = null
                                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                    }
                                )
                            } else {
                                submitToCloud(null)
                            }
                        }
                    }
                )
            }

            "student_doubt_details" -> {
                val doubt = selectedDoubt

                if (doubt != null) {
                    val latestCloudDoubt = cloudDoubts.map { remote ->
                        FacultyDoubt(
                            id = remote.id,
                            student = "You",
                            subject = remote.subject,
                            question = remote.question,
                            time = remote.createdAt,
                            status = remote.status,
                            response = remote.response,
                            attachmentUri = remote.attachmentUrl
                        )
                    }.firstOrNull { it.id == doubt.id }

                    StudentDoubtDetailsScreen(
                        doubt = latestCloudDoubt ?: facultyDoubts.firstOrNull { it.id == doubt.id } ?: doubt,
                        onBack = {
                            selectedTab = 3
                            authDestination = "dashboard"
                        },
                        onOpenAttachment = {
                            doubt.attachmentUri?.let { path ->
                                doubtViewModel.getAttachmentSignedUrl(
                                    path = path,
                                    onSuccess = { signedUrl ->
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(signedUrl)))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "No app available to open this attachment.", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onError = { error ->
                                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        }
                    )
                } else {
                    authDestination = "dashboard"
                }
            }

            "faculty_personal_information" -> PersonalInformationScreen(
                profile = facultyProfile,
                isSaving = profileSaving,
                errorMessage = profileError,
                successMessage = profileSuccess,
                onBack = {
                    facultyDashboardTab = 3
                    authDestination = "faculty_dashboard"
                },
                onSave = { newName ->
                    coroutineScope.launch {
                        profileSaving = true
                        profileError = ""
                        profileSuccess = ""
                        try {
                            facultyProfile = authRepository.updateCurrentProfileName(newName)
                            profileSuccess = "Profile updated successfully."
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            profileError = e.message ?: "Unable to update profile."
                        } finally {
                            profileSaving = false
                        }
                    }
                }
            )

            "personal_information" -> PersonalInformationScreen(
                profile = studentProfile,
                isSaving = profileSaving,
                errorMessage = profileError,
                successMessage = profileSuccess,
                onBack = {
                    authDestination = "dashboard"
                    selectedTab = 4
                },
                onSave = { newName ->
                    coroutineScope.launch {
                        profileSaving = true
                        profileError = ""
                        profileSuccess = ""

                        try {
                            studentProfile =
                                authRepository.updateCurrentProfileName(newName)

                            profileSuccess = "Profile updated successfully."
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            profileError =
                                e.message ?: "Unable to update profile."
                        } finally {
                            profileSaving = false
                        }
                    }
                }
            )

            "department" -> DepartmentScreen(
                department = studentProfile?.department,
                course = studentProfile?.course,
                onBack = {
                    authDestination = "dashboard"
                    selectedTab = 4
                }
            )

            "academic_details" -> AcademicDetailsScreen(
                profile = studentProfile,
                onBack = {
                    authDestination = "dashboard"
                    selectedTab = 4
                }
            )

            "settings" -> SettingsScreen(
                onBack = {
                    authDestination = "dashboard"
                    selectedTab = 4
                },
                onNotifications = {
                    authDestination = "notification_settings"
                },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onChangePassword = {
                    passwordError = ""
                    passwordSuccess = ""
                    authDestination = "change_password"
                },
                onAbout = {
                    authDestination = "about"
                }
            )

            "about" -> AboutScreen(
                onBack = {
                    authDestination = "settings"
                }
            )

            "help_support" -> HelpSupportScreen(
                onBack = {
                    authDestination = helpSupportBackDestination
                    if (helpSupportBackDestination == "faculty_dashboard") facultyDashboardTab = 3
                    else selectedTab = 4
                },
                onContactSupport = {
                    val supportAddress = BuildConfig.SUPPORT_EMAIL.trim()
                    if (supportAddress.isBlank()) {
                        Toast.makeText(
                            context,
                            "Support contact is not configured. Add SUPPORT_EMAIL to local.properties.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_SENDTO,
                                    Uri.fromParts("mailto", supportAddress, null)
                                )
                            )
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "No email app is available on this device.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )

            "password_recovery" -> ChangePasswordScreen(
                isLoading = passwordUpdating,
                errorMessage = passwordError,
                successMessage = passwordSuccess,
                onBack = {
                    passwordRecoveryPending = false
                    coroutineScope.launch { runCatching { authRepository.signOut() } }
                    authDestination = "welcome"
                },
                onSave = { newPassword, confirmPassword ->
                    passwordError = ""
                    passwordSuccess = ""
                    when {
                        newPassword.length < 6 -> passwordError = "Password must contain at least 6 characters."
                        newPassword != confirmPassword -> passwordError = "Passwords do not match."
                        else -> coroutineScope.launch {
                            passwordUpdating = true
                            try {
                                authRepository.updateCurrentPassword(newPassword)
                                passwordRecoveryPending = false
                                authRepository.signOut()
                                authDestination = "welcome"
                                Toast.makeText(context, "Password updated. Please sign in.", Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                passwordError = e.message ?: "Unable to update password."
                            } finally {
                                passwordUpdating = false
                            }
                        }
                    }
                }
            )

            "change_password" -> ChangePasswordScreen(
                isLoading = passwordUpdating,
                errorMessage = passwordError,
                successMessage = passwordSuccess,
                onBack = {
                    authDestination = "settings"
                },
                onSave = { newPassword, confirmPassword ->
                    passwordError = ""
                    passwordSuccess = ""

                    when {
                        newPassword.length < 6 -> {
                            passwordError = "Password must contain at least 6 characters."
                        }

                        newPassword != confirmPassword -> {
                            passwordError = "Passwords do not match."
                        }

                        else -> {
                            coroutineScope.launch {
                                passwordUpdating = true

                                try {
                                    authRepository.updateCurrentPassword(newPassword)
                                    passwordSuccess = "Password updated successfully."
                                } catch (e: Exception) {
                                    passwordError = e.message ?: "Unable to update password."
                                } finally {
                                    passwordUpdating = false
                                }
                            }
                        }
                    }
                }
            )

            "notification_settings" -> NotificationSettingsScreen(
                onBack = {
                    authDestination = "settings"
                }
            )

            "dashboard" -> {
                    when (selectedTab) {
                        0 -> StudentDashboard(
                            padding = padding,
                            studentProfile = studentProfile,
                            doubts = cloudDoubts.map { remote ->
                                FacultyDoubt(
                                    id = remote.id,
                                    student = "You",
                                    subject = remote.subject,
                                    question = remote.question,
                                    time = remote.createdAt,
                                    status = remote.status,
                                    response = remote.response,
                                    attachmentUri = remote.attachmentUrl
                                )
                            },
                            onAskDoubt = {
                                selectedFaculty = null
                                selectedTab = 1
                            },
                            onFindFaculty = { selectedTab = 1 },
                            onNotifications = {
                                notificationBackDestination = "dashboard"
                                authDestination = "notifications"
                            },
                            onProfile = { selectedTab = 4 },
                            onMyDoubts = { selectedTab = 3 }
                        )

                        1 -> FacultyDirectoryScreen(
                            faculty = approvedFaculty,
                            isLoading = facultyLoading,
                            errorMessage = facultyError,
                            onRetry = {
                                coroutineScope.launch {
                                    facultyLoading = true
                                    facultyError = ""

                                    try {
                                        approvedFaculty = authRepository.fetchApprovedFaculty().map { member ->
                                            FacultyMember(
                                                userId = member.effectiveUserId,
                                                name = member.fullName,
                                                department = member.department.orEmpty(),
                                                subjects = member.subjects.orEmpty(),
                                                email = member.email.orEmpty()
                                            )
                                        }
                                    } catch (e: Exception) {
                                        facultyError = e.message ?: "Unable to load faculty."
                                    } finally {
                                        facultyLoading = false
                                    }
                                }
                            },
                            onFacultySelected = { faculty ->
                                selectedFaculty = faculty
                                authDestination = "student_faculty_profile"
                            }
                        )

                        2 -> {
                            val studentId = studentProfile?.id.orEmpty()
                            ChatScreen(
                                padding = padding,
                                currentUserId = studentId,
                                isFaculty = false,
                                chatViewModel = chatViewModel,
                                onConversationSelected = { conversation ->
                                    chatBackDestination = ChatBackNavigation.destination(isFaculty = false)
                                    selectedTab = 2
                                    selectedConversationId = conversation.conversationId
                                    selectedFaculty = FacultyMember(
                                        userId = conversation.otherUserId,
                                        name = conversation.otherUserName,
                                        department = conversation.otherUserDepartment,
                                        subjects = emptyList(),
                                        email = ""
                                    )
                                    authDestination = "student_chat_conversation"
                                }
                            )
                        }

                        3 -> {
                            LaunchedEffect(selectedTab) {
                                doubtViewModel.fetchCloudDoubts()
                            }

                            MyDoubtsScreen(
                                padding = padding,
                                doubts = cloudDoubts.map { remote ->
                                    FacultyDoubt(
                                        id = remote.id,
                                        student = "You",
                                        subject = remote.subject,
                                        question = remote.question,
                                        time = remote.createdAt,
                                        status = remote.status,
                                        response = remote.response,
                                        attachmentUri = remote.attachmentUrl
                                    )
                                },
                                onDoubtSelected = { doubt ->
                                    selectedDoubt = doubt
                                    authDestination = "student_doubt_details"
                                }
                            )
                        }

                        4 -> ProfileScreen(
                            padding = padding,
                            studentProfile = studentProfile,
                            onSignOut = {
                                coroutineScope.launch {
                                    try {
                                        doubtViewModel.stopObservingCloudDoubts()
                                        chatViewModel.clearSession()
                                        authRepository.signOut()
                                        studentProfile = null
                                        selectedDoubt = null
                                        selectedFaculty = null
                                        selectedConversationId = null
                                        selectedTab = 0
                                        authDestination = "welcome"
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(
                                            context,
                                            e.message ?: "Unable to sign out.",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            onPersonalInformation = {
                                profileError = ""
                                profileSuccess = ""
                                authDestination = "personal_information"
                            },
                            onDepartment = {
                                authDestination = "department"
                            },
                            onAcademicDetails = {
                                authDestination = "academic_details"
                            },
                            onSettings = {
                                authDestination = "settings"
                            },
                            onHelpSupport = {
                                helpSupportBackDestination = "dashboard"
                                authDestination = "help_support"
                            }
                        )
                    }
            }
        }
    }
}

@Composable
fun FacultyPendingScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Registration Submitted",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Your faculty account is awaiting admin verification. You will be able to log in once your account is approved.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Back to Welcome")
        }
    }
}


@Composable
fun StudentDashboard(
    padding: PaddingValues,
    studentProfile: RemoteProfile?,
    doubts: List<FacultyDoubt>,
    onAskDoubt: () -> Unit,
    onFindFaculty: () -> Unit,
    onNotifications: () -> Unit,
    onProfile: () -> Unit,
    onMyDoubts: () -> Unit
) {
    val studentName = studentProfile?.fullName?.ifBlank { "Student" } ?: "Student"
    val studentInitial = studentProfile?.fullName?.firstOrNull { it.isLetter() }?.toString()?.uppercase() ?: "S"
    val totalCount = doubts.size.toString().padStart(2, '0')
    val pendingCount = doubts.count { it.status.equals("Pending", ignoreCase = true) }.toString().padStart(2, '0')
    val resolvedCount = doubts.count {
        it.status.equals("Answered", ignoreCase = true) || it.status.equals("Resolved", ignoreCase = true)
    }.toString().padStart(2, '0')
    val recentDoubts = doubts.take(2)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Hello, $studentName 👋",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        "Welcome to AskFaculty",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNotifications) {
                        Icon(
                            Icons.Outlined.NotificationsNone,
                            contentDescription = "Notifications"
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            .clickable(onClick = onProfile),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            studentInitial,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Have an academic doubt?",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Connect with your faculty and get your questions answered even after class.",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )

                    Button(
                        onClick = onAskDoubt,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Ask a Doubt",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Your Activity",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActivityCard(
                    "Total Doubts",
                    totalCount,
                    Icons.Outlined.HelpOutline,
                    Modifier.weight(1f),
                    onMyDoubts
                )

                ActivityCard(
                    "Pending",
                    pendingCount,
                    Icons.Outlined.Schedule,
                    Modifier.weight(1f),
                    onMyDoubts
                )

                ActivityCard(
                    "Resolved",
                    resolvedCount,
                    Icons.Outlined.CheckCircleOutline,
                    Modifier.weight(1f),
                    onMyDoubts
                )
            }
        }

        item {
            Text(
                "Quick Access",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickAction(
                    "Find Faculty",
                    "Explore teachers",
                    Icons.Outlined.School,
                    Modifier.weight(1f),
                    onFindFaculty
                )

                QuickAction(
                    "My Doubts",
                    "Track questions",
                    Icons.Outlined.Forum,
                    Modifier.weight(1f),
                    onMyDoubts
                )
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Recent Doubts",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "View all",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onMyDoubts),
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            if (recentDoubts.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAskDoubt),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "No doubts asked yet",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap here or 'Ask a Doubt' to connect with your faculty.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                recentDoubts.forEachIndexed { index, doubt ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    DoubtItem(
                        subject = doubt.subject,
                        question = doubt.question,
                        status = doubt.status
                    )
                }
            }
        }
    }
}

@Composable
fun ActivityCard(
    title: String,
    count: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .animateContentSize(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                icon,
                null,
                tint = MaterialTheme.colorScheme.primary
            )

            Text(
                count,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                title,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QuickAction(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                icon,
                null,
                tint = MaterialTheme.colorScheme.primary
            )

            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DoubtItem(
    subject: String,
    question: String,
    status: String
) {
    val statusColor = when (status.lowercase()) {
        "answered", "resolved" -> MaterialTheme.colorScheme.tertiary
        "in progress" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    subject,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = CircleShape
                ) {
                    Text(
                        status,
                        color = statusColor,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        )
                    )
                }
            }

            Text(
                question,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ProfileScreen(
    padding: PaddingValues,
    studentProfile: RemoteProfile?,
    onSignOut: () -> Unit,
    onPersonalInformation: () -> Unit,
    onDepartment: () -> Unit,
    onAcademicDetails: () -> Unit,
    onSettings: () -> Unit,
    onHelpSupport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(30.dp))

        Box(
            Modifier
                .size(90.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Person,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(Modifier.height(15.dp))

        Text(
            studentProfile?.fullName ?: "Student Name",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            studentProfile?.email ?: "Email not available",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(30.dp))

        listOf(
            "Personal Information",
            "Department",
            "Academic Details",
            "Settings",
            "Help and Support"
        ).forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        when (item) {
                            "Personal Information" -> onPersonalInformation()
                            "Department" -> onDepartment()
                            "Academic Details" -> onAcademicDetails()
                            "Settings" -> onSettings()
                            "Help and Support" -> onHelpSupport()
                        }
                    }
                    .padding(vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    item,
                    Modifier.weight(1f),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Icon(
                    Icons.Outlined.ChevronRight,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                "Sign Out",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SplashScreen(
    isLoading: Boolean,
    errorMessage: String,
    onRetry: () -> Unit,
    onContinueToWelcome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "🎓",
                    fontSize = 48.sp
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "AskFaculty",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Connecting Students & Faculty",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(36.dp))

            if (isLoading) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            } else if (errorMessage.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Initialization Error",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            errorMessage,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = onContinueToWelcome,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    "Log In",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = onContinueToWelcome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        "Get Started",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

