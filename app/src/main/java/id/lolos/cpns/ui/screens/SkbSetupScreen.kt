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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.SkbFields
import id.lolos.cpns.core.SkbFormat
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
import id.lolos.cpns.ui.theme.WarningPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private fun paketHint(paketId: String): String =
    if (paketId == SkbFormat.ringkas.id) {
        "Cocok untuk latihan rutin sebelum mencoba paket penuh."
    } else {
        "Mensimulasikan CAT BKN SKB: 80 soal dalam 90 menit."
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkbSetupScreen(graph: AppGraph, onBack: () -> Unit, onStarted: (String) -> Unit) {
    var paketId by remember { mutableStateOf(SkbFormat.penuh.id) }
    val paket = SkbFormat.byId(paketId)
    var fieldId by remember { mutableStateOf(SkbFields.all.first().id) }
    val field = SkbFields.byId(fieldId)
    var formasi by remember { mutableStateOf("") }

    var generating by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    val scope = rememberCoroutineScope()
    val settings by graph.settings.state.collectAsStateWithLifecycle()
    val configured = settings.ai.isConfigured

    fun start() {
        if (generating) return
        generating = true
        error = null
        progress = 0f
        status = "Menyiapkan…"
        job = scope.launch {
            try {
                val s = graph.sessionFactory.createSkbTryout(
                    paket = paket,
                    field = field,
                    formasi = formasi.trim().ifEmpty { null },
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
            title = "Tryout SKB",
            subtitle = "Seleksi Kompetensi Bidang",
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
                                .background(WarningPalette.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = WarningPalette.content,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Tryout SKB CAT",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Simulasi Seleksi Kompetensi Bidang dengan timer, tanpa pembahasan sampai selesai — seperti CAT BKN. Soal dibuat AI sesuai bidang & formasi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Pilih Paket",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SkbFormat.pakets.forEach { p ->
                            ChoiceChip(
                                label = "${p.label} (${p.count} soal · ${p.durationSec / 60} menit)",
                                selected = paket.id == p.id,
                                onClick = { paketId = p.id },
                                enabled = !generating,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(WarningPalette.container)
                            .padding(12.dp),
                    ) {
                        Column {
                            Text(
                                text = paket.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = WarningPalette.content,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = paket.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningPalette.content,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = paketHint(paket.id),
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningPalette.content,
                            )
                        }
                    }
                }
            }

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
                                selected = field.id == f.id,
                                onClick = { fieldId = f.id },
                                enabled = !generating,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = field.shortDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Pilih bidang yang paling dekat dengan formasi incaranmu — soal mengikuti kompetensi bidang tersebut.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Formasi/Jabatan (opsional)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = formasi,
                        onValueChange = { formasi = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !generating,
                        singleLine = true,
                        placeholder = { Text("mis. Guru Kelas SD, Perawat Ahli Pertama, Analis SDM Aparatur") },
                        supportingText = { Text("Membuat soal lebih spesifik sesuai jabatan.") },
                    )
                }
            }

            item {
                AppCard {
                    Text(
                        text = "Aturan Penilaian",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    BulletLine("TWK/TIU/SKB: jawaban benar +5, salah atau tidak dijawab 0.")
                    BulletLine("Skor maksimal = jumlah soal × 5. Skor ditampilkan dalam skala 100 di halaman hasil.")
                    BulletLine("CAT SKB: 80 soal/90 menit (jabatan dominan hitungan) atau 100 soal/90 menit.")
                    BulletLine("Waktu tiap paket berjalan sekali jalan — tidak ada pembahasan sampai sesi selesai.")
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(InfoPalette.container)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "Di seleksi instansi, SKB berbobot 60% dan SKD 40% dari nilai akhir (bila keduanya diikuti).",
                            style = MaterialTheme.typography.bodySmall,
                            color = InfoPalette.content,
                        )
                    }
                }
            }

            item {
                val summary = buildString {
                    append("AI akan membuat ${paket.count} soal SKB ${field.label}")
                    val f = formasi.trim()
                    if (f.isNotEmpty()) append(" untuk formasi $f")
                    append(". Waktu pengerjaan ${paket.durationSec / 60} menit.")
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
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Pembuatan ${paket.count} soal bisa memakan beberapa menit tergantung penyedia AI. Tetap di halaman ini selama proses berjalan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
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
                    title = "Membuat soal tryout SKB…",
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
                    text = "Mulai Tryout",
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

@Composable
private fun BulletLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
