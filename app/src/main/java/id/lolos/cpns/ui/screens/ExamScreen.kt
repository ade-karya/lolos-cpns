package id.lolos.cpns.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.ExamTypes
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionQuestion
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
import id.lolos.cpns.ui.theme.DangerPalette
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.SoftPalette
import id.lolos.cpns.ui.theme.WarningPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Layar ujian CAT (simulasi SKD / tryout SKB) dengan timer per subtes.
 * Seluruh state disimpan di repositori agar sesi bisa dilanjutkan dari Beranda.
 */
@Composable
fun ExamScreen(
    onExit: () -> Unit,
    onFinished: (String) -> Unit,
    vm: ExamViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val session = ui.session
    val loading = ui.loading
    val loadError = ui.loadError
    val finishing = ui.finishing
    val finishError = ui.finishError
    val nowMs = ui.nowMs

    LaunchedEffect(ui.finishedSessionId) {
        val id = ui.finishedSessionId
        if (id != null) {
            vm.consumeFinished()
            onFinished(id)
        }
    }

    BackHandler {
        if (session == null || loading) onExit() else vm.requestExit()
    }

    val remainingSec = session?.sectionEndsAt?.let {
        (((it - nowMs).coerceAtLeast(0L) + 999L) / 1000L)
    } ?: 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        when {
            loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingBlock("Menyiapkan simulasi…")
                }
            }

            loadError != null -> {
                AppTopBar(title = "Simulasi", onBack = onExit)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ErrorCard(message = loadError ?: "Terjadi kendala.")
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(text = "Kembali", onClick = onExit)
                }
            }

            session == null -> {
                AppTopBar(title = "Simulasi", onBack = onExit)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ErrorCard(message = "Sesi tidak ditemukan.")
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(text = "Kembali", onClick = onExit)
                }
            }

            else -> {
                val s = session ?: return@Column
                if (s.finishedAt != null || s.summary != null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingBlock("Menyiapkan hasil…")
                    }
                    return@Column
                }
                if (s.config.sections.isEmpty() || s.questions.isEmpty()) {
                    AppTopBar(
                        title = if (s.config.exam == ExamTypes.SKB) "Tryout SKB" else "Simulasi CAT SKD",
                        onBack = onExit,
                    )
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        ErrorCard(message = "Sesi tidak memiliki soal.")
                        Spacer(Modifier.height(12.dp))
                        SecondaryButton(text = "Kembali", onClick = onExit)
                    }
                    return@Column
                }

                val sections = s.config.sections
                val safeIndex = s.currentSectionIndex.coerceIn(0, sections.lastIndex)
                val spec = sections[safeIndex]
                val sectionIndices = s.questions.mapIndexedNotNull { i, item ->
                    if (item.q.section == spec.section) i else null
                }
                val pos = sectionIndices.indexOf(s.currentQuestionIndex).let { if (it >= 0) it else 0 }
                val globalIdx = sectionIndices.getOrNull(pos) ?: s.currentQuestionIndex
                val currentSq = s.questions.getOrNull(globalIdx)
                val answeredInSection = sectionIndices.count { i -> s.questions.getOrNull(i)?.selectedIndex != null }
                val flaggedInSection = sectionIndices.count { i -> s.questions.getOrNull(i)?.flagged == true }
                val isLastSection = safeIndex == sections.lastIndex
                val atLastQuestion = sectionIndices.isNotEmpty() && pos == sectionIndices.lastIndex
                val title = if (s.config.exam == ExamTypes.SKB) "Tryout SKB" else "Simulasi CAT SKD"
                val listState = rememberLazyListState()

                LaunchedEffect(globalIdx) {
                    listState.scrollToItem(0)
                }

                AppTopBar(
                    title = title,
                    subtitle = "${Sections.longLabel(spec.section)} · Subtes ${safeIndex + 1}/${sections.size}",
                    onBack = { vm.requestExit() },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill(
                                text = Fmt.clock(remainingSec),
                                palette = if (remainingSec <= 60L) DangerPalette else InfoPalette,
                                icon = Icons.Rounded.Timer,
                                modifier = Modifier.padding(end = 2.dp),
                            )
                            IconButton(onClick = { vm.toggleGrid() }) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = "Daftar soal",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    },
                )

                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionBadge(spec.section)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Soal ${pos + 1} dari ${sectionIndices.size}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Terjawab $answeredInSection/${sectionIndices.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ProgressBar(
                        progress = if (sectionIndices.isEmpty()) 0f
                        else answeredInSection / sectionIndices.size.toFloat(),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (currentSq == null) {
                        item {
                            AppCard {
                                Text(
                                    text = "Tidak ada soal pada subtes ini.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        item(key = globalIdx) {
                            QuestionCard(
                                number = globalIdx + 1,
                                question = currentSq.q,
                                selectedIndex = currentSq.selectedIndex,
                                flagged = currentSq.flagged,
                                enabled = !finishing,
                                onToggleFlag = { vm.toggleFlag() },
                                onSelect = { vm.selectOption(it) },
                            )
                        }
                    }
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    finishError?.let { message ->
                        ErrorCard(
                            message = message,
                            onRetry = { vm.finish() },
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SecondaryButton(
                            text = "Sebelumnya",
                            onClick = { vm.goToOffset(-1) },
                            enabled = pos > 0 && !finishing,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryButton(
                            text = when {
                                atLastQuestion && isLastSection -> "Selesai & Lihat Hasil"
                                atLastQuestion -> "Akhiri Subtes"
                                else -> "Berikutnya"
                            },
                            onClick = {
                                if (atLastQuestion) vm.requestFinishSection() else vm.goToOffset(1)
                            },
                            enabled = !finishing,
                            loading = finishing && atLastQuestion,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (finishing) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Menyimpan hasil…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (ui.showFinishSectionDialog) {
                    val unanswered = sectionIndices.count { i ->
                        s.questions.getOrNull(i)?.selectedIndex == null
                    }
                    val message = buildString {
                        if (unanswered > 0) {
                            append("Masih ada $unanswered soal belum dijawab pada subtes ini. ")
                            append("Jawaban yang kosong bernilai 0.")
                        } else {
                            append("Semua soal pada subtes ini sudah dijawab.")
                        }
                        if (isLastSection) {
                            append(" Hasil akan dihitung dan simulasi tidak bisa dilanjutkan.")
                        } else {
                            append(" Setelah diakhiri, Anda tidak dapat kembali ke subtes ini.")
                        }
                    }
                    ConfirmDialog(
                        title = if (isLastSection) "Selesaikan simulasi?" else "Akhiri subtes ${spec.section}?",
                        message = message,
                        onConfirm = { vm.advanceSection(expired = false) },
                        onDismiss = { vm.dismissFinishSection() },
                        confirmText = if (isLastSection) "Selesai" else "Akhiri Subtes",
                        dismissText = "Periksa Lagi",
                    )
                }

                if (ui.showGrid) {
                    QuestionGridSheet(
                        sectionLabel = Sections.label(spec.section),
                        sectionIndices = sectionIndices,
                        answeredCount = answeredInSection,
                        flaggedCount = flaggedInSection,
                        currentGlobalIndex = globalIdx,
                        questions = s.questions,
                        onSelect = { gi -> vm.jumpTo(gi) },
                        onDismiss = { vm.dismissGrid() },
                    )
                }
            }
        }
    }

    if (ui.showExitDialog && session != null) {
        ConfirmDialog(
            title = "Keluar dari simulasi?",
            message = "Waktu subtes tetap berjalan di latar belakang. Jawaban dan posisi soal " +
                "tersimpan, dan simulasi bisa dilanjutkan dari Beranda.",
            onConfirm = {
                vm.dismissExit()
                onExit()
            },
            onDismiss = { vm.dismissExit() },
            confirmText = "Simpan & Keluar",
            dismissText = "Lanjut Mengerjakan",
        )
    }
}

/** Kartu soal beserta opsi jawaban; tidak pernah menampilkan kunci atau skor. */
@Composable
private fun QuestionCard(
    number: Int,
    question: Question,
    selectedIndex: Int?,
    flagged: Boolean,
    enabled: Boolean,
    onToggleFlag: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Soal $number",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.weight(1f))
            if (question.topic.isNotBlank()) {
                Text(
                    text = question.topic,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = question.stem,
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 24.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (question.isTkp) {
                "Pilih satu jawaban yang paling menggambarkan diri Anda."
            } else {
                "Pilih satu jawaban yang paling tepat."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            onClick = onToggleFlag,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            color = if (flagged) WarningPalette.container else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (flagged) WarningPalette.content else MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(
                1.dp,
                if (flagged) WarningPalette.content.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null,
                    tint = if (flagged) WarningPalette.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (flagged) "Ditandai ragu-ragu" else "Tandai ragu-ragu",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.options.forEachIndexed { i, opt ->
                val selected = selectedIndex == i
                Surface(
                    onClick = { onSelect(i) },
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        LetterBadge(
                            letter = Options.letter(i),
                            selected = selected,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = opt.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** Lembar "Daftar Soal" berisi navigasi cepat antar soal pada subtes aktif. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuestionGridSheet(
    sectionLabel: String,
    sectionIndices: List<Int>,
    answeredCount: Int,
    flaggedCount: Int,
    currentGlobalIndex: Int,
    questions: List<SessionQuestion>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "Daftar Soal $sectionLabel",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${sectionIndices.size} soal · $answeredCount terjawab · $flaggedCount ragu-ragu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(text = "Terjawab", palette = InfoPalette)
                Pill(text = "Ragu-ragu", palette = WarningPalette)
                Pill(
                    text = "Belum",
                    palette = SoftPalette(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(count = sectionIndices.size) { local ->
                    val gi = sectionIndices[local]
                    val sq = questions.getOrNull(gi)
                    if (sq != null) {
                        val isCurrent = gi == currentGlobalIndex
                        val isFlagged = sq.flagged
                        val isAnswered = sq.selectedIndex != null
                        val bg = when {
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            isFlagged -> WarningPalette.container
                            isAnswered -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = when {
                            isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                            isFlagged -> WarningPalette.content
                            isAnswered -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val border = when {
                            isCurrent -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            isFlagged -> BorderStroke(1.dp, WarningPalette.content.copy(alpha = 0.35f))
                            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        }
                        Surface(
                            onClick = { onSelect(gi) },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            contentColor = fg,
                            border = border,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier.aspectRatio(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${local + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg,
                                    )
                                    if (isFlagged) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = "Ragu-ragu",
                                            tint = WarningPalette.content,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Tutup")
            }
        }
    }
}

/** Indeks global pertama untuk subtes ke-[sectionIndex], atau 0 bila tidak ditemukan. */
private fun firstIndexOfSection(session: Session, sectionIndex: Int): Int {
    val spec = session.config.sections.getOrNull(sectionIndex) ?: return 0
    val idx = session.questions.indexOfFirst { it.q.section == spec.section }
    return if (idx >= 0) idx else 0
}
