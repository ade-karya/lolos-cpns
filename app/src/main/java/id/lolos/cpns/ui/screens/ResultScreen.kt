package id.lolos.cpns.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.PassingGrade
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.core.SectionResult
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionQuestion
import id.lolos.cpns.core.SessionSummary
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.AppTopBar
import id.lolos.cpns.ui.components.ChoiceChip
import id.lolos.cpns.ui.components.CircleProgress
import id.lolos.cpns.ui.components.EmptyState
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.LetterBadge
import id.lolos.cpns.ui.components.LoadingBlock
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.components.ProgressBar
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.components.SectionBadge
import id.lolos.cpns.ui.theme.Brand
import id.lolos.cpns.ui.theme.DangerPalette
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.SoftPalette
import id.lolos.cpns.ui.theme.SuccessPalette
import id.lolos.cpns.ui.theme.WarningPalette
import java.util.Locale

/** Layar hasil sesi: ringkasan skor, rincian subtes, dan bedah soal dengan pembahasan AI. */
@Composable
fun ResultScreen(
    graph: AppGraph,
    sessionId: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onDiscuss: (String) -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<Session?>(null) }
    var expandedQuestionId by remember { mutableStateOf<String?>(null) }
    var filterSection by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sessionId) {
        loading = true
        error = null
        try {
            val loaded = graph.repo.getSession(sessionId)
            if (loaded == null) {
                error = "Sesi tidak ditemukan."
            } else {
                session = loaded
            }
        } catch (t: Throwable) {
            error = friendlyAiMessage(t)
        } finally {
            loading = false
        }
    }

    val current = session
    val summary: SessionSummary? = remember(current) {
        current?.let { s ->
            s.summary ?: Scoring.summarize(
                s,
                durationSec = (((s.finishedAt ?: System.currentTimeMillis()) - s.startedAt)
                    .coerceAtLeast(0L)) / 1000L,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = "Hasil",
            subtitle = current?.title ?: "Memuat hasil…",
            onBack = onBack,
        )

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingBlock("Memuat hasil…")
                }
            }

            error != null -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ErrorCard(message = error ?: "Terjadi kendala.")
                    SecondaryButton(text = "Kembali", onClick = onBack)
                }
            }

            current != null && summary != null -> {
                ResultContent(
                    modifier = Modifier.weight(1f),
                    session = current,
                    summary = summary,
                    expandedQuestionId = expandedQuestionId,
                    onToggleQuestion = { id ->
                        expandedQuestionId = if (expandedQuestionId == id) null else id
                    },
                    filterSection = filterSection,
                    onFilterChange = { filterSection = it },
                    onDiscuss = onDiscuss,
                )
                Column(Modifier.padding(16.dp)) {
                    PrimaryButton(text = "Kembali ke Beranda", onClick = onHome)
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ErrorCard(message = "Hasil sesi tidak tersedia.")
                    SecondaryButton(text = "Kembali", onClick = onBack)
                }
            }
        }
    }
}

