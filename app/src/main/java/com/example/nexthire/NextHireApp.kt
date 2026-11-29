package com.example.nexthire

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.nexthire.ui.screens.HomeScreen
import com.example.nexthire.ui.screens.LoginNRegisterScreen
import com.example.nexthire.ui.screens.SplashScreen
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay

@Composable
fun NextHireApp() {
    val auth = remember { FirebaseAuth.getInstance() }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var signedInUser by remember { mutableStateOf(auth.currentUser) }

    // Update the displayed screen when the user signs in or signs out.
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            signedInUser = firebaseAuth.currentUser
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        delay(1_500L)
        showSplash = false
    }

    when {
        showSplash -> SplashScreen()

        signedInUser == null -> {
            LoginNRegisterScreen(
                onAuthSuccess = {
                    signedInUser = auth.currentUser
                }
            )
        }

        else -> HomeScreen()
    }
}