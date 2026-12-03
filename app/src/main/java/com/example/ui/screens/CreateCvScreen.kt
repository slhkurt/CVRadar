package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CvLanguage
import com.example.data.model.CvVersionSummary
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.FocusMode
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.ui.components.AirySectionHeader
import com.example.ui.components.KeywordChipFlow
import com.example.ui.components.KeywordChipTone
import com.example.viewmodel.CvGenUiState
import com.example.viewmodel.CvGeneratorViewModel
import com.example.viewmodel.FitCheckUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateCvScreen(
    viewModel: CvGeneratorViewModel,
    profile: UserProfile,
    experiences: List<ExperienceItem>,
    projects: List<ProjectItem>,
    educations: List<EducationItem>,
    savedVersions: List<CvVersionSummary>,
    onOpenResult: () -> Unit,
    onDeleteVersion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val fitCheckState by viewModel.fitCheckState.collectAsStateWithLifecycle()
    val genState by viewModel.genState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Language & Encoding Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("CV Çıktı Dili & UTF-8 Ayarı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CvLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = draft.language == lang,
                                    onClick = { viewModel.updateLanguage(lang) },
                                    label = { Text(lang.label) },
                                    modifier = Modifier.testTag("lang_chip_${lang.code}")
                                )
                            }
                        }

                        if (draft.language == CvLanguage.CUSTOM) {
                            OutlinedTextField(
                                value = draft.customLanguageName,
                                onValueChange = viewModel::updateCustomLanguage,
                                label = { Text("Özel CV Dili (örn. Nederlands, Italiano)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sade ASCII Dönüştürme (İsteğe Bağlı)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Kapalıyken Türkçe ve tüm uluslararası UTF-8 harfler tam korunur.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.plainAsciiMode,
                                onCheckedChange = viewModel::updatePlainAsciiMode
                            )
                        }
                    }
                }
            }

            // Target Role & Job Posting Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Hedef İlan & Odak Seçimi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                        OutlinedTextField(
                            value = draft.targetRole,
                            onValueChange = viewModel::updateTargetRole,
                            label = { Text("Hedef Pozisyon*") },
                            placeholder = { Text("örn. Senior Android Developer") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("target_role_input")
                        )

                        OutlinedTextField(
                            value = draft.targetLevel,
                            onValueChange = viewModel::updateTargetLevel,
                            label = { Text("Hedef Seviye") },
                            placeholder = { Text("Junior / Mid / Senior / Lead") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Hedef Odak", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FocusMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.focusMode == mode,
                                    onClick = { viewModel.updateFocusMode(mode) },
                                    label = { Text(mode.labelTr) },
                                    modifier = Modifier.testTag("focus_chip_${mode.code}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draft.jobPostingText,
                            onValueChange = viewModel::updateJobPostingText,
                            label = { Text("Başvurulacak İş İlanı Metni*") },
                            placeholder = { Text("İlan sorumluluklarını ve aranan nitelikleri buraya yapıştırın...") },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("job_posting_input")
                        )

                        OutlinedButton(
                            onClick = {
                                viewModel.runQuickFitCheck(profile, experiences, projects, educations)
                            },
                            enabled = fitCheckState !is FitCheckUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_fit_check_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (fitCheckState is FitCheckUiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Ön Uygunluk Analiz Ediliyor...")
                            } else {
                                Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Hızlı Ön Uygunluk Kontrolü (Ücretsiz)")
                            }
                        }
                    }
                }
            }

            // Quick Fit Check Output
            when (val fit = fitCheckState) {
                is FitCheckUiState.Success -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Ön Uygunluk Özeti", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "%${fit.check.fitScore} Uyum",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(fit.check.fitSummary, style = MaterialTheme.typography.bodyMedium)
                                if (fit.check.matchingAreas.isNotEmpty()) {
                                    Text("Uyumlu Alanlar", style = MaterialTheme.typography.labelMedium)
                                    KeywordChipFlow(fit.check.matchingAreas, KeywordChipTone.MATCHED)
                                }
                                if (fit.check.missingCriticalRequirements.isNotEmpty()) {
                                    Text("Eksik Kritik Gereksinimler", style = MaterialTheme.typography.labelMedium)
                                    KeywordChipFlow(fit.check.missingCriticalRequirements, KeywordChipTone.MISSING)
                                }
                            }
                        }
                    }
                }
                is FitCheckUiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(fit.message, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                else -> Unit
            }

            // Generate Error
            if (genState is CvGenUiState.Error) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = (genState as CvGenUiState.Error).message,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Main Generate CTA
            item {
                val isGenerating = genState is CvGenUiState.Generating
                Button(
                    onClick = {
                        viewModel.generateAtsCv(
                            profile = profile,
                            experiences = experiences,
                            projects = projects,
                            educations = educations,
                            onGenerated = onOpenResult
                        )
                    },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("generate_ats_cv_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("ATS Uyumlu CV & Puan Üretiliyor...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ATS Uyumlu CV Üret & Puanla (Ücretsiz)")
                    }
                }
            }

            // Recent CV Versions
            if (savedVersions.isNotEmpty()) {
                item {
                    AirySectionHeader(
                        title = "Son Üretilen CV Versiyonları",
                        subtitle = "Tek dokunuşla açıp PDF olarak indirebilirsiniz"
                    )
                }
                items(savedVersions, key = { it.id }) { version ->
                    OutlinedCard(
                        onClick = {
                            viewModel.openSavedVersion(version)
                            onOpenResult()
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(version.targetRole, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${version.languageLabel} • ATS Puanı: ${version.atsScore}/100",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("${version.atsScore}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(onClick = { onDeleteVersion(version.id) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Versiyonu sil",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
