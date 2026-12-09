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
import com.example.askfaculty.data.validation.FacultyRegistrationValidator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyRegisterScreen(
    onBack: () -> Unit,
    onRegister: (
        String,
        String,
        String,
        String,
        String,
        String
    ) -> Unit,
    onLogin: () -> Unit,
    isLoading: Boolean = false,
    authError: String = "",
    onClearAuthError: () -> Unit = {}
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var employeeId by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var customDepartment by remember { mutableStateOf("") }
    var subjects by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var departmentExpanded by remember { mutableStateOf(false) }

    val departments = listOf(
        "Computer Science",
        "Information Technology",
        "Electronics",
        "Mechanical",
        "Civil",
        "Electrical",
        "Management",
        "Other"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        IconButton(onClick = onBack, enabled = !isLoading) {
            Icon(
                Icons.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Faculty Registration",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Create your faculty account to connect with students.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(25.dp))

        FacultyFieldLabel("Full Name")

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

        FacultyFieldLabel("Official College Email")

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your college email") },
            leadingIcon = {
                Icon(Icons.Outlined.Email, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
        )

        Spacer(Modifier.height(17.dp))

        FacultyFieldLabel("Employee ID")

        OutlinedTextField(
            value = employeeId,
            onValueChange = {
                employeeId = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your employee ID") },
            leadingIcon = {
                Icon(Icons.Outlined.Badge, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(17.dp))

        FacultyFieldLabel("Department")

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
                departments.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item) },
                        onClick = {
                            department = item
                            departmentExpanded = false
                            errorMessage = ""
                            onClearAuthError()
                        }
                    )
                }
            }
        }

        if (department == "Other") {
            OutlinedTextField(
                value = customDepartment,
                onValueChange = {
                    customDepartment = it
                    errorMessage = ""
                    onClearAuthError()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Enter your department") },
                singleLine = true,
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(12.dp))
        }

        FacultyFieldLabel("Subjects Taught")

        OutlinedTextField(
            value = subjects,
            onValueChange = {
                subjects = it
                errorMessage = ""
                onClearAuthError()
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("e.g. Java, Data Structures, DBMS")
            },
            singleLine = false,
            minLines = 2,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(17.dp))

        FacultyFieldLabel("Password")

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
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            )
        )

        Spacer(Modifier.height(17.dp))

        FacultyFieldLabel("Confirm Password")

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
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            )
        )

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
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
                text = authError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    RoundedCornerShape(12.dp)
                )
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                "ⓘ",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.width(10.dp))

            Text(
                "Your account will require college/admin verification before you can access faculty features.",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                val departmentValue = if (department == "Other") customDepartment else department
                errorMessage = FacultyRegistrationValidator.validate(
                    FacultyRegistrationValidator.Input(
                        fullName = fullName,
                        email = email,
                        employeeId = employeeId,
                        department = departmentValue,
                        subjects = subjects,
                        password = password,
                        confirmPassword = confirmPassword,
                        termsAccepted = termsAccepted
                    )
                ).orEmpty()

                if (errorMessage.isEmpty()) {
                    onRegister(
                        fullName.trim(),
                        email.trim(),
                        password,
                        employeeId.trim(),
                        departmentValue.trim(),
                        subjects.trim()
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
                if (isLoading) "Submitting..." else "Submit for Verification",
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
                "Already registered?",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TextButton(onClick = onLogin, enabled = !isLoading) {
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
private fun FacultyFieldLabel(label: String) {
    Text(
        text = label,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 14.sp
    )
    Spacer(Modifier.height(8.dp))
}
