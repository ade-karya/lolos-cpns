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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lolos.cpns.core.Fmt
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.data.ReviewItem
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

/**
 * Isi tab "Review Soal Salah": daftar soal yang belum dikuasai, bisa diperluas untuk
 * melihat opsi/kunci, ditanyakan ke AI, dihapus, atau dijadikan sesi review.
 */
@Composable
fun ReviewScreen(
    onOpenSession: (String) -> Unit,
    onDiscuss: (String) -> Unit,
    vm: ReviewViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val items = ui.items

    LaunchedEffect(Unit) { vm.load() }

    LaunchedEffect(ui.openSessionId) {
        val id = ui.openSessionId
        if (id != null) {
            vm.consumeOpenSession()
            onOpenSession(id)
        }
    }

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
                        Pill("Total review: ${ui.items.size}", palette = InfoPalette)
                    }
                    TextButton(
                        onClick = { vm.requestClearAll() },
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
                        loading = ui.creating,
                        enabled = !ui.creating,
                        onClick = { vm.startReview() },
                    )
                }
            }
        }

        ui.actionError?.let { message ->
            item(key = "action-error") {
                ErrorCard(message, onRetry = { vm.startReview() })
            }
        }

        ui.loadError?.let { message ->
            item(key = "load-error") {
                ErrorCard(message = message, onRetry = { vm.retryLoad() })
            }
        }

        if (ui.loading && items.isEmpty()) {
            item(key = "loading") {
                LoadingBlock("Memuat daftar review…")
            }
        }

        if (items.isEmpty() && !ui.loading && ui.loadError == null) {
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
                expanded = ui.expandedId == review.question.id,
                onToggle = { vm.toggleExpanded(review.question.id) },
                onDiscuss = onDiscuss,
                onRemove = { vm.requestRemove(review) },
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

    if (ui.confirmClear) {
        ConfirmDialog(
            title = "Hapus semua review?",
            message = "Seluruh ${items.size} soal akan dihapus dari daftar Review Soal Salah.",
            confirmText = "Hapus semua",
            dismissText = "Batal",
            danger = true,
            onConfirm = { vm.confirmClearAll() },
            onDismiss = { vm.dismissClearAll() },
        )
    }

    val removing = ui.confirmRemove
    if (removing != null) {
        ConfirmDialog(
            title = "Hapus soal dari review?",
            message = "Soal ini akan dihapus dari daftar review.",
            confirmText = "Hapus",
            dismissText = "Batal",
            danger = true,
            onConfirm = { vm.confirmRemove(removing) },
            onDismiss = { vm.dismissRemove() },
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
