package com.example.askfaculty.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentRegisterScreen(
    onBack: () -> Unit,
    onRegister: (String, String, String, String, String, String) -> Unit,
    onLogin: () -> Unit,
    isLoading: Boolean,
    authError: String,
    onClearAuthError: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var registrationNumber by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val departments = listOf(
        "Computer Science",
        "Information Technology",
        "Electronics",
        "Mechanical",
        "Civil",
        "Electrical",
        "Other"
    )

    val courses = listOf(
        "B.Tech",
        "BCA",
        "MCA",
        "BBA",
        "MBA",
        "Other"
    )

    var departmentExpanded by remember { mutableStateOf(false) }
    var courseExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Create Account",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Join AskFaculty and stay connected with your faculty.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(28.dp))

        RegisterFieldLabel("Full Name")
        OutlinedTextField(
            value = fullName,
            onValueChange = {
                fullName = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your full name") },
            leadingIcon = {
                Icon(Icons.Outlined.Person, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("University Email")
        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your university email") },
            leadingIcon = {
                Icon(Icons.Outlined.Email, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("Registration Number")
        OutlinedTextField(
            value = registrationNumber,
            onValueChange = {
                registrationNumber = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your registration number") },
            leadingIcon = {
                Icon(Icons.Outlined.Badge, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("Department")
        ExposedDropdownMenuBox(
            expanded = departmentExpanded,
            onExpandedChange = {
                departmentExpanded = !departmentExpanded
            }
        ) {
            OutlinedTextField(
                value = department,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                placeholder = { Text("Select department") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(
                        expanded = departmentExpanded
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )

            ExposedDropdownMenu(
                expanded = departmentExpanded,
                onDismissRequest = {
                    departmentExpanded = false
                }
            ) {
                departments.forEach {
                    DropdownMenuItem(
                        text = { Text(it) },
                        onClick = {
                            department = it
                            departmentExpanded = false
                            onClearAuthError()
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("Course")
        ExposedDropdownMenuBox(
            expanded = courseExpanded,
            onExpandedChange = {
                courseExpanded = !courseExpanded
            }
        ) {
            OutlinedTextField(
                value = course,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                placeholder = { Text("Select course") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(
                        expanded = courseExpanded
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )

            ExposedDropdownMenu(
                expanded = courseExpanded,
                onDismissRequest = {
                    courseExpanded = false
                }
            ) {
                courses.forEach {
                    DropdownMenuItem(
                        text = { Text(it) },
                        onClick = {
                            course = it
                            courseExpanded = false
                            onClearAuthError()
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("Password")
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Create a password") },
            leadingIcon = {
                Icon(Icons.Outlined.Lock, contentDescription = null)
            },
            trailingIcon = {
                IconButton(onClick = {
                    passwordVisible = !passwordVisible
                }) {
                    Icon(
                        if (passwordVisible) Icons.Outlined.VisibilityOff
                        else Icons.Outlined.Visibility,
                        contentDescription = "Toggle password visibility"
                    )
                }
            },
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )

        Spacer(Modifier.height(17.dp))

        RegisterFieldLabel("Confirm Password")
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Re-enter your password") },
            leadingIcon = {
                Icon(Icons.Outlined.Lock, contentDescription = null)
            },
            trailingIcon = {
                IconButton(onClick = {
                    confirmPasswordVisible = !confirmPasswordVisible
                }) {
                    Icon(
                        if (confirmPasswordVisible) Icons.Outlined.VisibilityOff
                        else Icons.Outlined.Visibility,
                        contentDescription = "Toggle confirm password visibility"
                    )
                }
            },
            visualTransformation = if (confirmPasswordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = termsAccepted,
                onCheckedChange = {
                    termsAccepted = it
                    errorMessage = ""
                    onClearAuthError()
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary
                )
            )

            Text(
                "I agree to the Terms and Conditions",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (errorMessage.isNotEmpty()) {
            Text(
                errorMessage,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
        }

        if (authError.isNotEmpty()) {
            Text(
                authError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                errorMessage = when {
                    fullName.isBlank() -> "Please enter your full name."
                    email.isBlank() -> "Please enter your email address."
                    !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                        "Please enter a valid email address."
                    registrationNumber.isBlank() ->
                        "Please enter your registration number."
                    department.isBlank() -> "Please select your department."
                    course.isBlank() -> "Please select your course."
                    password.length < 6 ->
                        "Password must contain at least 6 characters."
                    confirmPassword != password ->
                        "Passwords do not match."
                    !termsAccepted ->
                        "Please accept the Terms and Conditions."
                    else -> ""
                }

                if (errorMessage.isEmpty()) {
                    onRegister(
                        fullName.trim(),
                        email.trim(),
                        password,
                        registrationNumber.trim(),
                        department,
                        course
                    )
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                if (isLoading) "Creating Account..." else "Create Account",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Already have an account?",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TextButton(onClick = onLogin) {
                Text(
                    "Login",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RegisterFieldLabel(label: String) {
    Text(
        text = label,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 14.sp
    )
    Spacer(Modifier.height(8.dp))
}
