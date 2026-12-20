package id.lolos.cpns.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TaskAlt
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.data.ReviewItem
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.ConfirmDialog
import id.lolos.cpns.ui.components.EmptyState
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.LetterBadge
import id.lolos.cpns.ui.components.LoadingBlock
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.PrimaryButton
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
 * Isi tab "Review Soal Salah": daftar soal yang belum dikuasai, bisa diperluas untuk
 * melihat opsi/kunci, ditanyakan ke AI, dihapus, atau dijadikan sesi review.
 */
@Composable
fun ReviewScreen(
    graph: AppGraph,
    onOpenSession: (String) -> Unit,
    onDiscuss: (String) -> Unit,
) {
    var items by remember { mutableStateOf<List<ReviewItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<ReviewItem?>(null) }

    val reviewCount by graph.repo.reviewCount.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try {
                items = graph.repo.listReviewItems()
                loadError = null
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                loadError = friendlyAiMessage(t)
            } finally {
                loading = false
            }
        }
    }

    fun startReview() {
        if (creating) return
        creating = true
        actionError = null
        scope.launch {
            try {
                val s = graph.sessionFactory.createReviewSession()
                creating = false
                onOpenSession(s.id)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                creating = false
                actionError = friendlyAiMessage(t)
            }
        }
    }

    LaunchedEffect(reviewCount) { load() }

    val actionErrorValue = actionError
    val loadErrorValue = loadError

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Review Soal Salah",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Kunci soal yang belum dikuasai dengan menjawabnya kembali.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (items.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("${items.size} soal menunggu", palette = WarningPalette)
                        Pill("Total review: $reviewCount", palette = InfoPalette)
                    }
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            text = "Hapus semua",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            item(key = "start") {
                AppCard {
                    Text(
                        text = "Jawab benar di sesi review → soal otomatis keluar dari daftar. TKP: skor ≥ 4 dianggap menguasai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        text = "Mulai Review (${items.size} soal)",
                        icon = Icons.Rounded.PlayArrow,
                        loading = creating,
                        enabled = !creating,
                        onClick = { startReview() },
                    )
                }
            }
        }

        if (actionErrorValue != null) {
            item(key = "action-error") {
                ErrorCard(actionErrorValue, onRetry = { startReview() })
            }
        }

        if (loadErrorValue != null) {
            item(key = "load-error") {
                ErrorCard(
                    message = loadErrorValue,
                    onRetry = {
                        loading = true
                        load()
                    },
                )
            }
        }

        if (loading && items.isEmpty()) {
            item(key = "loading") {
                LoadingBlock("Memuat daftar review…")
            }
        }

        if (items.isEmpty() && !loading && loadErrorValue == null) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.TaskAlt,
                    title = "Belum ada soal untuk di-review",
                    message = "Soal TWK/TIU/SKB yang salah, atau soal TKP dengan skor ≤ 3 dari latihan/simulasi/tryout akan otomatis masuk ke sini.",
                )
            }
        }

        items(items, key = { it.question.id }) { review ->
            ReviewCard(
                item = review,
                expanded = expandedId == review.question.id,
                onToggle = {
                    expandedId = if (expandedId == review.question.id) null else review.question.id
                },
                onDiscuss = onDiscuss,
                onRemove = { confirmRemove = review },
            )
        }

        item(key = "footer") {
            Text(
                text = "Aturan review: TWK/TIU/SKB salah atau tidak dijawab (pada sesi selesai) → review. TKP skor ≤ 3 → review. Jawaban benar/skor ≥ 4 saat review atau sesi berikutnya → otomatis keluar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Hapus semua review?",
            message = "Seluruh ${items.size} soal akan dihapus dari daftar Review Soal Salah.",
            confirmText = "Hapus semua",
            dismissText = "Batal",
            danger = true,
            onConfirm = {
                confirmClear = false
                scope.launch {
                    try {
                        graph.repo.clearReviewItems()
                        items = emptyList()
                        expandedId = null
                        loadError = null
                    } catch (t: CancellationException) {
                        throw t
                    } catch (t: Throwable) {
                        loadError = friendlyAiMessage(t)
                    }
                }
            },
            onDismiss = { confirmClear = false },
        )
    }

    val removing = confirmRemove
    if (removing != null) {
        ConfirmDialog(
            title = "Hapus soal dari review?",
            message = "Soal ini akan dihapus dari daftar review.",
            confirmText = "Hapus",
            dismissText = "Batal",
            danger = true,
            onConfirm = {
                confirmRemove = null
                scope.launch {
                    try {
                        graph.repo.removeReviewItem(removing.question.id)
                        items = items.filterNot { it.question.id == removing.question.id }
                        if (expandedId == removing.question.id) expandedId = null
                    } catch (t: CancellationException) {
                        throw t
                    } catch (t: Throwable) {
                        loadError = friendlyAiMessage(t)
                    }
                }
            },
            onDismiss = { confirmRemove = null },
        )
    }
}

/** Kartu satu soal review; seluruh kartu dapat ditekan untuk membuka/menutup detail. */
@Composable
private fun ReviewCard(
    item: ReviewItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDiscuss: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val q = item.question

    AppCard(onClick = onToggle) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionBadge(q.section)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) {
                Pill(
                    text = q.topic.ifBlank { "Umum" },
                    palette = InfoPalette,
                )
            }
            Spacer(Modifier.width(6.dp))
            Pill("Salah ${item.wrongCount}×", palette = WarningPalette)
        }

        Text(
            text = q.stem,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (expanded) 50 else 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                q.options.forEachIndexed { index, _ ->
                    ReviewOptionRow(question = q, index = index)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Jawaban terakhirmu yang salah tercatat ${item.wrongCount}× · terakhir ${Fmt.dateShort(item.lastWrongAt)} · sumber: ${Modes.label(item.sourceMode).ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onDiscuss(q.id) }) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Tanya AI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Hapus dari review",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.ExpandLess,
                    contentDescription = "Tutup detail soal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Lihat detail soal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Satu opsi jawaban di dalam kartu review yang diperluas. */
@Composable
private fun ReviewOptionRow(question: Question, index: Int) {
    val option = question.options[index]
    val isKey = !question.isTkp && question.answerIndex == index

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isKey) {
            SuccessPalette.container
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = if (isKey) BorderStroke(1.dp, Brand.Green) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            LetterBadge(
                letter = Options.letter(index),
                container = if (isKey) Brand.Green else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isKey) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isKey) SuccessPalette.content else MaterialTheme.colorScheme.onSurface,
                )
                if (question.isTkp) {
                    Spacer(Modifier.height(4.dp))
                    Pill(
                        text = "Skor ${option.score ?: "-"}",
                        palette = scorePalette(option.score),
                    )
                    if (!option.note.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = option.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isKey) {
                    Spacer(Modifier.height(4.dp))
                    Pill("KUNCI", palette = SuccessPalette)
                }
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