@Composable
private fun ResultContent(
    modifier: Modifier,
    session: Session,
    summary: SessionSummary,
    expandedQuestionId: String?,
    onToggleQuestion: (String) -> Unit,
    filterSection: String?,
    onFilterChange: (String?) -> Unit,
    onDiscuss: (String) -> Unit,
) {
    val isSimulasi = session.config.mode == Modes.SIMULASI_SKD
    val sections = remember(summary, session) {
        summary.perSection.map { it.section }
            .ifEmpty { session.questions.map { it.q.section } }
            .distinct()
    }
    val filtered = remember(session, filterSection) {
        session.questions.withIndex().filter { indexed ->
            filterSection == null || indexed.value.q.section == filterSection
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            ResultHero(session = session, summary = summary)
        }

        if (summary.perSection.isEmpty()) {
            item(key = "no-section") {
                Text(
                    text = "Rincian subtes tidak tersedia untuk sesi ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(summary.perSection, key = { "sec-${it.section}" }) { sec ->
                SectionResultCard(section = sec, summary = summary, isSimulasi = isSimulasi)
            }
        }

        if (summary.questionCount == 0) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.Assignment,
                    title = "Belum ada soal",
                    message = "Sesi ini tidak memiliki soal untuk dibedah.",
                )
            }
        } else {
            item(key = "bedah-title") {
                Text(
                    text = "Bedah Soal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item(key = "bedah-filter") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChoiceChip(
                        label = "Semua",
                        selected = filterSection == null,
                        onClick = { onFilterChange(null) },
                    )
                    sections.forEach { sec ->
                        ChoiceChip(
                            label = sec,
                            selected = filterSection == sec,
                            onClick = { onFilterChange(sec) },
                        )
                    }
                }
            }

            items(filtered, key = { "${it.index}-${it.value.q.id}" }) { indexed ->
                QuestionReviewCard(
                    number = indexed.index + 1,
                    item = indexed.value,
                    expanded = expandedQuestionId == indexed.value.q.id,
                    timed = session.config.timed,
                    mode = session.config.mode,
                    onClick = { onToggleQuestion(indexed.value.q.id) },
                    onDiscuss = { onDiscuss(indexed.value.q.id) },
                )
            }
        }

        item(key = "disclaimer") {
            Text(
                text = "Soal dibuat AI berdasarkan kisi-kisi resmi, bukan naskah resmi BKN. " +
                    "Pembahasan AI bisa keliru — verifikasi konsep dan aturan resmi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ResultHero(session: Session, summary: SessionSummary) {
    val isSimulasi = session.config.mode == Modes.SIMULASI_SKD
    val maxScore = summary.maxScore
    val totalScore = summary.totalScore
    val ratio = if (maxScore > 0) totalScore.toFloat() / maxScore else 0f
    val scoreColor = when {
        isSimulasi && summary.passed == true -> Brand.Green
        isSimulasi -> Brand.Red
        else -> MaterialTheme.colorScheme.primary
    }

    AppCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircleProgress(
                progress = ratio,
                size = 136.dp,
                strokeWidth = 12.dp,
                color = scoreColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = Fmt.score(totalScore),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "dari ${Fmt.score(maxScore)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (isSimulasi) {
                if (summary.passed == true) {
                    Pill(text = "LULUS PASSING GRADE", palette = SuccessPalette)
                } else {
                    Pill(text = "BELUM LULUS PASSING GRADE", palette = DangerPalette)
                }
            } else {
                Pill(text = "SELESAI", palette = InfoPalette)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Modes.label(session.config.mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Nilai ${formatOneDecimal(Scoring.normalized100(totalScore, maxScore))} / 100",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Durasi ${Fmt.duration(summary.durationSec)} · " +
                    "${summary.correctCount}/${summary.questionCount} soal skor penuh",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (summary.reviewAdded > 0) {
                Spacer(Modifier.height(8.dp))
                Pill(
                    text = "${summary.reviewAdded} soal masuk Review",
                    palette = WarningPalette,
                )
            }
            if (isSimulasi) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Total passing grade ${PassingGrade.TOTAL} · TWK ${PassingGrade.TWK} · " +
                        "TIU ${PassingGrade.TIU} · TKP ${PassingGrade.TKP}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SectionResultCard(
    section: SectionResult,
    summary: SessionSummary,
    isSimulasi: Boolean,
) {
    val accent = sectionAccent(section.section)
    val barProgress = if (summary.maxScore > 0) {
        section.score.toFloat() / summary.maxScore.toFloat()
    } else {
        0f
    }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionBadge(section.section)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${Fmt.score(section.score)} / ${Fmt.score(section.maxScore)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(progress = barProgress, color = accent)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Skor penuh ${section.correct}/${section.total} soal",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isSimulasi && section.passingGrade != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Passing grade ${section.passingGrade}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (section.passed == true) {
                    Pill(text = "LULUS", palette = SuccessPalette)
                } else {
                    Pill(text = "BELUM", palette = DangerPalette)
                }
            }
        }
        if (section.section == Sections.TKP) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Skor tiap soal 1–5; skor penuh = 5.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuestionReviewCard(
    number: Int,
    item: SessionQuestion,
    expanded: Boolean,
    timed: Boolean,
    mode: String,
    onClick: () -> Unit,
    onDiscuss: () -> Unit,
) {
    val q = item.q
    val selected = item.selectedIndex
    val earned = Scoring.scoreFor(q, selected)
    val needsReview = timed && mode != Modes.REVIEW && Scoring.needsReview(q, selected)

    AppCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "No. $number",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            SectionBadge(q.section)
            Spacer(Modifier.weight(1f))
            StatusIcon(q = q, selected = selected)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$earned/5",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = q.stem,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (expanded) 30 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (q.topic.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = q.topic,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (needsReview) {
            Spacer(Modifier.height(8.dp))
            Pill(text = "Masuk daftar Review", palette = WarningPalette)
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            q.options.forEachIndexed { index, option ->
                OptionRow(
                    q = q,
                    index = index,
                    selected = selected == index,
                )
                if (index != q.options.lastIndex) Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(10.dp))
            if (selected == null) {
                Text(
                    text = "Tidak dijawab",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
            }
            TextButton(onClick = onDiscuss) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Tanya AI tentang soal ini")
            }
        }
    }
}

