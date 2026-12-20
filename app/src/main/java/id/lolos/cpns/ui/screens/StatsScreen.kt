package id.lolos.cpns.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.SectionStat
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionBrief
import id.lolos.cpns.core.StatsCalculator
import id.lolos.cpns.core.StatsOverview
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.EmptyState
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.LoadingBlock
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.ProgressBar
import id.lolos.cpns.ui.components.SectionBadge
import id.lolos.cpns.ui.theme.Brand
import id.lolos.cpns.ui.theme.DangerPalette
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.SuccessPalette
import java.time.LocalDate

/**
 * Tab Statistik & Progres. Dirender di dalam Scaffold + bottom nav milik MainActivity,
 * jadi layar ini tidak menambah padding sistem atau Scaffold sendiri.
 */
@Composable
fun StatsScreen(graph: AppGraph, onOpenResult: (String) -> Unit) {
    var sessions by remember { mutableStateOf<List<Session>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        try {
            sessions = graph.repo.listFinishedSessions(500)
            loadError = null
        } catch (t: Throwable) {
            loadError = friendlyAiMessage(t)
        }
    }

    val stats = remember(sessions) { sessions?.let { StatsCalculator.compute(it) } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Statistik & Progres",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Rekap belajar dari sesi yang sudah selesai",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { refreshKey++ }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        val error = loadError
        if (error != null) {
            item(key = "error") {
                ErrorCard(message = error, onRetry = { refreshKey++ })
            }
        }

        if (sessions == null && loadError == null) {
            item(key = "loading") { LoadingBlock("Menghitung statistik…") }
        }

        val overview = stats
        if (overview != null && !overview.hasData) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = "Belum ada data belajar",
                    message = "Selesaikan simulasi, tryout SKB, latihan, atau review untuk melihat statistik dan progresmu di sini.",
                )
            }
        }

        if (overview != null && overview.hasData) {
            item(key = "metrics1") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "Sesi Selesai",
                        value = "${overview.totalSessions}",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "Soal Dikerjakan",
                        value = "${overview.totalQuestions}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item(key = "metrics2") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "Akurasi (skor penuh)",
                        value = "${overview.accuracyPercent}%",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "Rata-rata Skor",
                        value = "${overview.averagePercent}%",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "quick") {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuickStat(
                            icon = Icons.Rounded.LocalFireDepartment,
                            value = "${overview.currentStreakDays}",
                            label = "hari beruntun",
                            modifier = Modifier.weight(1f),
                        )
                        QuickStat(
                            icon = Icons.Rounded.EmojiEvents,
                            value = "${overview.studyDays}",
                            label = "hari aktif",
                            modifier = Modifier.weight(1f),
                        )
                        QuickStat(
                            icon = Icons.Rounded.Timer,
                            value = Fmt.duration(overview.totalStudySec),
                            label = "durasi belajar",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "simulation") {
                SimulationCard(overview)
            }

            item(key = "week") {
                WeekChartCard(overview)
            }

            item(key = "sectionsTitle") {
                Text(
                    text = "Penguasaan per Subtes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (overview.perSection.isEmpty()) {
                item(key = "sectionsEmpty") {
                    AppCard {
                        Text(
                            text = "Belum ada subtes yang tercatat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(overview.perSection, key = { "sec_${it.section}" }) { sec ->
                    SectionStatCard(sec)
                }
                item(key = "sectionsNote") {
                    Text(
                        text = "Skor penuh = 5 poin untuk TWK/TIU/TKP/SKB; untuk TKP berarti opsi berskor 5.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "historyTitle") {
                Text(
                    text = "Riwayat Sesi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (overview.recentSessions.isEmpty()) {
                item(key = "historyEmpty") {
                    AppCard {
                        Text(
                            text = "Belum ada sesi selesai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(overview.recentSessions, key = { "brief_${it.id}" }) { brief ->
                    SessionBriefCard(brief = brief, onClick = { onOpenResult(brief.id) })
                }
            }

            item(key = "footer") {
                Text(
                    text = "Statistik dihitung dari sesi yang selesai di perangkat ini. Data tidak dikirim ke server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.heightIn(min = 100.dp), contentPadding = PaddingValues(14.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QuickStat(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun SimulationCard(stats: StatsOverview) {
    AppCard {
        Text(
            text = "Simulasi SKD",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        if (stats.simulationCount > 0) {
            Text(
                text = "Lulus ${stats.simulationPassed} dari ${stats.simulationCount} simulasi",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            ProgressBar(
                progress = stats.simulationPassed / stats.simulationCount.toFloat(),
                color = Brand.Green,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Skor tertinggi: ${stats.bestSkdScore?.let { Fmt.score(it) } ?: "-"} / 550 · Passing grade total 311 (TWK 65 · TIU 80 · TKP 166)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = "Belum ada simulasi SKD. Coba Simulasi CAT SKD dari Beranda.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeekChartCard(stats: StatsOverview) {
    val days = stats.last7Days
    val maxQuestions = days.maxOfOrNull { it.questions } ?: 0
    val today = remember { LocalDate.now() }
    AppCard {
        Text(
            text = "Aktivitas 7 Hari Terakhir",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Jumlah soal dikerjakan per hari",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { day ->
                val isToday = day.date == today
                val barHeight = if (day.questions <= 0) {
                    4.dp
                } else {
                    (8f + 70f * day.questions / maxQuestions.coerceAtLeast(1)).dp
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = if (day.questions > 0) "${day.questions}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                if (day.questions > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionStatCard(sec: SectionStat) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionBadge(section = sec.section, long = true)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${Fmt.score(sec.score)}/${Fmt.score(sec.maxScore)}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(progress = sec.accuracyPercent / 100f)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Skor penuh ${sec.correct}/${sec.questions} soal · akurasi ${sec.accuracyPercent}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SessionBriefCard(brief: SessionBrief, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = brief.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill(text = Modes.label(brief.mode), palette = InfoPalette)
                    if (brief.mode == Modes.SIMULASI_SKD) {
                        Pill(
                            text = if (brief.passed == true) "LULUS" else "BELUM",
                            palette = if (brief.passed == true) SuccessPalette else DangerPalette,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Fmt.dateTime(brief.finishedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${brief.totalScore}/${brief.maxScore}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${brief.percent}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
