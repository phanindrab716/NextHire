package com.example.nexthire.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
fun JobDetailsScreen(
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
            text = job.company,
            style = typography.titleMedium,
            color = colours.onBackground
        )

        Text(
            text = job.location,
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

        statusMessage?.let { message ->
            Text(
                text = message,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "About the role",
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = job.description,
                    style = typography.bodyLarge
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun JobDetailsScreenPreview() {
    NextHireTheme {
        JobDetailsScreen(
            job = SampleJob(
                id = "preview-job",
                title = "Junior Data Analyst",
                company = "Northbridge Data",
                location = "Middlesbrough",
                description = "Use Excel and SQL to check data, build reports and help teams understand their results."
            ),
            isSaved = false,
            canChangeSaved = true,
            isBusy = false,
            statusMessage = null,
            backLabel = "Back to jobs",
            onBack = {},
            onToggleSaved = {}
        )
    }
}