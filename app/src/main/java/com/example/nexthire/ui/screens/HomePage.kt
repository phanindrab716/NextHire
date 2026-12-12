package com.example.nexthire.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nexthire.ui.theme.nextHireBackground
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

private enum class HomeTab {
    Jobs,
    Saved
}

private data class SampleJob(
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    val description: String,
)

private val sampleJobs = listOf(
    SampleJob(
        id = "sample-data-analyst",
        title = "Junior Data Analyst",
        company = "Northbridge Data",
        location = "Middlesbrough",
        description = "Use Excel and SQL to check data, build reports and help teams understand their results."
    ),
    SampleJob(
        id = "sample-android-intern",
        title = "Android Developer Intern",
        company = "Cedar Mobile",
        location = "Newcastle",
        description = "Build Android screens with Kotlin and Jetpack Compose, fix bugs and test new features."
    ),
    SampleJob(
        id = "sample-software-tester",
        title = "Graduate Software Tester",
        company = "Harbour Software",
        location = "Remote",
        description = "Write test cases, check new features and report bugs with clear steps to reproduce them."
    )
)

@Composable
fun HomeScreen() {
    val auth = remember { FirebaseAuth.getInstance() }
    var userId by remember { mutableStateOf(auth.currentUser?.uid) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            userId = it.currentUser?.uid
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val currentUserId = userId

    if (currentUserId == null) {
        Text(
            text = "Please sign in to continue.",
            modifier = Modifier.safeDrawingPadding().padding(24.dp)
        )
    } else {
        // Reset screen state when the signed-in account changes.
        key(currentUserId) {
            SignedInHomeScreen(
                userId = currentUserId,
            ) {
                auth.signOut()
            }
        }
    }
}

@Composable
private fun SignedInHomeScreen(
    userId: String,
    onSignOut: () -> Unit
) {
    val favourites = remember(userId) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)
            .collection("savedJobs")
    }

    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedJob by remember { mutableStateOf<SampleJob?>(null) }
    var selectedTab by remember { mutableStateOf(HomeTab.Jobs) }

    var savedJobs by remember { mutableStateOf<List<SampleJob>>(emptyList()) }
    var isLoading by remember { mutableStateOf(value = true) }
    var isWriting by remember { mutableStateOf(value = false) }
    var hasPendingWrites by remember { mutableStateOf(value = false) }
    var usingCachedData by remember { mutableStateOf(value = false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var writeError by remember { mutableStateOf<String?>(null) }
    var listenerAttempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    val focusManager = LocalFocusManager.current
    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    // Keep the Saved tab updated when Firestore data changes.
    DisposableEffect(favourites, listenerAttempt) {
        isLoading = true
        loadError = null

        val registration = favourites.addSnapshotListener(
            MetadataChanges.INCLUDE
        ) { snapshot, error ->
            if (FirebaseAuth.getInstance().currentUser?.uid == userId) {
                isLoading = false

                if (error != null) {
                    savedJobs = emptyList()
                    loadError = "Could not load saved jobs. Check your connection and Firestore rules."
                } else if (snapshot != null) {
                    loadError = null
                    usingCachedData = snapshot.metadata.isFromCache
                    hasPendingWrites = snapshot.metadata.hasPendingWrites()

                    savedJobs = snapshot.documents.mapNotNull { document ->
                        val title = document.getString("title")
                        val company = document.getString("company")
                        val location = document.getString("location")
                        val description = document.getString("description")

                        if (
                            (title == null) ||
                            (company == null) ||
                            (location == null) ||
                            (description == null)
                        ) {
                            null
                        } else {
                            SampleJob(
                                id = document.id,
                                title = title,
                                company = company,
                                location = location,
                                description = description
                            )
                        }
                    }.sortedBy { it.title }
                }
            }
        }

        onDispose {
            registration.remove()
        }
    }

    val jobToShow = selectedJob
    val showingJobs = selectedTab == HomeTab.Jobs

    BackHandler(enabled = jobToShow != null || !showingJobs) {
        if (jobToShow != null) {
            selectedJob = null
        } else {
            selectedTab = HomeTab.Jobs
        }
    }

    val statusMessage = when {
        loadError != null -> loadError
        writeError != null -> writeError
        isWriting || hasPendingWrites ->
            "Syncing your changes. An internet connection is needed."
        usingCachedData ->
            "Showing locally cached favourites while checking for updates."
        else -> null
    }

    if (jobToShow != null) {
        val isSaved = savedJobs.any { (id) -> id == jobToShow.id }

        JobDetailsScreen(
            job = jobToShow,
            isSaved = isSaved,
            canChangeSaved = !isLoading &&
                    loadError == null &&
                    !isWriting &&
                    !hasPendingWrites,
            isBusy = isWriting || hasPendingWrites,
            statusMessage = statusMessage,
            backLabel = if (showingJobs) {
                "Back to jobs"
            } else {
                "Back to saved jobs"
            },
            onBack = { selectedJob = null },
            onToggleSaved = {
                if (FirebaseAuth.getInstance().currentUser?.uid == userId) {
                    isWriting = true
                    writeError = null

                    val document = favourites.document(jobToShow.id)

                    // The same job ID always uses the same document.
                    val task = if (isSaved) {
                        document.delete()
                    } else {
                        document.set(
                            mapOf(
                                "title" to jobToShow.title,
                                "company" to jobToShow.company,
                                "location" to jobToShow.location,
                                "description" to jobToShow.description
                            )
                        )
                    }

                    task.addOnCompleteListener { result ->
                        isWriting = false

                        if (!result.isSuccessful) {
                            writeError = "Could not update this job. Please try again."
                        }
                    }
                }
            }
        )
        return
    }

    val query = searchText.trim()

    val matchingJobs = sampleJobs.filter { job ->
        query.isEmpty() ||
                job.title.contains(query, ignoreCase = true) ||
                job.location.contains(query, ignoreCase = true)
    }

    val visibleJobs = if (showingJobs) matchingJobs else savedJobs

    val resultsLabel = when {
        !showingJobs -> "${savedJobs.size} saved jobs"
        query.isEmpty() -> "${sampleJobs.size} sample jobs"
        matchingJobs.size == 1 -> "1 matching job"
        else -> "${matchingJobs.size} matching jobs"
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = showingJobs,
                    onClick = {
                        focusManager.clearFocus()
                        selectedTab = HomeTab.Jobs
                    },
                    icon = { Text("☰") },
                    label = { Text("Jobs") }
                )

                NavigationBarItem(
                    selected = !showingJobs,
                    onClick = {
                        focusManager.clearFocus()
                        selectedTab = HomeTab.Saved
                    },
                    icon = { Text("☆") },
                    label = { Text("Saved") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(nextHireBackground())
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = if (showingJobs) "NextHire" else "Saved jobs",
                modifier = Modifier.padding(top = 24.dp),
                style = typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colours.onBackground
            )

            TextButton(
                onClick = {
                    focusManager.clearFocus()
                    onSignOut()
                }
            ) {
                Text("Sign out")
            }

            if (showingJobs) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search by title or location") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        if (searchText.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    searchText = ""
                                    focusManager.clearFocus()
                                }
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                )
            }

            Text(
                text = resultsLabel,
                modifier = Modifier.padding(top = 12.dp),
                style = typography.bodyMedium,
                color = colours.onSurfaceVariant
            )

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            statusMessage?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(top = 12.dp),
                    style = typography.bodyMedium,
                    color = if (loadError != null || writeError != null) {
                        colours.error
                    } else {
                        colours.onSurfaceVariant
                    }
                )
            }

            if (loadError != null) {
                TextButton(
                    onClick = { listenerAttempt += 1 }
                ) {
                    Text("Retry loading")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (
                    visibleJobs.isEmpty() &&
                    (showingJobs || (!isLoading && loadError == null))
                ) {
                    item {
                        Text(
                            text = if (showingJobs) {
                                "No matching jobs. Try another title or location."
                            } else {
                                "No saved jobs available. Open a job and tap Save job."
                            },
                            color = colours.onSurfaceVariant
                        )
                    }
                }

                items(visibleJobs, key = { it.id }) { job ->
                    Card(
                        onClick = {
                            focusManager.clearFocus()
                            writeError = null
                            selectedJob = job
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = colours.surface,
                            contentColor = colours.onSurface
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = 2.dp
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = job.title,
                                style = typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colours.primary
                            )

                            Text(
                                text = job.company,
                                style = typography.bodyMedium
                            )

                            Text(
                                text = job.location,
                                style = typography.bodySmall,
                                color = colours.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JobDetailsScreen(
    job: SampleJob,
    isSaved: Boolean,
    canChangeSaved: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    backLabel: String,
    onBack: () -> Unit,
    onToggleSaved: () -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nextHireBackground())
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text(backLabel)
        }

        Text(
            text = job.title,
            style = typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colours.onBackground
        )

        Text(
            text = "${job.company} · ${job.location}",
            style = typography.bodyLarge,
            color = colours.onSurfaceVariant
        )

        TextButton(
            onClick = onToggleSaved,
            enabled = canChangeSaved
        ) {
            Text(
                text = when {
                    isBusy -> "Syncing..."
                    isSaved -> "Remove from saved jobs"
                    else -> "Save job"
                }
            )
        }

        statusMessage?.let {
            Text(
                text = it,
                style = typography.bodyMedium,
                color = colours.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = colours.surface,
                contentColor = colours.onSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "About the role",
                    style = typography.titleMedium
                )

                Text(
                    text = job.description,
                    style = typography.bodyLarge
                )
            }
        }
    }
}