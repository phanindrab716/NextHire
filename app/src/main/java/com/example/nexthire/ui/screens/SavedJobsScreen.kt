package com.example.nexthire.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nexthire.ui.theme.NextHireTheme
import com.example.nexthire.ui.theme.nextHireBackground

@Composable
fun SavedJobsScreen(
    savedJobs: List<SampleJob>,
    isLoading: Boolean,
    errorMessage: String?,
    onJobClick: (SampleJob) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colours = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(nextHireBackground())
            .safeDrawingPadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Saved jobs",
                style = typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colours.onBackground
            )
        }

        if (isLoading) {
            item {
                CircularProgressIndicator()
            }
        }

        if (errorMessage != null) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = typography.bodyMedium,
                        color = colours.error
                    )

                    TextButton(onClick = onRetry) {
                        Text("Retry loading")
                    }
                }
            }
        }

        if (!isLoading && errorMessage == null) {
            item {
                Text(
                    text = when (savedJobs.size) {
                        0 -> "No saved jobs yet. Open a job and tap Save job."
                        1 -> "1 saved job"
                        else -> "${savedJobs.size} saved jobs"
                    },
                    style = typography.bodyMedium,
                    color = colours.onSurfaceVariant
                )
            }
        }

        items(
            items = savedJobs,
            key = { job -> job.id }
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
private fun SavedJobsScreenPreview() {
    NextHireTheme {
        SavedJobsScreen(
            savedJobs = listOf(
                SampleJob(
                    id = "preview-job",
                    title = "Junior Data Analyst",
                    company = "Northbridge Data",
                    location = "Middlesbrough",
                    description = "Use Excel and SQL to check data and build reports."
                )
            ),
            isLoading = false,
            errorMessage = null,
            onJobClick = {},
            onRetry = {}
        )
    }
}