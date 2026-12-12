package com.example.nexthire.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nexthire.ui.theme.NextHireTheme
import com.example.nexthire.ui.theme.nextHireBackground
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

private enum class HomeTab {
    Jobs,
    Saved,
    Profile
}

// Shared by HomePage, SavedJobsScreen and JobDetailsScreen.
data class SampleJob(
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    val description: String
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
    var signedInUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            signedInUser = it.currentUser
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val user = signedInUser

    if (user == null) {
        Text(
            text = "Please sign in to continue.",
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp)
        )
    } else {
        // Give each signed-in account its own screen state.
        key(user.uid) {
            SignedInHomeScreen(
                userId = user.uid,
                email = user.email,
                onSignOut = { auth.signOut() }
            )
        }
    }
}

@Composable
private fun SignedInHomeScreen(
    userId: String,
    email: String?,
    onSignOut: () -> Unit
) {
    val favourites = remember(userId) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)
            .collection("savedJobs")
    }

    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Jobs) }
    var selectedJob by remember { mutableStateOf<SampleJob?>(null) }

    var savedJobs by remember {
        mutableStateOf<List<SampleJob>>(emptyList())
    }

    var isLoading by remember { mutableStateOf(true) }
    var isWriting by remember { mutableStateOf(false) }
    var hasPendingWrites by remember { mutableStateOf(false) }
    var usingCachedData by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var writeError by remember { mutableStateOf<String?>(null) }
    var listenerAttempt by remember { mutableStateOf(0) }

    val focusManager = LocalFocusManager.current

    DisposableEffect(favourites, listenerAttempt) {
        var isActive = true

        isLoading = true
        loadError = null

        val registration = favourites.addSnapshotListener(
            MetadataChanges.INCLUDE
        ) { snapshot, error ->
            if (
                isActive &&
                FirebaseAuth.getInstance().currentUser?.uid == userId
            ) {
                isLoading = false

                if (error != null) {
                    savedJobs = emptyList()
                    hasPendingWrites = false
                    usingCachedData = false
                    loadError = "Could not load saved jobs. Check your connection and Firestore rules."
                } else if (snapshot != null) {
                    loadError = null
                    usingCachedData = snapshot.metadata.isFromCache
                    hasPendingWrites = snapshot.metadata.hasPendingWrites()

                    savedJobs = snapshot.documents.mapNotNull { document ->
                        val title = document.get("title") as? String
                        val company = document.get("company") as? String
                        val location = document.get("location") as? String
                        val description = document.get("description") as? String

                        if (
                            title == null ||
                            company == null ||
                            location == null ||
                            description == null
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
            isActive = false
            registration.remove()
        }
    }

    val jobToShow = selectedJob

    BackHandler(
        enabled = jobToShow != null || selectedTab != HomeTab.Jobs
    ) {
        if (jobToShow != null) {
            selectedJob = null
        } else {
            selectedTab = HomeTab.Jobs
        }
    }

    val syncMessage = when {
        isWriting || hasPendingWrites ->
            "Syncing your changes. An internet connection is needed."

        usingCachedData ->
            "Showing cached favourites while checking for updates."

        else -> null
    }

    val detailsMessage = when {
        loadError != null -> loadError
        writeError != null -> writeError
        isLoading -> "Loading saved jobs..."
        else -> syncMessage
    }

    if (jobToShow != null) {
        val isSaved = savedJobs.any { it.id == jobToShow.id }

        JobDetailsScreen(
            job = jobToShow,
            isSaved = isSaved,
            canChangeSaved = !isLoading &&
                    loadError == null &&
                    !isWriting &&
                    !hasPendingWrites,
            isBusy = isWriting || hasPendingWrites,
            statusMessage = detailsMessage,
            backLabel = if (selectedTab == HomeTab.Saved) {
                "Back to saved jobs"
            } else {
                "Back to jobs"
            },
            onBack = { selectedJob = null },
            onToggleSaved = {
                if (
                    !isWriting &&
                    !hasPendingWrites &&
                    !isLoading &&
                    loadError == null &&
                    FirebaseAuth.getInstance().currentUser?.uid == userId
                ) {
                    isWriting = true
                    writeError = null

                    val document = favourites.document(jobToShow.id)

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
                        if (
                            FirebaseAuth.getInstance().currentUser?.uid == userId
                        ) {
                            isWriting = false

                            if (!result.isSuccessful) {
                                writeError = "Could not update this job. Please try again."
                            }
                        }
                    }
                }
            }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == HomeTab.Jobs,
                    onClick = {
                        focusManager.clearFocus()
                        selectedTab = HomeTab.Jobs
                    },
                    icon = { Text("☰") },
                    label = { Text("Jobs") }
                )

                NavigationBarItem(
                    selected = selectedTab == HomeTab.Saved,
                    onClick = {
                        focusManager.clearFocus()
                        selectedTab = HomeTab.Saved
                    },
                    icon = { Text("☆") },
                    label = { Text("Saved") }
                )

                NavigationBarItem(
                    selected = selectedTab == HomeTab.Profile,
                    onClick = {
                        focusManager.clearFocus()
                        selectedTab = HomeTab.Profile
                    },
                    icon = { Text("●") },
                    label = { Text("Profile") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(nextHireBackground())
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            when (selectedTab) {
                HomeTab.Jobs -> {
                    JobsContent(
                        searchText = searchText,
                        onSearchChange = { searchText = it },
                        onClearSearch = {
                            searchText = ""
                            focusManager.clearFocus()
                        },
                        onJobClick = { job ->
                            focusManager.clearFocus()
                            writeError = null
                            selectedJob = job
                        }
                    )
                }

                HomeTab.Saved -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (loadError == null) {
                            syncMessage?.let { message ->
                                Text(
                                    text = message,
                                    modifier = Modifier.padding(
                                        horizontal = 20.dp,
                                        vertical = 8.dp
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        SavedJobsScreen(
                            savedJobs = savedJobs,
                            isLoading = isLoading,
                            errorMessage = loadError,
                            onJobClick = { job ->
                                focusManager.clearFocus()
                                writeError = null
                                selectedJob = job
                            },
                            onRetry = { listenerAttempt += 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HomeTab.Profile -> {
                    ProfileScreen(
                        email = email,
                        onSignOut = {
                            focusManager.clearFocus()
                            selectedJob = null
                            savedJobs = emptyList()
                            searchText = ""
                            onSignOut()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun JobsContent(
    searchText: String,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onJobClick: (SampleJob) -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val query = searchText.trim()

    val matchingJobs = sampleJobs.filter { job ->
        query.isEmpty() ||
                job.title.contains(query, ignoreCase = true) ||
                job.location.contains(query, ignoreCase = true)
    }

    val resultsLabel = when {
        query.isEmpty() -> "${sampleJobs.size} sample jobs"
        matchingJobs.size == 1 -> "1 matching job"
        else -> "${matchingJobs.size} matching jobs"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "NextHire",
                style = typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colours.onBackground
            )
        }

        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search by title or location") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        TextButton(onClick = onClearSearch) {
                            Text("Clear")
                        }
                    }
                }
            )
        }

        item {
            Text(
                text = resultsLabel,
                style = typography.bodyMedium,
                color = colours.onSurfaceVariant
            )
        }

        if (matchingJobs.isEmpty()) {
            item {
                Text(
                    text = "No matching jobs. Try another title or location.",
                    style = typography.bodyMedium,
                    color = colours.onSurfaceVariant
                )
            }
        }

        items(
            items = matchingJobs,
            key = { it.id }
        ) { job ->
            Card(
                onClick = { onJobClick(job) },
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

@Preview(showBackground = true)
@Composable
private fun JobsContentPreview() {
    NextHireTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(nextHireBackground())
        ) {
            JobsContent(
                searchText = "",
                onSearchChange = {},
                onClearSearch = {},
                onJobClick = {}
            )
        }
    }
}