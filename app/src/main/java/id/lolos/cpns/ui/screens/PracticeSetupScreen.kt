package id.lolos.cpns.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.SkbFields
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AiWarningCard
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.AppTopBar
import id.lolos.cpns.ui.components.ChoiceChip
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.components.ProgressPanel
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.sectionPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CATEGORIES = listOf(Sections.TWK, Sections.TIU, Sections.TKP, Sections.SKB)
private val COUNTS = listOf(5, 10, 15, 20, 30)
private val DIFFICULTIES = listOf("Campuran", "Mudah", "Sedang", "Sulit", "HOTS")

private fun sectionDescription(section: String): String = when (section) {
    Sections.TWK -> "nasionalisme, integritas, bela negara, pilar negara, bahasa Indonesia."
    Sections.TIU -> "kemampuan verbal, numerik, dan figural."
    Sections.TKP -> "pelayanan publik, jejaring kerja, sosial budaya, TIK, profesionalisme, anti-radikalisme. Tiap opsi punya skor 1–5."
    Sections.SKB -> "kompetensi sesuai bidang & formasi yang dipilih."
    else -> ""
}

private fun difficultyDescription(difficulty: String): String = when (difficulty) {
    "Mudah" -> "Soal dasar untuk membangun pemahaman konsep."
    "Sedang" -> "Soal dengan tingkat kesulitan setara seleksi CPNS."
    "Sulit" -> "Soal menantang dengan pengecoh yang lebih rapat."
    "HOTS" -> "Soal analisis tingkat tinggi (HOTS): menganalisis, mengevaluasi, dan menyimpulkan."
    else -> "Perpaduan soal mudah, sedang, dan sulit agar terbiasa dengan variasi tryout."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeSetupScreen(graph: AppGraph, onBack: () -> Unit, onStarted: (String) -> Unit) {
    var section by remember { mutableStateOf(Sections.TWK) }
    var skbFieldId by remember { mutableStateOf(SkbFields.all.first().id) }
    var formasi by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(10) }
    var difficulty by remember { mutableStateOf("Campuran") }
    var topic by remember { mutableStateOf("") }

    var generating by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    val scope = rememberCoroutineScope()
    val settings by graph.settings.state.collectAsStateWithLifecycle()
    val configured = settings.ai.isConfigured

    val skbField = SkbFields.byId(skbFieldId)

    fun start() {
        if (generating) return
        generating = true
        error = null
        progress = 0f
        status = "Menyiapkan…"
        job = scope.launch {
            try {
                val s = graph.sessionFactory.createPractice(
                    section = section,
                    count = count,
                    topic = topic.trim().ifEmpty { null },
                    difficulty = difficulty,
                    field = if (section == Sections.SKB) SkbFields.byId(skbFieldId) else null,
                    formasi = if (section == Sections.SKB) formasi.trim().ifEmpty { null } else null,
                ) { p, msg ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (generating) {
                            progress = p.coerceIn(0f, 1f)
                            status = msg
                        }
                    }
                }
                generating = false
                onStarted(s.id)
            } catch (e: CancellationException) {
                generating = false
                progress = 0f
                status = "Dibatalkan"
            } catch (t: Throwable) {
                generating = false
                error = friendlyAiMessage(t)
            }
        }
    }

    BackHandler {
        if (generating) job?.cancel() else onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        AppTopBar(
            title = "Latihan",
            subtitle = "Latihan per Kategori",
            onBack = { if (generating) job?.cancel() else onBack() },
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(InfoPalette.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = InfoPalette.content,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Latihan per Kategori",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Soal dibuat AI sesuai kategori pilihanmu. Jawab satu per satu dan dapatkan umpan balik instan; pembahasan lengkap bisa ditanyakan ke Kak Lolos (AI).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Tidak ada batas waktu. Progres tersimpan otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Pilih Kategori",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CATEGORIES.forEach { cat ->
                            ChoiceChip(
                                label = Sections.label(cat),
                                selected = section == cat,
                                onClick = { section = cat },
                                enabled = !generating,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val palette = sectionPalette(section)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.container)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(Sections.longLabel(section))
                                }
                                append(" — ")
                                append(sectionDescription(section))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.content,
                        )
                    }
                }
            }

            if (section == Sections.SKB) {
                item {
                    AppCard {
                        Text(
                            text = "Bidang SKB",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SkbFields.all.forEach { f ->
                                ChoiceChip(
                                    label = f.label,
                                    selected = f.id == skbFieldId,
                                    onClick = { skbFieldId = f.id },
                                    enabled = !generating,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = skbField.shortDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = formasi,
                            onValueChange = { formasi = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !generating,
                            singleLine = true,
                            label = { Text("Formasi/jabatan (opsional)") },
                            placeholder = { Text("mis. Guru Kelas SD, Perawat, Analis SDM Aparatur") },
                        )
                    }
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Jumlah Soal",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        COUNTS.forEach { n ->
                            ChoiceChip(
                                label = n.toString(),
                                selected = count == n,
                                onClick = { count = n },
                                enabled = !generating,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Semakin banyak soal, semakin lama proses pembuatan oleh AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Tingkat Kesulitan",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DIFFICULTIES.forEach { d ->
                            ChoiceChip(
                                label = d,
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                enabled = !generating,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = difficultyDescription(difficulty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Fokus Topik (opsional)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !generating,
                        singleLine = true,
                        placeholder = { Text("mis. Silogisme, Pancasila, Pelayanan Publik") },
                        supportingText = { Text("Biarkan kosong agar topik bervariasi mengikuti kisi-kisi.") },
                    )
                }
            }

            item {
                val summary = buildString {
                    append("AI akan membuat $count soal ${Sections.label(section)}")
                    if (section == Sections.SKB) {
                        append(" bidang ${skbField.label}")
                        val f = formasi.trim()
                        if (f.isNotEmpty()) append(" untuk formasi $f")
                    }
                    append(" · Kesulitan: $difficulty.")
                    val t = topic.trim()
                    if (t.isNotEmpty()) append(" Fokus topik: $t.")
                }
                AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (error != null) {
                ErrorCard(
                    message = error.orEmpty(),
                    onRetry = { start() },
                )
            }
            if (!configured && !generating) {
                AiWarningCard()
            }
            if (generating) {
                ProgressPanel(
                    progress = progress,
                    title = "Membuat soal latihan…",
                    message = status.ifBlank { "Menyiapkan…" },
                )
            }
            if (generating) {
                SecondaryButton(
                    text = "Batalkan pembuatan",
                    onClick = { job?.cancel() },
                )
            } else {
                PrimaryButton(
                    text = "Mulai Latihan",
                    onClick = { start() },
                    enabled = configured,
                    loading = generating,
                    icon = Icons.Rounded.PlayArrow,
                )
                if (!configured) {
                    Text(
                        text = "Atur API key di tab Pengaturan terlebih dahulu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
