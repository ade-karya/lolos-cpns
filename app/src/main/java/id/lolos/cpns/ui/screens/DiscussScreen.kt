package id.lolos.cpns.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import id.lolos.cpns.ai.ChatMessage
import id.lolos.cpns.ai.TutorContext
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.ui.Dest
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.AppTopBar
import id.lolos.cpns.ui.components.ChoiceChip
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.LetterBadge
import id.lolos.cpns.ui.components.LoadingBlock
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.components.SectionBadge
import id.lolos.cpns.ui.theme.DangerPalette
import id.lolos.cpns.ui.theme.InfoPalette
import id.lolos.cpns.ui.theme.SuccessPalette
import id.lolos.cpns.ui.theme.WarningPalette

private val SUGGESTIONS = listOf(
    "Jelaskan jawaban soal ini",
    "Kenapa jawabanku salah?",
    "Bagaimana cara cepat mengerjakannya?",
    "Buatkan soal serupa",
    "Ringkas materi terkait",
)

/**
 * Layar tanya-jawab pembahasan soal dengan "Kak Lolos" (full screen).
 * [sessionId] boleh [Dest.REVIEW_SESSION_ID] bila dibuka dari daftar review.
 */
@Composable
fun DiscussScreen(
    onBack: () -> Unit,
    vm: DiscussViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = ui.context
    val loading = ui.loading
    val loadError = ui.loadError
    val contextExpanded = ui.contextExpanded
    val messages = ui.messages
    val busy = messages.any { it.streaming }

    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && listState.layoutInfo.totalItemsCount > 0) {
            try {
                listState.animateScrollToItem(messages.size)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Abaikan: daftar bisa berubah saat animasi berjalan.
            }
        }
    }

    // Saat streaming, ikuti teks baru hanya bila pengguna sedang berada di bawah.
    LaunchedEffect(messages.lastOrNull()?.content?.length) {
        val last = messages.lastOrNull() ?: return@LaunchedEffect
        if (!last.streaming || listState.layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (lastVisible >= listState.layoutInfo.totalItemsCount - 1) {
            try {
                listState.scrollToItem(messages.size)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Abaikan.
            }
        }
    }

    BackHandler {
        vm.stop()
        onBack()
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
            title = "Tanya Kak Lolos",
            subtitle = context?.let {
                "${it.question.section} · ${it.question.topic.ifBlank { "Umum" }}"
            } ?: "Pembahasan AI",
            onBack = {
                vm.stop()
                onBack()
            },
        )

        when {
            loading -> LoadingBlock("Menyiapkan pembahasan…")
            loadError != null -> {
                Column(Modifier.padding(16.dp)) {
                    ErrorCard(message = loadError ?: "Terjadi kendala.")
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(text = "Kembali", onClick = onBack)
                }
            }
            context == null -> {
                Column(Modifier.padding(16.dp)) {
                    ErrorCard(message = "Konteks soal tidak tersedia.")
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(text = "Kembali", onClick = onBack)
                }
            }
            else -> {
                val ctx = context
                if (ctx != null) {
                    QuestionContextCard(
                        context = ctx,
                        expanded = contextExpanded,
                        onToggle = { vm.toggleContext() },
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "welcome") { WelcomeBubble() }
                        items(items = messages, key = { it.id }) { msg ->
                            when {
                                msg.role == ChatMessage.USER -> UserBubble(msg.content)
                                msg.error -> ErrorBubble(msg.content, onRetry = { vm.retry(msg.id) })
                                else -> AssistantBubble(msg)
                            }
                        }
                    }
                    if (messages.isEmpty() || !busy) {
                        SuggestionRow(
                            suggestions = SUGGESTIONS,
                            enabled = !busy,
                            onPick = { vm.send(it) },
                        )
                    }
                    InputBar(
                        value = input,
                        onValueChange = { input = it },
                        busy = busy,
                        onSend = {
                        val text = input
                        input = ""
                        vm.send(text)
                    },
                        onStop = { vm.stop() },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestionContextCard(
    context: TutorContext,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val q = context.question
    AppCard(
        modifier = Modifier.padding(horizontal = 12.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionBadge(section = q.section)
            Spacer(Modifier.width(6.dp))
            Pill(text = q.topic.ifBlank { "Umum" }, palette = InfoPalette)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onToggle) {
                Text(
                    text = if (expanded) "Sembunyikan" else "Lihat soal",
                    style = MaterialTheme.typography.labelMedium,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = q.stem,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) 40 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            q.options.forEachIndexed { idx, opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    LetterBadge(
                        letter = Options.letter(idx),
                        selected = context.selectedIndex == idx,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = opt.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (q.isTkp && !opt.note.isNullOrBlank()) {
                            Text(
                                text = opt.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (q.isTkp) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Skor ${opt.score ?: 0}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    } else if (q.answerIndex == idx) {
                        Spacer(Modifier.width(6.dp))
                        Pill(text = "KUNCI", palette = SuccessPalette)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            AnswerStatusPill(context)
        }
    }
}

@Composable
private fun AnswerStatusPill(context: TutorContext) {
    val q = context.question
    val sel = context.selectedIndex
    if (sel == null) {
        Pill(text = "Belum dijawab", palette = WarningPalette)
        return
    }
    if (q.isTkp) {
        val earned = context.earned ?: 0
        val palette = when {
            earned >= 4 -> SuccessPalette
            earned == 3 -> WarningPalette
            else -> DangerPalette
        }
        Pill(
            text = "Pilihanmu: ${Options.letter(sel)} · skor $earned/5",
            palette = palette,
        )
    } else {
        val correct = context.earned == Scoring.FULL_SCORE
        Pill(
            text = "Pilihanmu: ${Options.letter(sel)} · ${if (correct) "Benar" else "Salah"}",
            palette = if (correct) SuccessPalette else DangerPalette,
        )
    }
}

@Composable
private fun WelcomeBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        AiAvatar()
        Spacer(Modifier.width(8.dp))
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    text = "Kak Lolos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Halo! Aku Kak Lolos, tutor CPNS-mu. Aku sudah melihat soal di atas beserta jawabanmu. " +
                        "Pilih pertanyaan cepat di bawah atau ketik pertanyaanmu sendiri — aku siap bantu menjelaskan konsep, " +
                        "langkah pengerjaan, dan cara cepatnya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Jawaban AI bisa keliru — selalu cek nalar dan aturan resmi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AiAvatar() {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.88f),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = MaterialTheme.colorScheme.primary,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun AssistantBubble(msg: UiMsg) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        AiAvatar()
        Spacer(Modifier.width(8.dp))
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (msg.content.isBlank() && msg.streaming) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sedang berpikir…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    SelectionContainer(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (msg.streaming) {
                        Spacer(Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBubble(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                TextButton(onClick = onRetry) {
                    Text(
                        text = "Coba lagi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestions: List<String>,
    enabled: Boolean,
    onPick: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = suggestions, key = { it }) { saran ->
            ChoiceChip(
                label = saran,
                selected = false,
                enabled = enabled,
                onClick = { onPick(saran) },
            )
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    busy: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Tanya apa saja tentang soal ini…", maxLines = 1) },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.width(8.dp))
            val canSend = value.isNotBlank() && !busy
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (busy || canSend) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) {
                    IconButton(onClick = onStop) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Hentikan jawaban",
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                } else {
                    IconButton(onClick = onSend, enabled = canSend) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Kirim",
                            tint = if (canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}
