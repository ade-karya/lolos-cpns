package id.lolos.cpns.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.answeredCount
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.AppTopBar
import id.lolos.cpns.ui.components.ConfirmDialog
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Layar latihan/review non-timed: satu soal per layar, umpan balik langsung setelah menjawab.
 * Seluruh posisi dan jawaban disimpan ke repositori agar bisa dilanjutkan lagi dari Beranda.
 */
@Composable
fun PracticeScreen(
    graph: AppGraph,
    sessionId: String,
    onExit: () -> Unit,
    onFinished: (String) -> Unit,
    onDiscuss: (String) -> Unit,
) {
    var session by remember { mutableStateOf<Session?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var savingError by remember { mutableStateOf<String?>(null) }
    var finishing by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var navigating by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(sessionId) {
        loading = true
        loadError = null
        try {
            val s = graph.repo.getSession(sessionId)
            when {
                s == null -> loadError = "Sesi tidak ditemukan."
                s.finishedAt != null || s.summary != null -> {
                    if (!navigating) {
                        navigating = true
                        onFinished(s.id)
                    }
                }
                else -> {
                    session = s.copy(
                        practiceIndex = s.practiceIndex.coerceIn(
                            0,
                            maxOf(0, s.questions.size - 1),
                        ),
                    )
                }
            }
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            loadError = friendlyAiMessage(t)
        } finally {
            loading = false
        }
    }

    BackHandler { showExitDialog = true }

    fun finish() {
        if (finishing || navigating) return
        val s = session ?: return
        finishing = true
        savingError = null
        scope.launch {
            try {
                val dur = ((System.currentTimeMillis() - s.startedAt) / 1000L).coerceAtLeast(0L)
                val final = graph.repo.finishSession(s, dur)
                navigating = true
                onFinished(final.id)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                finishing = false
                savingError = friendlyAiMessage(t)
            }
        }
    }

    fun next() {
        val s = session ?: return
        if (s.practiceIndex >= s.questions.lastIndex) return
        val updated = s.copy(practiceIndex = s.practiceIndex + 1)
        session = updated
        savingError = null
        scope.launch {
            try {
                graph.repo.saveSession(updated)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                savingError = friendlyAiMessage(t)
            }
        }
    }

    fun answer(optionIndex: Int) {
        val s = session ?: return
        if (finishing) return
        val i = s.practiceIndex
        val sq = s.questions.getOrNull(i) ?: return
        if (sq.selectedIndex != null) return
        val updated = s.copy(
            questions = s.questions.toMutableList().also {
                it[i] = it[i].copy(selectedIndex = optionIndex)
            },
        )
        session = updated
        savingError = null
        scope.launch {
            try {
                graph.repo.saveSession(updated)
                graph.repo.syncReviewForAnswer(sq.q, optionIndex, s.config.mode)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                savingError = friendlyAiMessage(t)
            }
        }
    }

    fun skip() {
        val s = session ?: return
        if (s.practiceIndex >= s.questions.lastIndex) finish() else next()
    }

    val screenTitle = when {
        session?.config?.mode == Modes.REVIEW -> "Review Soal Salah"
        session != null -> "Latihan ${Sections.label(session?.config?.sections?.firstOrNull()?.section ?: "")}".trim()
        else -> "Latihan"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        when {
            loading -> {
                AppTopBar(title = screenTitle, onBack = onExit)
                LoadingBlock("Menyiapkan latihan…")
            }

            loadError != null -> {
                AppTopBar(title = screenTitle, onBack = onExit)
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ErrorCard(loadError ?: "")
                    SecondaryButton("Kembali", onClick = onExit)
                }
            }

            session == null -> {
                AppTopBar(title = screenTitle, onBack = onExit)
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ErrorCard("Sesi tidak ditemukan.")
                    SecondaryButton("Kembali", onClick = onExit)
                }
            }

            session!!.questions.isEmpty() -> {
                AppTopBar(title = screenTitle, onBack = onExit)
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ErrorCard("Sesi tidak memiliki soal.")
                    SecondaryButton("Kembali", onClick = onExit)
                }
            }

            else -> {
                val s = session!!
                val total = s.questions.size
                val idx = s.practiceIndex.coerceIn(0, total - 1)
                val sq = s.questions[idx]
                val q = sq.q
                val answered = sq.selectedIndex != null
                val isReview = s.config.mode == Modes.REVIEW

                LaunchedEffect(s.id, idx) { listState.scrollToItem(0) }

                AppTopBar(
                    title = screenTitle,
                    subtitle = "Soal ${idx + 1} dari $total · ${Sections.longLabel(q.section)}",
                    onBack = { showExitDialog = true },
                )

                Column(Modifier.padding(horizontal = 16.dp)) {
                    ProgressBar(progress = (idx + 1) / total.toFloat())
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Terjawab ${s.answeredCount}/$total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (isReview) "Mode review" else "Mode latihan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = q.id) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SectionBadge(q.section)
                                    Pill(
                                        text = "Topik: ${q.topic.ifBlank { "Umum" }}",
                                        palette = InfoPalette,
                                    )
                                }
                                if (isReview && !answered) {
                                    Pill("Dari daftar review", palette = WarningPalette)
                                }
                            }

                            AppCard {
                                Text(
                                    text = "Soal ${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = q.stem,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 24.sp,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (q.isTkp) {
                                        "Pilih respons paling tepat. Tiap opsi punya skor 1–5."
                                    } else {
                                        "Pilih satu jawaban yang paling tepat."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            q.options.forEachIndexed { i, _ ->
                                PracticeOption(
                                    question = q,
                                    index = i,
                                    selectedIndex = sq.selectedIndex,
                                    answered = answered,
                                    onSelect = { answer(it) },
                                )
                            }

                            if (answered) {
                                FeedbackPanel(
                                    question = q,
                                    selectedIndex = sq.selectedIndex,
                                    mode = s.config.mode,
                                    onDiscuss = onDiscuss,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val err = savingError
                    if (err != null) {
                        ErrorCard(err)
                    }
                    if (!answered) {
                        PrimaryButton(
                            text = "Pilih jawaban dulu",
                            onClick = {},
                            enabled = false,
                        )
                        SecondaryButton(
                            text = "Lewati soal ini",
                            onClick = { skip() },
                        )
                    } else if (idx < total - 1) {
                        PrimaryButton(
                            text = "Soal Berikutnya",
                            icon = Icons.Rounded.ArrowForward,
                            onClick = { next() },
                        )
                    } else {
                        PrimaryButton(
                            text = "Selesai & Lihat Hasil",
                            icon = Icons.Rounded.CheckCircle,
                            loading = finishing,
                            enabled = !finishing,
                            onClick = { finish() },
                        )
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        ConfirmDialog(
            title = "Keluar dari latihan?",
            message = "Jawaban dan posisi soal tersimpan. Kamu bisa melanjutkan nanti dari Beranda.",
            confirmText = "Simpan & Keluar",
            dismissText = "Lanjut Latihan",
            onConfirm = {
                showExitDialog = false
                onExit()
            },
            onDismiss = { showExitDialog = false },
        )
    }
}

/** Satu kartu opsi pada layar latihan, dengan pewarnaan sesuai status jawaban. */
@Composable
private fun PracticeOption(
    question: Question,
    index: Int,
    selectedIndex: Int?,
    answered: Boolean,
    onSelect: (Int) -> Unit,
) {
    val option = question.options[index]
    val isSelected = selectedIndex == index
    val isCorrect = !question.isTkp && index == question.answerIndex
    val isSelectedWrong = !question.isTkp && isSelected && !isCorrect

    val shape = RoundedCornerShape(14.dp)
    val container: Color
    val borderColor: Color
    val borderWidth: Dp
    val badgeContainer: Color
    val badgeContent: Color
    val textColor: Color
    val noteColor: Color

    when {
        !answered -> {
            container = MaterialTheme.colorScheme.surface
            borderColor = MaterialTheme.colorScheme.outlineVariant
            borderWidth = 1.dp
            badgeContainer = MaterialTheme.colorScheme.surfaceVariant
            badgeContent = MaterialTheme.colorScheme.onSurfaceVariant
            textColor = MaterialTheme.colorScheme.onSurface
            noteColor = MaterialTheme.colorScheme.onSurfaceVariant
        }

        question.isTkp && isSelected -> {
            container = MaterialTheme.colorScheme.primaryContainer
            borderColor = MaterialTheme.colorScheme.primary
            borderWidth = 2.dp
            badgeContainer = MaterialTheme.colorScheme.primary
            badgeContent = MaterialTheme.colorScheme.onPrimary
            textColor = MaterialTheme.colorScheme.onPrimaryContainer
            noteColor = MaterialTheme.colorScheme.onPrimaryContainer
        }

        isCorrect -> {
            container = SuccessPalette.container
            borderColor = Brand.Green
            borderWidth = 2.dp
            badgeContainer = Brand.Green
            badgeContent = Color.White
            textColor = SuccessPalette.content
            noteColor = SuccessPalette.content
        }

        isSelectedWrong -> {
            container = DangerPalette.container
            borderColor = MaterialTheme.colorScheme.error
            borderWidth = 2.dp
            badgeContainer = MaterialTheme.colorScheme.error
            badgeContent = MaterialTheme.colorScheme.onError
            textColor = DangerPalette.content
            noteColor = DangerPalette.content
        }

        else -> {
            container = MaterialTheme.colorScheme.surface
            borderColor = MaterialTheme.colorScheme.outlineVariant
            borderWidth = 1.dp
            badgeContainer = MaterialTheme.colorScheme.surfaceVariant
            badgeContent = MaterialTheme.colorScheme.onSurfaceVariant
            textColor = MaterialTheme.colorScheme.onSurface
            noteColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .clickable(enabled = !answered, onClick = { onSelect(index) }),
        shape = shape,
        color = container,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            LetterBadge(
                letter = Options.letter(index),
                container = badgeContainer,
                contentColor = badgeContent,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                )
                if (answered && question.isTkp) {
                    Spacer(Modifier.height(6.dp))
                    Pill(
                        text = "Skor ${option.score ?: "-"}",
                        palette = scorePalette(option.score),
                    )
                    if (!option.note.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = option.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = noteColor,
                        )
                    }
                }
                if (answered && !question.isTkp) {
                    if (isCorrect) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill("KUNCI", palette = SuccessPalette)
                            if (isSelected) {
                                Pill("BENAR", palette = SuccessPalette)
                            }
                        }
                    } else if (isSelectedWrong) {
                        Spacer(Modifier.height(6.dp))
                        Pill("JAWABANMU", palette = DangerPalette)
                    }
                }
            }
        }
    }
}

