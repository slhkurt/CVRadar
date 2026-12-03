package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CareerNote
import com.example.data.model.CareerNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSender
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.ui.components.ChatQuotaBadgeCard
import com.example.util.ads.RewardedAdManager
import com.example.util.firebase.UiState
import com.example.viewmodel.CareerAdvisorViewModel

@Composable
fun CareerAdvisorScreen(
    viewModel: CareerAdvisorViewModel,
    profile: UserProfile,
    experiences: List<ExperienceItem>,
    projects: List<ProjectItem>,
    educations: List<EducationItem>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val quota by viewModel.quotaState.collectAsStateWithLifecycle()
    val streamingResponse by viewModel.streamingResponse.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val isAdLoading by RewardedAdManager.isAdLoading.collectAsStateWithLifecycle()

    var inputMessage by remember { mutableStateOf("") }
    var showNotesDialog by remember { mutableStateOf(false) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        RewardedAdManager.preloadAd(context)
    }

    LaunchedEffect(messages.size, streamingResponse) {
        val total = messages.size + (if (streamingResponse != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    val quickPrompts = listOf(
        "Hangi işlere ve nasıl başvurmalıyım?",
        "Hangi eğitimleri / sertifikaları almalıyım?",
        "Deneyim havuzumdaki en güçlü yönlerim neler?"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quota / 30-Min MM:SS Countdown Badge
            ChatQuotaBadgeCard(
                quota = quota,
                isAdLoading = isAdLoading,
                onWatchAdClick = {
                    val activity = context as? Activity
                    if (activity == null) {
                        viewModel.notifyAdFailed("Reklam göstermek için Activity bağlamı gerekli.")
                        return@ChatQuotaBadgeCard
                    }
                    RewardedAdManager.showRewardedAdForChatStep(
                        activity = activity,
                        onRewardEarnedAndClosed = {
                            viewModel.onRewardedAdStepCompleted(profile)
                        },
                        onClosedWithoutReward = {
                            viewModel.notifyAdClosedEarly()
                        },
                        onAdLoadFailed = { msg ->
                            viewModel.notifyAdFailed(msg)
                        }
                    )
                }
            )

            // Personal Notes Bar + Quick Prompts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kişisel Notlar (${notes.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = { showNotesDialog = true },
                    modifier = Modifier.testTag("manage_career_notes_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.NoteAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Notlarım (${notes.size})")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    AssistChip(
                        onClick = {
                            viewModel.sendMessage(
                                text = prompt,
                                profile = profile,
                                experiences = experiences,
                                projects = projects,
                                educations = educations,
                                notes = notes,
                                history = messages
                            )
                        },
                        enabled = !isSending && quota.canSendMessage,
                        label = { Text(prompt) }
                    )
                }
            }

            // Chat History Thread
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                if (messages.isEmpty() && streamingResponse == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Yapay Zeka Kariyer & Eğitim Danışmanı",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Deneyim havuzunuz ve kişisel notlarınız otomatik bağlam olarak kullanılır. Yukarıdaki hazır sorulardan birine dokunun veya kendi sorunuzu yazın.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messages, key = { it.id.ifBlank { "${it.sender}_${it.text.hashCode()}" } }) { msg ->
                            ChatBubble(message = msg)
                        }
                        if (streamingResponse != null) {
                            item {
                                ChatBubble(
                                    message = ChatMessage(
                                        sender = ChatSender.ASSISTANT.name,
                                        text = streamingResponse!!.ifBlank { "Yanıt hazırlanıyor..." }
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Composer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputMessage,
                    onValueChange = { inputMessage = it },
                    placeholder = {
                        Text(
                            if (quota.canSendMessage) "Kariyer veya eğitim sorunuzu yazın..."
                            else "Devam etmek için yukarıdan 2 reklam izleyin..."
                        )
                    },
                    enabled = quota.canSendMessage && !isSending,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("advisor_message_input")
                )
                FilledIconButton(
                    onClick = {
                        val toSend = inputMessage
                        inputMessage = ""
                        viewModel.sendMessage(
                            text = toSend,
                            profile = profile,
                            experiences = experiences,
                            projects = projects,
                            educations = educations,
                            notes = notes,
                            history = messages
                        )
                    },
                    enabled = quota.canSendMessage && !isSending && inputMessage.isNotBlank(),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("send_advisor_message_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder")
                    }
                }
            }
        }
    }

    if (showNotesDialog) {
        CareerNotesDialog(
            notes = notes,
            onDismiss = { showNotesDialog = false },
            onSaveNote = { note -> viewModel.saveCareerNote(note) },
            onDeleteNote = { id -> viewModel.deleteCareerNote(id) }
        )
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = ChatSender.fromCode(message.sender) == ChatSender.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(16.dp),
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun CareerNotesDialog(
    notes: List<CareerNote>,
    onDismiss: () -> Unit,
    onSaveNote: (CareerNote) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CareerNoteCategory.GOAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kişisel Kariyer Notlarım") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Text(
                        "Bu notlar yapay zeka kariyer danışmanının size özel öneri sunmasında bağlam olarak kullanılır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        CareerNoteCategory.entries.forEachIndexed { idx, cat ->
                            SegmentedButton(
                                selected = category == cat,
                                onClick = { category = cat },
                                shape = SegmentedButtonDefaults.itemShape(idx, CareerNoteCategory.entries.size)
                            ) {
                                Text(cat.labelTr, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Not Başlığı*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Not İçeriği*") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Button(
                        onClick = {
                            onSaveNote(
                                CareerNote(
                                    title = title,
                                    content = content,
                                    category = category.name
                                )
                            )
                            title = ""
                            content = ""
                        },
                        enabled = title.isNotBlank() && content.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Not Ekle")
                    }
                }
                items(notes, key = { it.id }) { note ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "[${CareerNoteCategory.fromCode(note.category).labelTr}] ${note.title}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(note.content, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Notu sil",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}
