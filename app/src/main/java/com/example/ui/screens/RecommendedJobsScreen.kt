package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.JobRecommendation
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.remote.OpenJobFeedClient
import com.example.ui.components.AirySectionHeader
import com.example.ui.components.EmptyPoolStateCard
import com.example.util.firebase.UiState
import com.example.viewmodel.JobsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecommendedJobsScreen(
    viewModel: JobsViewModel,
    profile: UserProfile,
    experiences: List<ExperienceItem>,
    projects: List<ProjectItem>,
    educations: List<EducationItem>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val jobsState by viewModel.jobsState.collectAsStateWithLifecycle()
    val localFallbackJobs by viewModel.localJobsFallback.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val sourceSummary by viewModel.sourceSummary.collectAsStateWithLifecycle()

    val filterOptions = listOf("Tümü", "Uzaktan", "Hibrit", "Tam Zamanlı", "Yarı Zamanlı")

    LaunchedEffect(jobsState, experiences.size, projects.size, profile.skills.size, profile.headline) {
        val currentJobs = (jobsState as? UiState.Success)?.data.orEmpty()
        if (jobsState is UiState.Success) {
            viewModel.ensureInitialLoadIfNeeded(
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                existingJobsCount = currentJobs.size
            )
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AirySectionHeader(
                    title = "Bana Uygun İşler",
                    subtitle = "Deneyim havuzunuza göre ücretsiz açık besleme & AI eşleşmeleri",
                    trailing = {
                        Button(
                            onClick = { viewModel.refreshJobs(profile, experiences, projects, educations) },
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("refresh_jobs_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Aranıyor")
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Yenile")
                            }
                        }
                    }
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filterOptions.forEach { option ->
                        FilterChip(
                            selected = selectedFilter == option,
                            onClick = { viewModel.setFilter(option) },
                            label = { Text(option) }
                        )
                    }
                }
            }

            if (!sourceSummary.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = "Kaynak Katmanı: $sourceSummary",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            val firestoreJobs = (jobsState as? UiState.Success)?.data.orEmpty()
            val effectiveJobs = if (firestoreJobs.isNotEmpty()) firestoreJobs else localFallbackJobs

            when {
                jobsState is UiState.Loading && effectiveJobs.isEmpty() -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                jobsState is UiState.Error && effectiveJobs.isEmpty() -> {
                    item {
                        EmptyPoolStateCard(
                            icon = Icons.Filled.WorkOutline,
                            title = "Öneriler yüklenemedi",
                            description = (jobsState as UiState.Error).message,
                            actionLabel = "Deneyim Havuzundan Eşleştir",
                            onAction = { viewModel.refreshJobs(profile, experiences, projects, educations) }
                        )
                    }
                }
                else -> {
                    val filtered = effectiveJobs.filter { job ->
                        selectedFilter == "Tümü" ||
                            job.workMode.contains(selectedFilter, ignoreCase = true) ||
                            job.location.contains(selectedFilter, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyPoolStateCard(
                                icon = Icons.Filled.WorkOutline,
                                title = if (effectiveJobs.isEmpty()) "Henüz iş önerisi oluşturulmadı" else "Bu filtrede öneri yok",
                                description = "Deneyim havuzunuza göre uygun rolleri, uyum gerekçelerini ve eksik anahtar kelimeleri görmek için Yenile'ye dokunun.",
                                actionLabel = if (effectiveJobs.isEmpty()) "Bana Uygun İşleri Bul" else "Tüm İşleri Göster",
                                onAction = {
                                    if (effectiveJobs.isEmpty()) {
                                        viewModel.refreshJobs(profile, experiences, projects, educations)
                                    } else {
                                        viewModel.setFilter("Tümü")
                                    }
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { "${it.title}_${it.workMode}_${it.companyOrSource}" } }) { job ->
                            JobRecommendationCard(
                                job = job,
                                onOpenLink = {
                                    val validatedUrl = OpenJobFeedClient.sanitizeHttpUrl(job.applyOrSearchUrl)
                                    if (validatedUrl == null) {
                                        viewModel.notifyStatus("İlan bağlantısı doğrulanamadı; geçersiz veya boş URL.")
                                    } else {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(validatedUrl))
                                            context.startActivity(intent)
                                        }.onFailure {
                                            viewModel.notifyStatus("Bağlantıyı açabilecek bir tarayıcı uygulaması bulunamadı.")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun JobRecommendationCard(
    job: JobRecommendation,
    onOpenLink: () -> Unit
) {
    val safeUrl = OpenJobFeedClient.sanitizeHttpUrl(job.applyOrSearchUrl)
    val hostHint = safeUrl?.let { runCatching { Uri.parse(it).host.orEmpty() }.getOrDefault("") }.orEmpty()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(job.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = job.companyOrSource.ifBlank { "Açık İş Kaynağı" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "%${job.matchScore} Uyum",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (job.workMode.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = job.workMode,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (job.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = job.location,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (job.matchReason.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Uyum Gerekçesi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = job.matchReason,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (job.missingKeywordHint.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "Eksik Anahtar Kelime İpucu: ${job.missingKeywordHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenLink,
                enabled = safeUrl != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_job_link_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (hostHint.isNotBlank()) "Kaynağı Aç / Başvur ($hostHint)"
                    else "Doğrudan Kaynağı Aç"
                )
            }
        }
    }
}