/** Panel umpan balik setelah soal dijawab (langsung di bawah opsi). */
@Composable
private fun FeedbackPanel(
    question: Question,
    selectedIndex: Int?,
    mode: String,
    onDiscuss: (String) -> Unit,
) {
    val isReview = mode == Modes.REVIEW
    val palette: SoftPalette
    val icon: ImageVector
    val title: String
    val message: String

    if (question.isTkp) {
        val score = Scoring.scoreFor(question, selectedIndex)
        palette = scorePalette(score)
        icon = when {
            score >= Scoring.TKP_MASTERY_MIN -> Icons.Rounded.CheckCircle
            score == 3 -> Icons.Rounded.Info
            else -> Icons.Rounded.Cancel
        }
        title = when {
            score >= Scoring.TKP_MASTERY_MIN -> "Skor $score/5 — sudah tepat!"
            score == 3 -> "Skor 3/5 — cukup baik, masih bisa ditingkatkan"
            else -> "Skor $score/5 — perlu diperbaiki"
        }
        val best = question.bestOptionIndex
        val bestScore = best?.let { question.options.getOrNull(it)?.score } ?: 5
        message = buildString {
            append("Opsi terbaik: ${Options.letter(best)} (skor $bestScore). ")
            if (isReview) {
                append("Skor ≥ 4 membuat soal ini keluar dari daftar review; skor ≤ 3 tetap di daftar review.")
            } else {
                append("Opsi berskor ≤ 3 masuk daftar Review; saat sudah kamu jawab dengan skor ≥ 4 di Review, soal keluar otomatis.")
            }
        }
    } else {
        val correct = selectedIndex != null && selectedIndex == question.answerIndex
        palette = if (correct) SuccessPalette else DangerPalette
        icon = if (correct) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel
        title = if (correct) "Jawaban benar! +5 poin" else "Belum tepat · 0 poin"
        message = if (correct) {
            "Kunci: ${Options.letter(question.answerIndex)}. " + if (isReview) {
                "Soal ini sudah dikuasai dan keluar dari daftar review."
            } else {
                "Lanjutkan ke soal berikutnya atau tanya AI untuk pembahasan."
            }
        } else {
            "Jawabanmu: ${Options.letter(selectedIndex)}. Kunci: ${Options.letter(question.answerIndex)}. " + if (isReview) {
                "Soal tetap di daftar review dan hitungan salah bertambah."
            } else {
                "Soal otomatis masuk daftar Review Soal Salah."
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.container,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.content,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.content,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.content,
            )
            TextButton(
                onClick = { onDiscuss(question.id) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.content),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Tanya AI tentang soal ini",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Warna pil skor TKP: ≥ 4 hijau, 3 kuning, ≤ 2 merah. */
private fun scorePalette(score: Int?): SoftPalette = when {
    score == null -> WarningPalette
    score >= Scoring.TKP_MASTERY_MIN -> SuccessPalette
    score == 3 -> WarningPalette
    else -> DangerPalette
}
