package id.lolos.cpns.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionBrief
import id.lolos.cpns.core.StatsCalculator
import id.lolos.cpns.core.StatsOverview
import id.lolos.cpns.core.answeredCount
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.Routes
import id.lolos.cpns.ui.components.AiWarningCard
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.BrandMark
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.components.ProgressBar
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.theme.Brand
import id.lolos.cpns.ui.theme.DangerPalette
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.SoftPalette
import id.lolos.cpns.ui.theme.SuccessPalette
import id.lolos.cpns.ui.theme.WarningPalette
import java.time.LocalDate
import java.time.LocalTime

/** Tab Beranda: sapaan, lanjutkan sesi, menu utama, progres, tips, dan aktivitas terbaru. */
@Composable
fun HomeScreen(graph: AppGraph, onNavigate: (String) -> Unit) {
    val settings by graph.settings.state.collectAsStateWithLifecycle()
    val reviewCount by graph.repo.reviewCount.collectAsStateWithLifecycle()
    var active by remember { mutableStateOf<Session?>(null) }
    var stats by remember { mutableStateOf<StatsOverview?>(null) }

    LaunchedEffect(Unit) {
        try {
            active = graph.repo.getActiveSession()
            val sessions = graph.repo.listFinishedSessions(200)
            stats = StatsCalculator.compute(sessions)
        } catch (_: Throwable) {
            // Biarkan null: kerangka tetap tampil tanpa data.
        }
    }

    val tips = remember { learningTips() }
    val tip = remember(tips) { tips[LocalDate.now().dayOfYear % tips.size] }
    val overview = stats

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Lolos CPNS",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = greeting(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!settings.ai.isConfigured) {
            item(key = "ai-warning") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiWarningCard()
                    SecondaryButton(
                        text = "Atur API key di Pengaturan",
                        onClick = { onNavigate(Routes.SETTINGS) },
                    )
                }
            }
        }

        active?.let { session ->
            item(key = "continue") {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(
                            text = "Sedang berjalan",
                            palette = WarningPalette,
                            icon = Icons.Rounded.Timer,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${session.answeredCount} dari ${session.questions.size} soal terjawab · " +
                            Fmt.dateTime(session.startedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = "Lanjutkan",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = {
                            onNavigate(
                                if (session.config.timed) Routes.exam(session.id)
                                else Routes.practice(session.id)
                            )
                        },
                    )
                }
            }
        }

        item(key = "menu-title") {
            SectionTitle("Menu Belajar")
        }

        item(key = "menu-simulasi") {
            MenuCard(
                icon = Icons.Rounded.Assignment,
                iconTint = Brand.Blue,
                iconBackground = InfoPalette.container,
                title = "Simulasi CAT SKD",
                description = "110 soal · 100 menit · TWK/TIU/TKP, aturan resmi & passing grade",
                onClick = { onNavigate(Routes.SETUP_SIMULASI) },
            )
        }

        item(key = "menu-skb") {
            MenuCard(
                icon = Icons.Rounded.School,
                iconTint = Brand.AmberDeep,
                iconBackground = WarningPalette.container,
                title = "Tryout SKB",
                description = "Simulasi CAT SKB sesuai bidang formasi · 60–90 menit",
                onClick = { onNavigate(Routes.SETUP_SKB) },
            )
        }

        item(key = "menu-latihan") {
            MenuCard(
                icon = Icons.Rounded.MenuBook,
                iconTint = Brand.Purple,
                iconBackground = Brand.PurpleSoft,
                title = "Latihan per Kategori",
                description = "TWK, TIU, TKP, atau SKB · umpan balik instan + tanya AI",
                onClick = { onNavigate(Routes.SETUP_LATIHAN) },
            )
        }

        item(key = "menu-duo") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CompactMenuCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.Refresh,
                    iconTint = Brand.Red,
                    iconBackground = Brand.RedSoft,
                    title = "Review Soal Salah",
                    badge = if (reviewCount > 0) "$reviewCount soal" else "Kosong",
                    badgePalette = if (reviewCount > 0) DangerPalette else SuccessPalette,
                    onClick = { onNavigate(Routes.REVIEW) },
                )
                CompactMenuCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.BarChart,
                    iconTint = Brand.Teal,
                    iconBackground = Brand.TealSoft,
                    title = "Statistik & Progres",
                    badge = "${overview?.totalQuestions ?: 0} soal dikerjakan",
                    badgePalette = InfoPalette,
                    onClick = { onNavigate(Routes.STATS) },
                )
            }
        }

        item(key = "progress") {
            ProgressCard(overview)
        }

        item(key = "tips") {
            AppCard(containerColor = MaterialTheme.colorScheme.surface) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = Brand.AmberDeep,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Tips Hari Ini",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val recent = overview?.recentSessions.orEmpty()
        if (recent.isNotEmpty()) {
            item(key = "recent-title") {
                SectionTitle("Aktivitas Terbaru")
            }
            items(recent.take(3), key = { "recent-${it.id}" }) { brief ->
                RecentSessionCard(brief = brief, onClick = { onNavigate(Routes.result(brief.id)) })
            }
        }

        item(key = "footer") {
            Text(
                text = "Soal & pembahasan dibuat AI mengikuti kisi-kisi resmi. Bukan naskah soal resmi BKN.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun MenuCard(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = icon, tint = iconTint, background = iconBackground)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CompactMenuCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    badge: String,
    badgePalette: SoftPalette,
    onClick: () -> Unit,
) {
    AppCard(modifier = modifier, onClick = onClick) {
        IconTile(icon = icon, tint = iconTint, background = iconBackground, size = 40.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Pill(text = badge, palette = badgePalette)
    }
}

@Composable
private fun IconTile(
    icon: ImageVector,
    tint: Color,
    background: Color,
    size: androidx.compose.ui.unit.Dp = 46.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
private fun ProgressCard(stats: StatsOverview?) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = Brand.AmberDeep,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Progres Belajar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (stats == null) {
            Text(
                text = "Memuat progres…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (!stats.hasData) {
            Text(
                text = "Selesaikan satu sesi untuk melihat progresmu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricItem(
                    modifier = Modifier.weight(1f),
                    value = "${stats.currentStreakDays} hari",
                    label = "Streak",
                )
                MetricItem(
                    modifier = Modifier.weight(1f),
                    value = Fmt.score(stats.totalQuestions),
                    label = "Soal",
                )
                MetricItem(
                    modifier = Modifier.weight(1f),
                    value = "${stats.accuracyPercent}%",
                    label = "Akurasi",
                )
            }
            Spacer(Modifier.height(12.dp))
            ProgressBar(progress = stats.averagePercent / 100f)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Rata-rata skor ${stats.averagePercent}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            WeekChart(stats)
        }
    }
}

@Composable
private fun MetricItem(modifier: Modifier = Modifier, value: String, label: String) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WeekChart(stats: StatsOverview) {
    val days = stats.last7Days
    val maxQuestions = (days.maxOfOrNull { it.questions } ?: 0).coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            val ratio = day.questions.toFloat() / maxQuestions
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height((44 * ratio).coerceAtLeast(3f).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (day.questions > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = day.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecentSessionCard(brief: SessionBrief, onClick: () -> Unit) {
    AppCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = brief.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(text = Modes.label(brief.mode), palette = InfoPalette)
            Spacer(Modifier.width(8.dp))
            Text(
                text = Fmt.dateShort(brief.finishedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (brief.mode == Modes.SIMULASI_SKD && brief.passed != null) {
                    if (brief.passed == true) "Lulus" else "Belum"
                } else {
                    "${Fmt.score(brief.totalScore)}/${Fmt.score(brief.maxScore)}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    brief.mode == Modes.SIMULASI_SKD && brief.passed == true -> Brand.Green
                    brief.mode == Modes.SIMULASI_SKD && brief.passed == false -> Brand.Red
                    else -> MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

private fun greeting(): String {
    val hour = LocalTime.now().hour
    val part = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }
    return "$part, pejuang ASN!"
}

private fun learningTips(): List<String> = listOf(
    "Manajemen waktu ala CAT: jangan tenggelam di satu soal. Jika >1 menit belum ketemu, tandai ragu-ragu lalu lanjut.",
    "TKP menilai respons paling konstruktif, bukan yang paling ekstrem. Hindari jawaban pasif atau mengalah total.",
    "TWK bukan hafalan pasal. Pahami konsep Pancasila, UUD 1945, Bhinneka Tunggal Ika, dan NKRI secara utuh.",
    "TIU butuh latihan pola: deret angka, silogisme, dan penalaran analitis. Kerjakan 10 soal pendek setiap hari.",
    "Review soal salah minimal 15 menit sehari. Mengulang kesalahan yang sama lebih berbahaya daripada soal baru.",
    "Biasakan simulasi penuh 100 menit agar stamina dan ritme pengerjaanmu terbentuk sebelum hari-H.",
)
