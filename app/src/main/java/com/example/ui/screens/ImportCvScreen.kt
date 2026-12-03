package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.ui.components.KeywordChipFlow
import com.example.ui.components.KeywordChipTone
import com.example.viewmodel.ImportCvViewModel
import com.example.viewmodel.ImportUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportCvScreen(
    viewModel: ImportCvViewModel,
    currentProfile: UserProfile?,
    initialTab: Int = 0,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pastedText by viewModel.pastedText.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val hint = if (selectedTab == 1) "LinkedIn Profil PDF" else "CV Belgesi"
            viewModel.importFromDocumentUri(uri, hint)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ücretsiz CV & LinkedIn Aktar") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("PDF / DOCX CV", "LinkedIn Aktar").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Filled.Description else Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (selectedTab == 0) {
                                        "Mevcut .pdf veya .docx CV Dosyanızı Seçin"
                                    } else {
                                        "LinkedIn Profil PDF veya Metni Aktarın"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                text = if (selectedTab == 0) {
                                    "Dosyanızdaki UTF-8 metin çıkarılır ve yapay zeka tarafından Kişisel Bilgiler, Deneyimler, Projeler, Eğitim ve Beceriler alanlarına otomatik dağıtılır."
                                } else {
                                    "LinkedIn profilinizden 'PDF Olarak Kaydet' ile aldığınız dosyayı yükleyebilir ya da profil metninizi doğrudan aşağıya yapıştırabilirsiniz."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    documentPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "text/plain"
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("pick_cv_document_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (selectedTab == 0) "Dosya Seç (.pdf / .docx)" else "LinkedIn PDF Seç"
                                )
                            }

                            OutlinedTextField(
                                value = pastedText,
                                onValueChange = viewModel::updatePastedText,
                                label = { Text("Veya CV / LinkedIn Profil Metnini Buraya Yapıştırın") },
                                minLines = 5,
                                maxLines = 10,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("paste_cv_text_input")
                            )

                            OutlinedButton(
                                onClick = { viewModel.parsePastedLinkedInOrCvText() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("parse_pasted_text_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Yapıştırılan Metni Ayrıştır (Ücretsiz)")
                            }
                        }
                    }
                }

                when (val state = uiState) {
                    is ImportUiState.Idle -> Unit
                    is ImportUiState.Parsing, is ImportUiState.Saving -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                                    Text(
                                        text = if (state is ImportUiState.Parsing) state.sourceLabel else "Deneyim havuzuna aktarılıyor...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    is ImportUiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is ImportUiState.ImportedSuccess -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                    Text("Tüm ayrıştırılan veriler Deneyim Havuzunuza aktarıldı!")
                                }
                            }
                        }
                    }

                    is ImportUiState.Preview -> {
                        val data = state.data
                        item {
                            Text(
                                text = "Önizleme & Düzenleme (${state.sourceLabel})",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Kişisel Bilgiler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    OutlinedTextField(
                                        value = data.fullName,
                                        onValueChange = { viewModel.updatePreviewData(data.copy(fullName = it)) },
                                        label = { Text("Ad Soyad") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = data.headline,
                                        onValueChange = { viewModel.updatePreviewData(data.copy(headline = it)) },
                                        label = { Text("Meslek / Unvan") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = data.linkedinUrl,
                                        onValueChange = { viewModel.updatePreviewData(data.copy(linkedinUrl = it)) },
                                        label = { Text("LinkedIn URL") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (data.skills.isNotEmpty()) {
                                        Text("Ayrıştırılan Beceriler (${data.skills.size})", style = MaterialTheme.typography.labelLarge)
                                        KeywordChipFlow(keywords = data.skills, tone = KeywordChipTone.MATCHED)
                                    }
                                }
                            }
                        }

                        if (data.experiences.isNotEmpty()) {
                            item {
                                Text("İş Deneyimleri (${data.experiences.size})", style = MaterialTheme.typography.titleMedium)
                            }
                            itemsIndexed(data.experiences) { index, exp ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${exp.roleTitle} — ${exp.company}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            if (exp.dateRange.isNotBlank()) {
                                                Text(exp.dateRange, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (exp.responsibilities.isNotBlank()) {
                                                Text(exp.responsibilities, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val next = data.experiences.toMutableList().apply { removeAt(index) }
                                                viewModel.updatePreviewData(data.copy(experiences = next))
                                            }
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Bu deneyimi çıkar")
                                        }
                                    }
                                }
                            }
                        }

                        if (data.projects.isNotEmpty()) {
                            item {
                                Text("Projeler (${data.projects.size})", style = MaterialTheme.typography.titleMedium)
                            }
                            itemsIndexed(data.projects) { index, proj ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(proj.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(proj.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                        IconButton(
                                            onClick = {
                                                val next = data.projects.toMutableList().apply { removeAt(index) }
                                                viewModel.updatePreviewData(data.copy(projects = next))
                                            }
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Bu projeyi çıkar")
                                        }
                                    }
                                }
                            }
                        }

                        if (data.educations.isNotEmpty()) {
                            item {
                                Text("Eğitim & Sertifikalar (${data.educations.size})", style = MaterialTheme.typography.titleMedium)
                            }
                            itemsIndexed(data.educations) { index, edu ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${edu.degreeOrCertificate} — ${edu.institution}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            if (edu.dateRange.isNotBlank()) {
                                                Text(edu.dateRange, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val next = data.educations.toMutableList().apply { removeAt(index) }
                                                viewModel.updatePreviewData(data.copy(educations = next))
                                            }
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Bu eğitimi çıkar")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    viewModel.commitToExperiencePool(currentProfile) {
                                        onNavigateBack()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("commit_import_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Tek Dokunuşla Deneyim Havuzuna Aktar")
                            }
                        }
                    }
                }
            }
        }
    }
}
