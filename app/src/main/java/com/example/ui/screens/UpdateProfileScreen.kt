package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.TextEncodingUtil
import com.example.data.model.UserProfile
import com.example.data.model.WorkPreference
import com.example.viewmodel.ProfileViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UpdateProfileScreen(
    profile: UserProfile,
    isSaving: Boolean,
    darkThemeEnabled: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var headline by remember(profile) { mutableStateOf(profile.headline) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var city by remember(profile) { mutableStateOf(profile.city) }
    var workPreference by remember(profile) { mutableStateOf(WorkPreference.fromCode(profile.workPreference)) }
    var linkedinUrl by remember(profile) { mutableStateOf(profile.linkedinUrl) }
    var githubUrl by remember(profile) { mutableStateOf(profile.githubUrl) }
    var portfolioUrl by remember(profile) { mutableStateOf(profile.portfolioUrl) }
    var summaryNote by remember(profile) { mutableStateOf(profile.summaryNote) }
    var skillsText by remember(profile) { mutableStateOf(profile.skills.joinToString(", ")) }
    var asciiModeEnabled by remember(profile) { mutableStateOf(profile.asciiModeEnabled) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val isLinkedinValid = TextEncodingUtil.isValidLinkedInUrl(linkedinUrl)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bilgilerimi Güncelle") },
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
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Kişisel Bilgiler & Bağlantılar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Ad Soyad*") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_fullname_input")
                            )
                            OutlinedTextField(
                                value = headline,
                                onValueChange = { headline = it },
                                label = { Text("Meslek / Unvan (örn. Senior Android Developer)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_headline_input")
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("İletişim E-postası") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Telefon") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("Şehir") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text("Çalışma Şekli Tercihi", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WorkPreference.entries.forEach { pref ->
                                    FilterChip(
                                        selected = workPreference == pref,
                                        onClick = { workPreference = pref },
                                        label = { Text(pref.labelTr) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = linkedinUrl,
                                onValueChange = { linkedinUrl = it },
                                label = { Text("LinkedIn Profil URL") },
                                placeholder = { Text("https://www.linkedin.com/in/kullaniciadi") },
                                isError = !isLinkedinValid,
                                supportingText = {
                                    if (!isLinkedinValid) {
                                        Text("Geçerli bir LinkedIn bağlantısı girin (https://linkedin.com/...)")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_linkedin_input")
                            )

                            OutlinedTextField(
                                value = githubUrl,
                                onValueChange = { githubUrl = it },
                                label = { Text("GitHub URL (isteğe bağlı)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = portfolioUrl,
                                onValueChange = { portfolioUrl = it },
                                label = { Text("Portfolyo / Web Sitesi (isteğe bağlı)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = summaryNote,
                                onValueChange = { summaryNote = it },
                                label = { Text("Kısa Profesyonel Özet Notunuz") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = skillsText,
                                onValueChange = { skillsText = it },
                                label = { Text("Beceriler & Araçlar (virgülle ayırın)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("profile_skills_input")
                            )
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
                            Text("Görünüm & Karakter Tercihleri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Koyu Mod (Obsidyen)", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Varsayılan ferah açık yüzey yerine koyu antrasit tema",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = darkThemeEnabled,
                                    onCheckedChange = onToggleDarkTheme
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sade ASCII Dönüştürme", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Varsayılan kapalıdır (tam UTF-8 korunur). Yalnızca eski ATS sistemleri için açın.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = asciiModeEnabled,
                                    onCheckedChange = { asciiModeEnabled = it }
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            val parsedSkills = skillsText.split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                            viewModel.updateUserProfile(
                                profile.copy(
                                    fullName = fullName,
                                    headline = headline,
                                    email = email,
                                    phone = phone,
                                    city = city,
                                    workPreference = workPreference.name,
                                    linkedinUrl = linkedinUrl,
                                    githubUrl = githubUrl,
                                    portfolioUrl = portfolioUrl,
                                    summaryNote = summaryNote,
                                    skills = parsedSkills,
                                    asciiModeEnabled = asciiModeEnabled
                                )
                            ) {
                                onNavigateBack()
                            }
                        },
                        enabled = !isSaving && isLinkedinValid && fullName.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_profile_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSaving) "Kaydediliyor..." else "Değişiklikleri Kaydet")
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            signOutUser(credentialManager, scope)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Hesaptan Çıkış Yap")
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_all_data_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tüm Verilerimi Temizle")
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Tüm Verileri Temizle?") },
            text = {
                Text(
                    "Deneyim havuzunuzdaki tüm iş deneyimleri, projeler, eğitimler, CV versiyonları, notlar ve sohbet geçmişi kalıcı olarak silinecek. Bu işlem geri alınamaz."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearAllUserData { onNavigateBack() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Evet, Temizle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Vazgeç") }
            }
        )
    }
}
