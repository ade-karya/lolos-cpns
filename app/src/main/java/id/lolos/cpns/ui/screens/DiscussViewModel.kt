package id.lolos.cpns.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.ChatMessage
import id.lolos.cpns.ai.Tutor
import id.lolos.cpns.ai.TutorContext
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.data.Repo
import id.lolos.cpns.ui.Dest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Model pesan untuk UI chat (bukan kontrak API). */
data class UiMsg(
    val id: Long,
    val role: String,
    val content: String,
    val streaming: Boolean = false,
    val error: Boolean = false,
    val retryText: String? = null,
)

data class DiscussUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val context: TutorContext? = null,
    val contextExpanded: Boolean = false,
    val messages: List<UiMsg> = emptyList(),
)

/** State chat pembahasan "Kak Lolos": konteks soal, pesan, dan streaming jawaban AI. */
@HiltViewModel
class DiscussViewModel @Inject constructor(
    private val repo: Repo,
    private val tutor: Tutor,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val route: Dest.Discuss = savedStateHandle.toRoute<Dest.Discuss>()

    private val _ui = MutableStateFlow(DiscussUiState())
    val ui: StateFlow<DiscussUiState> = _ui.asStateFlow()

    private var nextId = 1L
    private var job: Job? = null

    init {
        loadContext()
    }

    private fun loadContext() {
        viewModelScope.launch {
            try {
                val question = repo.findQuestion(route.questionId)
                val session = if (route.sessionId == Dest.REVIEW_SESSION_ID) {
                    null
                } else {
                    repo.getSession(route.sessionId)
                }
                if (question == null) {
                    _ui.update { it.copy(loading = false, loadError = "Soal tidak ditemukan.") }
                } else {
                    val sq = session?.questions?.firstOrNull { it.q.id == route.questionId }
                    _ui.update {
                        it.copy(
                            loading = false,
                            context = TutorContext(
                                question = question,
                                selectedIndex = sq?.selectedIndex,
                                earned = sq?.selectedIndex?.let { idx -> Scoring.scoreFor(question, idx) },
                                mode = session?.config?.mode ?: Modes.REVIEW,
                                sessionTitle = session?.title ?: "Review Soal Salah",
                            ),
                        )
                    }
                }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.update { it.copy(loading = false, loadError = friendlyAiMessage(t)) }
            }
        }
    }

    fun toggleContext() = _ui.update { it.copy(contextExpanded = !it.contextExpanded) }

    fun send(text: String) {
        val context = _ui.value.context ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_ui.value.messages.any { it.streaming }) return

        val userMsg = UiMsg(nextId++, ChatMessage.USER, trimmed)
        val asstId = nextId++
        val placeholder = UiMsg(asstId, ChatMessage.ASSISTANT, "", streaming = true)
        val historyBefore = _ui.value.messages
            .filter { !it.error && !it.streaming && it.content.isNotBlank() }
            .map { ChatMessage(it.role, it.content) }
        _ui.update { it.copy(messages = it.messages + userMsg + placeholder) }
        launchReply(context, historyBefore, trimmed, asstId)
    }

    private fun launchReply(
        context: TutorContext,
        history: List<ChatMessage>,
        userText: String,
        asstId: Long,
    ) {
        job = viewModelScope.launch {
            try {
                tutor.reply(context, history, userText) { delta ->
                    if (delta.isNotEmpty()) {
                        // onDelta bisa datang dari thread IO; MutableStateFlow aman dari thread mana pun.
                        _ui.update { state ->
                            state.copy(
                                messages = state.messages.map {
                                    if (it.id == asstId) it.copy(content = it.content + delta) else it
                                },
                            )
                        }
                    }
                }
                _ui.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id != asstId) {
                                it
                            } else {
                                val blank = it.content.isBlank()
                                it.copy(
                                    streaming = false,
                                    content = if (blank) "(Tidak ada jawaban dari AI. Coba lagi.)" else it.content,
                                    error = blank,
                                )
                            }
                        },
                    )
                }
            } catch (e: CancellationException) {
                _ui.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == asstId) {
                                it.copy(streaming = false, content = it.content.ifBlank { "Dihentikan." })
                            } else {
                                it
                            }
                        },
                    )
                }
                throw e
            } catch (t: Throwable) {
                _ui.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == asstId) {
                                it.copy(
                                    streaming = false,
                                    error = true,
                                    content = "Gagal mendapat jawaban: ${friendlyAiMessage(t)}",
                                )
                            } else {
                                it
                            }
                        },
                    )
                }
            } finally {
                job = null
            }
        }
    }

    fun retry(errorId: Long) {
        val messages = _ui.value.messages
        if (messages.any { it.streaming }) return
        val errIdx = messages.indexOfFirst { it.id == errorId && it.error }
        if (errIdx < 0) return
        val userIdx = (errIdx - 1 downTo 0).firstOrNull { messages[it].role == ChatMessage.USER } ?: return
        val userText = messages[userIdx].content
        val history = messages.subList(0, userIdx)
            .filter { !it.error && !it.streaming && it.content.isNotBlank() }
            .map { ChatMessage(it.role, it.content) }
        val context = _ui.value.context ?: return
        val newId = nextId++
        _ui.update { state ->
            val kept = state.messages.filterIndexed { i, _ -> i != errIdx }
            state.copy(messages = kept + UiMsg(newId, ChatMessage.ASSISTANT, "", streaming = true))
        }
        launchReply(context, history, userText, newId)
    }

    fun stop() {
        job?.cancel()
    }
}
