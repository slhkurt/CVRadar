package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EducationItem
import com.example.data.model.EducationItemType
import com.example.data.model.ExperienceItem
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.model.WorkPreference
import com.example.ui.components.AirySectionHeader
import com.example.ui.components.EmptyPoolStateCard
import com.example.ui.components.KeywordChipFlow
import com.example.ui.components.KeywordChipTone
import com.example.util.firebase.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperiencePoolScreen(
    profileState: UiState<UserProfile>,
    experiencesState: UiState<List<ExperienceItem>>,
    projectsState: UiState<List<ProjectItem>>,
    educationsState: UiState<List<EducationItem>>,
    onOpenImportCv: (Int) -> Unit,
    onOpenUpdateProfile: () -> Unit,
    onSaveExperience: (ExperienceItem, () -> Unit) -> Unit,
    onDeleteExperience: (String) -> Unit,
    onSaveProject: (ProjectItem, () -> Unit) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSaveEducation: (EducationItem, () -> Unit) -> Unit,
    onDeleteEducation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingExperience by remember { mutableStateOf<ExperienceItem?>(null) }
    var editingProject by remember { mutableStateOf<ProjectItem?>(null) }
    var editingEducation by remember { mutableStateOf<EducationItem?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (profileState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyPoolStateCard(
                        icon = Icons.Filled.Badge,
                        title = "Profil yüklenemedi",
                        description = profileState.message
                    )
                }
            }
            is UiState.Success -> {
                val profile = profileState.data
                val experiences = (experiencesState as? UiState.Success)?.data.orEmpty()
                val projects = (projectsState as? UiState.Success)?.data.orEmpty()
                val educations = (educationsState as? UiState.Success)?.data.orEmpty()

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Profile Summary Card
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.fullName.ifBlank { "Profilinizi Tamamlayın" },
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = profile.headline.ifBlank { "Meslek / Unvan eklenmedi" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onOpenUpdateProfile,
                                        modifier = Modifier.testTag("open_update_profile_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Düzenle")
                                    }
                                }

                                val metaParts = listOfNotNull(
                                    profile.city.takeIf { it.isNotBlank() },
                                    WorkPreference.fromCode(profile.workPreference).labelTr,
                                    profile.email.takeIf { it.isNotBlank() }
                                )
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (profile.linkedinUrl.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Link,
                                                contentDescription = "LinkedIn Profili",
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = profile.linkedinUrl,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Free Import Quick Action Cards
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            QuickActionImportCard(
                                title = "Var Olan CV'yi Yükle",
                                subtitle = "Ücretsiz .pdf / .docx",
                                icon = Icons.Filled.UploadFile,
                                onClick = { onOpenImportCv(0) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_cv_quick_card")
                            )
                            QuickActionImportCard(
                                title = "LinkedIn'den Aktar",
                                subtitle = "Ücretsiz PDF / Metin",
                                icon = Icons.Filled.Link,
                                onClick = { onOpenImportCv(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_linkedin_quick_card")
                            )
                        }
                    }

                    // Work Experiences Section
                    item {
                        AirySectionHeader(
                            title = "İş Deneyimleri",
                            subtitle = "${experiences.size} kalıcı kayıt",
                            trailing = {
                                FilledTonalButton(
                                    onClick = { editingExperience = ExperienceItem() },
                                    modifier = Modifier.testTag("add_experience_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ekle")
                                }
                            }
                        )
                    }

                    if (experiences.isEmpty()) {
                        item {
                            EmptyPoolStateCard(
                                icon = Icons.Filled.WorkOutline,
                                title = "Henüz iş deneyimi eklenmedi",
                                description = "Mevcut CV'nizi yükleyerek otomatik doldurabilir veya manuel olarak ekleyebilirsiniz.",
                                actionLabel = "İlk Deneyimi Ekle",
                                onAction = { editingExperience = ExperienceItem() }
                            )
                        }
                    } else {
                        items(experiences, key = { it.id }) { exp ->
                            ExperiencePoolCard(
                                item = exp,
                                onEdit = { editingExperience = exp },
                                onDelete = { onDeleteExperience(exp.id) }
                            )
                        }
                    }

                    // Projects Section
                    item {
                        AirySectionHeader(
                            title = "Projeler",
                            subtitle = "${projects.size} kayıt",
                            trailing = {
                                FilledTonalButton(
                                    onClick = { editingProject = ProjectItem() },
                                    modifier = Modifier.testTag("add_project_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ekle")
                                }
                            }
                        )
                    }

                    if (projects.isEmpty()) {
                        item {
                            EmptyPoolStateCard(
                                icon = Icons.Filled.Code,
                                title = "Henüz proje eklenmedi",
                                description = "Öne çıkan projelerinizi ve kullandığınız teknolojileri ekleyin.",
                                actionLabel = "Proje Ekle",
                                onAction = { editingProject = ProjectItem() }
                            )
                        }
                    } else {
                        items(projects, key = { it.id }) { proj ->
                            ProjectPoolCard(
                                item = proj,
                                onEdit = { editingProject = proj },
                                onDelete = { onDeleteProject(proj.id) }
                            )
                        }
                    }

                    // Education & Certificates Section
                    item {
                        AirySectionHeader(
                            title = "Eğitim & Sertifikalar",
                            subtitle = "${educations.size} kayıt",
                            trailing = {
                                FilledTonalButton(
                                    onClick = { editingEducation = EducationItem() },
                                    modifier = Modifier.testTag("add_education_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ekle")
                                }
                            }
                        )
                    }

                    if (educations.isEmpty()) {
                        item {
                            EmptyPoolStateCard(
                                icon = Icons.Filled.School,
                                title = "Eğitim veya sertifika kaydı yok",
                                description = "Üniversite, kurs ve mesleki sertifikalarınızı havuza ekleyin.",
                                actionLabel = "Eğitim / Sertifika Ekle",
                                onAction = { editingEducation = EducationItem() }
                            )
                        }
                    } else {
                        items(educations, key = { it.id }) { edu ->
                            EducationPoolCard(
                                item = edu,
                                onEdit = { editingEducation = edu },
                                onDelete = { onDeleteEducation(edu.id) }
                            )
                        }
                    }

                    // Skills Section
                    item {
                        AirySectionHeader(
                            title = "Beceriler & Araçlar",
                            subtitle = "Kişisel bilgiler ekranından düzenlenebilir",
                            trailing = {
                                OutlinedButton(
                                    onClick = onOpenUpdateProfile,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Yönet")
                                }
                            }
                        )
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                if (profile.skills.isEmpty()) {
                                    Text(
                                        text = "Henüz beceri eklenmedi. Bilgilerimi Güncelle ekranından virgülle ayırarak ekleyebilirsiniz.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    KeywordChipFlow(
                                        keywords = profile.skills,
                                        tone = KeywordChipTone.NEUTRAL
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    editingExperience?.let { initial ->
        ExperienceEditorDialog(
            initial = initial,
            onDismiss = { editingExperience = null },
            onSave = { updated ->
                onSaveExperience(updated) { editingExperience = null }
            }
        )
    }

    editingProject?.let { initial ->
        ProjectEditorDialog(
            initial = initial,
            onDismiss = { editingProject = null },
            onSave = { updated ->
                onSaveProject(updated) { editingProject = null }
            }
        )
    }

    editingEducation?.let { initial ->
        EducationEditorDialog(
            initial = initial,
            onDismiss = { editingEducation = null },
            onSave = { updated ->
                onSaveEducation(updated) { editingEducation = null }
            }
        )
    }
}

@Composable
private fun QuickActionImportCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ExperiencePoolCard(
    item: ExperienceItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.roleTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = listOf(item.company, item.dateRange, item.location)
                            .filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Deneyimi düzenle")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Deneyimi sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (item.responsibilities.isNotBlank()) {
                Text(
                    text = item.responsibilities,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (item.metrics.isNotBlank()) {
                Text(
                    text = "Çıktı: ${item.metrics}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
            if (item.tools.isNotEmpty()) {
                KeywordChipFlow(keywords = item.tools, tone = KeywordChipTone.NEUTRAL)
            }
        }
    }
}

@Composable
private fun ProjectPoolCard(
    item: ProjectItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = listOf(item.role, item.dateRange).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Projeyi düzenle")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Projeyi sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (item.description.isNotBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
            }
            if (item.impact.isNotBlank()) {
                Text(
                    text = "Etki: ${item.impact}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (item.technologies.isNotEmpty()) {
                KeywordChipFlow(keywords = item.technologies, tone = KeywordChipTone.NEUTRAL)
            }
        }
    }
}

@Composable
private fun EducationPoolCard(
    item: EducationItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeLabel = EducationItemType.fromCode(item.itemType).labelTr
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.degreeOrCertificate,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = listOf(item.institution, item.fieldOfStudy, item.dateRange)
                            .filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Eğitimi düzenle")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eğitimi sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (item.details.isNotBlank()) {
                Text(item.details, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ExperienceEditorDialog(
    initial: ExperienceItem,
    onDismiss: () -> Unit,
    onSave: (ExperienceItem) -> Unit
) {
    var roleTitle by remember { mutableStateOf(initial.roleTitle) }
    var company by remember { mutableStateOf(initial.company) }
    var dateRange by remember { mutableStateOf(initial.dateRange) }
    var location by remember { mutableStateOf(initial.location) }
    var responsibilities by remember { mutableStateOf(initial.responsibilities) }
    var toolsText by remember { mutableStateOf(initial.tools.joinToString(", ")) }
    var metrics by remember { mutableStateOf(initial.metrics) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "İş Deneyimi Ekle" else "İş Deneyimini Düzenle") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = roleTitle,
                        onValueChange = { roleTitle = it },
                        label = { Text("Pozisyon*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = company,
                        onValueChange = { company = it },
                        label = { Text("Şirket / Kurum*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = dateRange,
                        onValueChange = { dateRange = it },
                        label = { Text("Tarih Aralığı (örn. 2022 - 2025)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Şehir / Çalışma Tipi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = responsibilities,
                        onValueChange = { responsibilities = it },
                        label = { Text("Sorumluluklar") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = toolsText,
                        onValueChange = { toolsText = it },
                        label = { Text("Kullanılan Araçlar (virgülle ayırın)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = metrics,
                        onValueChange = { metrics = it },
                        label = { Text("Çıktılar / Ölçülebilir Metrikler") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tools = toolsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        initial.copy(
                            roleTitle = roleTitle,
                            company = company,
                            dateRange = dateRange,
                            location = location,
                            responsibilities = responsibilities,
                            tools = tools,
                            metrics = metrics
                        )
                    )
                },
                enabled = roleTitle.isNotBlank() && company.isNotBlank()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
fun ProjectEditorDialog(
    initial: ProjectItem,
    onDismiss: () -> Unit,
    onSave: (ProjectItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var role by remember { mutableStateOf(initial.role) }
    var dateRange by remember { mutableStateOf(initial.dateRange) }
    var description by remember { mutableStateOf(initial.description) }
    var techText by remember { mutableStateOf(initial.technologies.joinToString(", ")) }
    var impact by remember { mutableStateOf(initial.impact) }
    var linkUrl by remember { mutableStateOf(initial.linkUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Proje Ekle" else "Projeyi Düzenle") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Proje Adı*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Rolünüz") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = dateRange,
                        onValueChange = { dateRange = it },
                        label = { Text("Dönem") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Açıklama") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = techText,
                        onValueChange = { techText = it },
                        label = { Text("Teknolojiler (virgülle ayırın)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = impact,
                        onValueChange = { impact = it },
                        label = { Text("Etki / Sonuç") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("Bağlantı (isteğe bağlı)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val techs = techText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        initial.copy(
                            name = name,
                            role = role,
                            dateRange = dateRange,
                            description = description,
                            technologies = techs,
                            impact = impact,
                            linkUrl = linkUrl
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
fun EducationEditorDialog(
    initial: EducationItem,
    onDismiss: () -> Unit,
    onSave: (EducationItem) -> Unit
) {
    var institution by remember { mutableStateOf(initial.institution) }
    var degree by remember { mutableStateOf(initial.degreeOrCertificate) }
    var field by remember { mutableStateOf(initial.fieldOfStudy) }
    var dateRange by remember { mutableStateOf(initial.dateRange) }
    var itemType by remember { mutableStateOf(EducationItemType.fromCode(initial.itemType)) }
    var details by remember { mutableStateOf(initial.details) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Eğitim / Sertifika Ekle" else "Eğitimi Düzenle") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        EducationItemType.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = itemType == option,
                                onClick = { itemType = option },
                                shape = SegmentedButtonDefaults.itemShape(index, EducationItemType.entries.size)
                            ) {
                                Text(option.labelTr)
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it },
                        label = { Text("Kurum / Üniversite*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = degree,
                        onValueChange = { degree = it },
                        label = { Text("Derece / Sertifika Adı*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = field,
                        onValueChange = { field = it },
                        label = { Text("Bölüm / Alan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = dateRange,
                        onValueChange = { dateRange = it },
                        label = { Text("Tarih") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Notlar / Detay") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            institution = institution,
                            degreeOrCertificate = degree,
                            fieldOfStudy = field,
                            dateRange = dateRange,
                            itemType = itemType.name,
                            details = details
                        )
                    )
                },
                enabled = institution.isNotBlank() && degree.isNotBlank()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
