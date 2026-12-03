package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AtsBreakdownBar
import com.example.ui.components.AtsScoreRing
import com.example.ui.components.KeywordChipFlow
import com.example.ui.components.KeywordChipTone
import com.example.util.ads.RewardedAdManager
import com.example.util.pdf.AtsPdfGenerator
import com.example.viewmodel.CvGenUiState
import com.example.viewmodel.CvGeneratorViewModel
import com.example.viewmodel.PdfExportUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtsResultScreen(
    viewModel: CvGeneratorViewModel,
    candidateName: String,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pdfGenerator = remember(context) { AtsPdfGenerator(context.applicationContext) }

    val genState by viewModel.genState.collectAsStateWithLifecycle()
    val pdfExportState by viewModel.pdfExportState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        RewardedAdManager.preloadAd(context)
    }

    LaunchedEffect(pdfExportState) {
        val infoState = pdfExportState as? PdfExportUiState.InfoOrError
        if (infoState != null) {
            snackbarHostState.showSnackbar(infoState.message)
            viewModel.clearPdfInfoMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("ATS Analizi & CV Sonucu") },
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
            val success = genState as? CvGenUiState.Success
            if (success == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Henüz oluşturulmuş bir CV sonucu yok.")
                }
            } else {
                val result = success.result
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // ATS Score Ring & Breakdown Card
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AtsScoreRing(score = result.breakdown.overallScore)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = result.targetRole,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${result.languageLabel} • ${result.focusMode.labelTr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Ücretsiz 0–100 ATS Puanı & Kırılım",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = "Tek sütunlu, tam UTF-8 ve ayrıştırılabilir ATS formatı.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AtsBreakdownBar("Anahtar Kelime & Yetkinlik Eşleşmesi", result.breakdown.keywordMatchScore)
                                AtsBreakdownBar("Ayrıştırılabilirlik & Yapı", result.breakdown.parsabilityStructureScore)
                                AtsBreakdownBar("Rol & Sorumluluk Netliği", result.breakdown.roleClarityScore)
                                AtsBreakdownBar("Tamlık & Güncellik", result.breakdown.completenessRecencyScore)
                            }
                        }
                    }

                    // Direct PDF Download CTA (1 Rewarded Ad -> Auto A4 UTF-8 PDF to Downloads)
                    item {
                        val isBusy = pdfExportState is PdfExportUiState.WaitingForAd ||
                            pdfExportState is PdfExportUiState.GeneratingPdf

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "A4 ATS PDF İndir (${result.languageLabel} • UTF-8)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tek reklamı sonuna kadar izlediğinizde seçilebilir metin katmanlı A4 PDF otomatik olarak Downloads klasörünüze indirilir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        val activity = context as? Activity
                                        if (activity == null) {
                                            viewModel.setPdfError("PDF indirme için Activity bağlamı gerekli.")
                                            return@Button
                                        }
                                        viewModel.setWaitingForAd()
                                        RewardedAdManager.showRewardedAdForPdf(
                                            activity = activity,
                                            onRewardEarnedAndClosed = {
                                                viewModel.exportPdfNow(pdfGenerator, candidateName)
                                            },
                                            onClosedWithoutReward = {
                                                viewModel.setPdfAdCancelled()
                                            },
                                            onAdLoadFailed = { msg ->
                                                viewModel.setPdfError(msg)
                                            }
                                        )
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("download_pdf_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            if (pdfExportState is PdfExportUiState.WaitingForAd) {
                                                "Ödüllü Reklam Hazırlanıyor..."
                                            } else {
                                                "A4 PDF Oluşturuluyor..."
                                            }
                                        )
                                    } else {
                                        Icon(Icons.Filled.Download, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("PDF Olarak İndir")
                                    }
                                }

                                if (pdfExportState is PdfExportUiState.Saved) {
                                    val saved = (pdfExportState as PdfExportUiState.Saved).export
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "İndirildi: ${saved.displayLocation}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                            setDataAndType(saved.uri, "application/pdf")
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        runCatching { context.startActivity(viewIntent) }
                                                            .onFailure {
                                                                scope.launch {
                                                                    snackbarHostState.showSnackbar("PDF görüntüleyici bulunamadı.")
                                                                }
                                                            }
                                                    },
                                                    modifier = Modifier.weight(1f).testTag("open_pdf_button")
                                                ) {
                                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("PDF'i Aç")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "application/pdf"
                                                            putExtra(Intent.EXTRA_STREAM, saved.uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(shareIntent, "CV PDF Paylaş"))
                                                    },
                                                    modifier = Modifier.weight(1f).testTag("share_pdf_button")
                                                ) {
                                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Paylaş")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Match Diff Summary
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
                                Text("Eşleşme Farkı Özeti", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                                if (result.matchedKeywords.isNotEmpty()) {
                                    Text("CV'de Hizalanan Anahtar Kelimeler", style = MaterialTheme.typography.labelLarge)
                                    KeywordChipFlow(result.matchedKeywords, KeywordChipTone.MATCHED)
                                }
                                if (result.missingKeywords.isNotEmpty()) {
                                    Text("Eksik Kalan Kritik Beceriler", style = MaterialTheme.typography.labelLarge)
                                    KeywordChipFlow(result.missingKeywords, KeywordChipTone.MISSING)
                                }
                                if (result.improvementTips.isNotEmpty()) {
                                    Text("Skoru Artırma Önerileri", style = MaterialTheme.typography.labelLarge)
                                    result.improvementTips.forEach { tip ->
                                        Text("• $tip", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    // Single-Column UTF-8 CV Preview + Copy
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
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("ATS Uyumlu CV Önizlemesi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(result.cvText))
                                            scope.launch { snackbarHostState.showSnackbar("CV metni panoya kopyalandı.") }
                                        },
                                        modifier = Modifier.testTag("copy_cv_text_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Metni Kopyala")
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = result.cvText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Cover Message Card
                    if (result.coverMessage.isNotBlank()) {
                        item {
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
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Kısa Başvuru Mesajı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(result.coverMessage))
                                                scope.launch { snackbarHostState.showSnackbar("Başvuru mesajı kopyalandı.") }
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Kopyala")
                                        }
                                    }
                                    Text(result.coverMessage, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    // Interview Prep Tips
                    if (result.interviewTips.isNotEmpty()) {
                        item {
                            Text("Mülakat Hazırlık Kartları", style = MaterialTheme.typography.titleLarge)
                        }
                        items(result.interviewTips) { tip ->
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.QuestionAnswer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Text(tip.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = tip.answerHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
}