@Composable
private fun OptionRow(q: Question, index: Int, selected: Boolean) {
    val option = q.options.getOrNull(index) ?: return
    val isKey = !q.isTkp && q.answerIndex == index
    val container = when {
        selected -> MaterialTheme.colorScheme.surfaceVariant
        isKey -> SuccessPalette.container.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .then(
                if (selected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .padding(8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            LetterBadge(
                letter = Options.letter(index),
                selected = selected,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val pills = mutableListOf<Pair<String, SoftPalette>>()
                if (q.isTkp) {
                    pills += "Skor ${option.score ?: "-"}" to tkpPalette(option.score)
                }
                if (isKey) pills += "KUNCI" to SuccessPalette
                if (selected && !isKey) pills += "JAWABANMU" to DangerPalette
                if (selected && isKey) pills += "JAWABANMU" to SuccessPalette
                if (q.isTkp && selected) pills += "PILIHANMU" to InfoPalette
                if (pills.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pills.forEach { (text, palette) ->
                            Pill(text = text, palette = palette)
                        }
                    }
                }
                if (!option.note.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = option.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusIcon(q: Question, selected: Int?) {
    val (icon, tint) = when {
        selected == null -> Icons.Rounded.Info to MaterialTheme.colorScheme.onSurfaceVariant
        q.isTkp -> {
            val score = Scoring.scoreFor(q, selected)
            when {
                score >= 4 -> Icons.Rounded.CheckCircle to Brand.Green
                score == 3 -> Icons.Rounded.WarningAmber to Brand.AmberDeep
                else -> Icons.Rounded.Cancel to Brand.Red
            }
        }
        selected == q.answerIndex -> Icons.Rounded.CheckCircle to Brand.Green
        else -> Icons.Rounded.Cancel to Brand.Red
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun sectionAccent(section: String): Color = when (section) {
    Sections.TWK -> Brand.Blue
    Sections.TIU -> Brand.Purple
    Sections.TKP -> Brand.Teal
    Sections.SKB -> Brand.Amber
    else -> MaterialTheme.colorScheme.primary
}

private fun tkpPalette(score: Int?): SoftPalette = when {
    score == null -> InfoPalette
    score >= 4 -> SuccessPalette
    score == 3 -> WarningPalette
    else -> DangerPalette
}

private fun formatOneDecimal(value: Double): String =
    String.format(Locale("id", "ID"), "%.1f", value)
