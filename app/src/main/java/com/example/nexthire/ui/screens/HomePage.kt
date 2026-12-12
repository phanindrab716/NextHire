package com.example.nexthire.ui.screens

import android.net.Uri
import android.text.Html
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
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

// Enter your Adzuna credentials for local coursework testing.
// For a published app, keep credentials on a backend.
private const val ADZUNA_APP_ID = "1c31f6da"
private const val ADZUNA_APP_KEY = "7eb29d90681c42d50c4b5f9172c5ac3f"

private enum class HomeTab {
    Jobs,
    Saved,
    Profile
}

// Keep this model compatible with your existing saved/details screens.
data class SampleJob(
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    val description: String
)

private class JobSearchException(message: String) : IOException(message)

private fun plainText(value: String): String {
    return Html.fromHtml(
        value,
        Html.FROM_HTML_MODE_LEGACY
    ).toString().trim()
}

private suspend fun fetchAdzunaJobs(
    title: String,
    location: String
): List<SampleJob> = withContext(Dispatchers.IO) {
    if (
        ADZUNA_APP_ID.isBlank() ||
        ADZUNA_APP_KEY.isBlank() ||
        ADZUNA_APP_ID == "YOUR_APP_ID" ||
        ADZUNA_APP_KEY == "YOUR_APP_KEY"
    ) {
        throw JobSearchException(
            "Add your Adzuna App ID and App Key in HomePage.kt first."
        )
    }

    val requestUri = Uri.parse(
        "https://api.adzuna.com/v1/api/jobs/gb/search/1"
    ).buildUpon()
        .appendQueryParameter("app_id", ADZUNA_APP_ID)
        .appendQueryParameter("app_key", ADZUNA_APP_KEY)
        .appendQueryParameter("results_per_page", "20")
        .apply {
            if (title.isNotBlank()) {
                appendQueryParameter("what", title.trim())
            }

            if (location.isNotBlank()) {
                appendQueryParameter("where", location.trim())
            }
        }
        .build()

    val connection = URL(requestUri.toString())
        .openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/json")

        val responseCode = connection.responseCode

        if (responseCode !in 200..299) {
            val message = when (responseCode) {
                400 -> "Check your job title and UK location."
                401, 403 ->
                    "Adzuna rejected the request. Check your credentials and API access."
                429 ->
                    "Adzuna's request limit has been reached. Please try again later."
                in 500..599 ->
                    "Adzuna is temporarily unavailable. Please try again later."
                else ->
                    "Could not fetch jobs. Server response: $responseCode."
            }

            throw JobSearchException(message)
        }

        val responseBody = connection.inputStream
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val results = JSONObject(responseBody).optJSONArray("results")
            ?: throw JobSearchException(
                "Adzuna returned an unexpected response. Please try again later."
            )

        buildList {
            for (index in 0 until results.length()) {
                val result = results.optJSONObject(index) ?: continue
                val jobId = result.optString("id").trim()

                if (jobId.isEmpty()) continue

                val company = result.optJSONObject("company")
                    ?.optString("display_name")
                    .orEmpty()

                val jobLocation = result.optJSONObject("location")
                    ?.optString("display_name")
                    .orEmpty()

                add(
                    SampleJob(
                        id = "adzuna-$jobId",
                        title = plainText(
                            result.optString("title")
                        ).ifBlank { "Job title unavailable" },
                        company = plainText(company)
                            .ifBlank { "Company not listed" },
                        location = plainText(jobLocation)
                            .ifBlank { "United Kingdom" },
                        description = plainText(
                            result.optString("description")
                        ).ifBlank { "No description provided." }
                    )
                )
            }
        }.distinctBy { it.id }
    } finally {
        connection.disconnect()
    }
}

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

    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var searchText by rememberSaveable { mutableStateOf("") }
    var locationText by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Jobs) }
    var selectedJob by remember { mutableStateOf<SampleJob?>(null) }

    var searchResults by remember {
        mutableStateOf<List<SampleJob>>(emptyList())
    }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var resultsHeading by remember { mutableStateOf("") }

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
                    loadError = "Could not load saved jobs. Please try again."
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
            "Syncing your saved jobs..."

        usingCachedData ->
            "Showing saved jobs from this device while checking for updates."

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
                                writeError =
                                    "Could not update this job. Please try again."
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
                        locationText = locationText,
                        onSearchChange = { searchText = it },
                        onLocationChange = { locationText = it },
                        onClearSearch = {
                            searchText = ""
                            locationText = ""
                            searchResults = emptyList()
                            hasSearched = false
                            searchError = null
                            resultsHeading = ""
                            focusManager.clearFocus()
                        },
                        onSearch = {
                            if (!isSearching) {
                                focusManager.clearFocus()

                                val title = searchText.trim()
                                val location = locationText.trim()

                                if (title.isBlank() && location.isBlank()) {
                                    searchError =
                                        "Enter a job title or UK location."
                                } else {
                                    isSearching = true
                                    searchError = null
                                    searchResults = emptyList()
                                    hasSearched = true

                                    resultsHeading = buildString {
                                        append(title.ifBlank { "Jobs" })
                                        append(" • ")
                                        append(location.ifBlank { "United Kingdom" })
                                    }

                                    scope.launch {
                                        try {
                                            searchResults = fetchAdzunaJobs(
                                                title = title,
                                                location = location
                                            )
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (error: JobSearchException) {
                                            searchError = error.message
                                                ?: "Could not fetch jobs."
                                        } catch (error: SocketTimeoutException) {
                                            searchError =
                                                "The request timed out. Tap Search to try again."
                                        } catch (error: UnknownHostException) {
                                            searchError =
                                                "Could not connect. Check your internet connection."
                                        } catch (error: IOException) {
                                            searchError =
                                                "Connection failed. Check your internet and try again."
                                        } catch (error: Exception) {
                                            searchError =
                                                "Could not read the job results. Please try again."
                                        } finally {
                                            isSearching = false
                                        }
                                    }
                                }
                            }
                        },
                        jobs = searchResults,
                        isSearching = isSearching,
                        hasSearched = hasSearched,
                        errorMessage = searchError,
                        resultsHeading = resultsHeading,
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
                            searchResults = emptyList()
                            searchText = ""
                            locationText = ""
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
    locationText: String,
    onSearchChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSearch: () -> Unit,
    jobs: List<SampleJob>,
    isSearching: Boolean,
    hasSearched: Boolean,
    errorMessage: String?,
    resultsHeading: String,
    onJobClick: (SampleJob) -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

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
            Text(
                text = "Find your next opportunity",
                style = typography.bodyLarge,
                color = colours.onSurfaceVariant
            )
        }

        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSearching,
                label = { Text("Job title or keywords") },
                placeholder = { Text("e.g. Android developer") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        item {
            OutlinedTextField(
                value = locationText,
                onValueChange = onLocationChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSearching,
                label = { Text("UK location") },
                placeholder = { Text("e.g. Middlesbrough or London") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        item {
            Button(
                onClick = onSearch,
                enabled = !isSearching,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (isSearching) "Searching..." else "Search"
                )
            }
        }

        if (
            searchText.isNotEmpty() ||
            locationText.isNotEmpty() ||
            hasSearched ||
            errorMessage != null
        ) {
            item {
                TextButton(
                    onClick = onClearSearch,
                    enabled = !isSearching
                ) {
                    Text("Clear search")
                }
            }
        }

        if (isSearching) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()

                    Text(
                        text = "Finding jobs...",
                        style = typography.bodyMedium,
                        color = colours.onSurfaceVariant
                    )
                }
            }
        } else if (errorMessage != null) {
            item {
                Text(
                    text = errorMessage,
                    style = typography.bodyMedium,
                    color = colours.error
                )
            }
        } else if (!hasSearched) {
            item {
                Text(
                    text = "Enter a job title or UK location, then tap Search.",
                    style = typography.bodyMedium,
                    color = colours.onSurfaceVariant
                )
            }
        } else {
            item {
                Text(
                    text = resultsHeading,
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colours.onBackground
                )
            }

            item {
                Text(
                    text = if (jobs.size == 1) {
                        "Showing 1 job"
                    } else {
                        "Showing ${jobs.size} jobs"
                    },
                    style = typography.bodyMedium,
                    color = colours.onSurfaceVariant
                )
            }

            if (jobs.isEmpty()) {
                item {
                    Text(
                        text = "No jobs found. Try another title or location.",
                        style = typography.bodyMedium,
                        color = colours.onSurfaceVariant
                    )
                }
            }

            items(
                items = jobs,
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

            item {
                Text(
                    text = "Jobs provided by Adzuna",
                    style = typography.bodySmall,
                    color = colours.onSurfaceVariant
                )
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
                locationText = "",
                onSearchChange = {},
                onLocationChange = {},
                onClearSearch = {},
                onSearch = {},
                jobs = emptyList(),
                isSearching = false,
                hasSearched = false,
                errorMessage = null,
                resultsHeading = "",
                onJobClick = {}
            )
        }
    }
}