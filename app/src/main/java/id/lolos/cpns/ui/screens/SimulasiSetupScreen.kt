package id.lolos.cpns.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.PassingGrade
import id.lolos.cpns.core.Sections
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AiWarningCard
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.AppTopBar
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.components.ProgressPanel
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.components.SectionBadge
import id.lolos.cpns.ui.theme.Brand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Halaman persiapan simulasi CAT SKD: aturan resmi, penilaian, dan pembuatan soal AI. */
@Composable
fun SimulasiSetupScreen(
    graph: AppGraph,
    onBack: () -> Unit,
    onStarted: (String) -> Unit,
) {
    val settings by graph.settings.state.collectAsStateWithLifecycle()
    val configured = settings.ai.isConfigured
    val scope = rememberCoroutineScope()

    var generating by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var status by remember { mutableStateOf("Menyiapkan…") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun start() {
        if (generating) return
        generating = true
        error = null
        progress = 0f
        status = "Menyiapkan…"
        job = scope.launch {
            try {
                val session = graph.sessionFactory.createSkdSimulation { p, msg ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (generating) {
                            progress = p.coerceIn(0f, 1f)
                            status = msg
                        }
                    }
                }
                generating = false
                onStarted(session.id)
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
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = "Simulasi CAT SKD",
            subtitle = "Aturan resmi CAT BKN · 110 soal · 100 menit",
            onBack = { if (!generating) onBack() else job?.cancel() },
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionBadge(Sections.TWK)
                        SectionBadge(Sections.TIU)
                        SectionBadge(Sections.TKP)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Format Resmi SKD",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Satu sesi berisi tiga subtes berurutan sesuai aturan CAT BKN. " +
                            "Waktu tiap subtes berjalan sendiri dan tidak bisa dipindah ke subtes lain.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    SectionRow(
                        section = Sections.TWK,
                        detail = "30 soal · 30 menit · PG ${PassingGrade.TWK}",
                    )
                    Spacer(Modifier.height(8.dp))
                    SectionRow(
                        section = Sections.TIU,
                        detail = "35 soal · 35 menit · PG ${PassingGrade.TIU}",
                    )
                    Spacer(Modifier.height(8.dp))
                    SectionRow(
                        section = Sections.TKP,
                        detail = "45 soal · 45 menit · PG ${PassingGrade.TKP}",
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "110 soal · 100 menit · total PG ${PassingGrade.TOTAL}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            item(key = "penilaian") {
                AppCard {
                    Text(
                        text = "Cara Penilaian",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    BulletLine("TWK & TIU: jawaban benar +5, salah atau kosong 0.")
                    BulletLine("TKP: tiap opsi bernilai 1–5; skor soal mengikuti opsi yang dipilih.")
                    BulletLine(
                        "Lulus jika skor tiap subtes memenuhi passing grade " +
                            "(TWK ${PassingGrade.TWK}, TIU ${PassingGrade.TIU}, TKP ${PassingGrade.TKP})."
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Jawaban masih bisa diubah selama subtes berjalan. Setelah waktu subtes habis " +
                            "atau subtes diakhiri, kamu tidak bisa kembali ke subtes sebelumnya. " +
                            "Tanda \"Ragu-ragu\" hanya penanda untuk meninjau ulang, bukan jawaban.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "pembuatan") {
                AppCard {
                    Text(
                        text = "Pembuatan Soal oleh AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Soal dibuat saat tombol ditekan mengikuti kisi-kisi resmi (butuh internet & API key). " +
                            "Proses bisa memakan beberapa menit tergantung penyedia AI — tetap di halaman ini. " +
                            "Jika gagal di tengah jalan, tekan Coba lagi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!configured) {
                        Spacer(Modifier.height(12.dp))
                        AiWarningCard()
                    }
                }
            }

            if (generating) {
                item(key = "progress") {
                    ProgressPanel(
                        progress = progress,
                        title = "Menyusun soal simulasi",
                        message = status,
                    )
                }
            }

            error?.let { message ->
                item(key = "error") {
                    ErrorCard(message = message, onRetry = { start() })
                }
            }

            item(key = "catatan") {
                Text(
                    text = "Soal dibuat AI berdasarkan kisi-kisi resmi, bukan naskah resmi BKN. " +
                        "Selalu verifikasi konsep dan aturan terbaru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(Modifier.padding(16.dp)) {
            if (generating) {
                SecondaryButton(
                    text = "Batalkan pembuatan",
                    onClick = { job?.cancel() },
                )
            } else {
                PrimaryButton(
                    text = if (error != null) "Coba Lagi" else "Mulai Simulasi",
                    enabled = configured,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { start() },
                )
                if (!configured) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Atur API key di tab Pengaturan terlebih dahulu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionRow(section: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionBadge(section)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = Sections.longLabel(section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.Blue,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
