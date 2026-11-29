package com.example.nexthire.ui.screens

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.nexthire.ui.theme.nextHireBackground
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

@Composable
fun LoginNRegisterScreen(
    onAuthSuccess: () -> Unit,
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val focusManager = LocalFocusManager.current
    val currentOnAuthSuccess by rememberUpdatedState(onAuthSuccess)

    var isRegistering by rememberSaveable { mutableStateOf(value = false) }
    var email by rememberSaveable { mutableStateOf(value = "") }

    // Keep passwords only in memory while this screen is displayed.
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(value = false) }
    var isLoading by remember { mutableStateOf(value = false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nextHireBackground())
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "NextHire",
            style = typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = colours.onBackground,
        )

        Text(
            text = "Find your next opportunity",
            modifier = Modifier.padding(top = 8.dp, bottom = 28.dp),
            style = typography.bodyLarge,
            color = colours.onSurfaceVariant,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = colours.surface,
                contentColor = colours.onSurface,
            ),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (isRegistering) "Create an account" else "Welcome back",
                    style = typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                    ),
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    trailingIcon = {
                        TextButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = !isLoading,
                        ) {
                            Text(if (passwordVisible) "Hide" else "Show")
                        }
                    },
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                )

                if (isRegistering) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm password") },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                        ),
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                    )
                }

                errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = typography.bodyMedium,
                        color = colours.error,
                    )
                }

                Button(
                    onClick = {
                        val cleanEmail = email.trim()

                        val validationError = when {
                            !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() ->
                                "Enter a valid email address."

                            password.isEmpty() ->
                                "Enter your password."

                            isRegistering && (password.length < 6) ->
                                "Use at least 6 characters for your password."

                            isRegistering && (password != confirmPassword) ->
                                "The passwords do not match."

                            else -> null
                        }

                        if (validationError != null) {
                            errorMessage = validationError
                        } else {
                            focusManager.clearFocus()
                            errorMessage = null
                            isLoading = true

                            val authTask = if (isRegistering) {
                                auth.createUserWithEmailAndPassword(
                                    cleanEmail,
                                    password,
                                )
                            } else {
                                auth.signInWithEmailAndPassword(
                                    cleanEmail,
                                    password,
                                )
                            }

                            authTask.addOnCompleteListener { task ->
                                isLoading = false

                                if (task.isSuccessful) {
                                    password = ""
                                    confirmPassword = ""
                                    currentOnAuthSuccess()
                                } else {
                                    errorMessage = authenticationError(
                                        task.exception
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = when {
                            isLoading -> "Please wait..."
                            isRegistering -> "Create account"
                            else -> "Sign in"
                        },
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                if (isLoading) {
                    CircularProgressIndicator()
                }

                TextButton(
                    onClick = {
                        isRegistering = !isRegistering
                        password = ""
                        confirmPassword = ""
                        passwordVisible = false
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                ) {
                    Text(
                        text = if (isRegistering) {
                            "Already have an account? Sign in"
                        } else {
                            "New to NextHire? Create account"
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private fun authenticationError(exception: Exception?): String {
    return when (exception) {
        is FirebaseNetworkException ->
            "Connection failed. Check your internet and try again."

        is FirebaseTooManyRequestsException ->
            "Too many attempts. Please try again later."

        is FirebaseAuthWeakPasswordException ->
            "Choose a stronger password that meets the account requirements."

        is FirebaseAuthException -> when (exception.errorCode) {
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "An account already uses this email. Please sign in."

            "ERROR_INVALID_EMAIL" ->
                "Enter a valid email address."

            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email and password sign-in must be enabled in Firebase."

            "ERROR_USER_DISABLED" ->
                "This account has been disabled."

            else ->
                "Authentication failed. Check your details and try again."
        }

        else ->
            "Unable to connect. Please try again."
    }
}