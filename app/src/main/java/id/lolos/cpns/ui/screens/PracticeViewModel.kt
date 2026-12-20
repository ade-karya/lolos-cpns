package id.lolos.cpns.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Session
import id.lolos.cpns.data.Repo
import id.lolos.cpns.ui.Dest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PracticeUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val session: Session? = null,
    val savingError: String? = null,
    val finishing: Boolean = false,
    val showExitDialog: Boolean = false,
    val finishedSessionId: String? = null,
)

/** State layar latihan/review non-timed: satu soal per layar dengan umpan balik instan. */
@HiltViewModel
class PracticeViewModel @Inject constructor(
    private val repo: Repo,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.toRoute<Dest.Practice>().sessionId

    private val _ui = MutableStateFlow(PracticeUiState())
    val ui: StateFlow<PracticeUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        _ui.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val session = repo.getSession(sessionId)
                _ui.update { state ->
                    when {
                        session == null -> state.copy(loading = false, loadError = "Sesi tidak ditemukan.")
                        session.finishedAt != null || session.summary != null ->
                            state.copy(loading = false, finishedSessionId = session.id)
                        else -> state.copy(
                            loading = false,
                            session = session.copy(
                                practiceIndex = session.practiceIndex.coerceIn(
                                    0,
                                    maxOf(0, session.questions.size - 1),
                                ),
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

    fun requestExit() = _ui.update { it.copy(showExitDialog = true) }
    fun dismissExit() = _ui.update { it.copy(showExitDialog = false) }

    fun answer(optionIndex: Int) {
        val session = _ui.value.session ?: return
        if (_ui.value.finishing) return
        val index = session.practiceIndex
        val sq = session.questions.getOrNull(index) ?: return
        if (sq.selectedIndex != null) return
        val updated = session.copy(
            questions = session.questions.toMutableList().also {
                it[index] = it[index].copy(selectedIndex = optionIndex)
            },
        )
        _ui.update { it.copy(session = updated, savingError = null) }
        viewModelScope.launch {
            try {
                repo.saveSession(updated)
                repo.syncReviewForAnswer(sq.q, optionIndex, session.config.mode)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.update { it.copy(savingError = friendlyAiMessage(t)) }
            }
        }
    }

    fun next() {
        val session = _ui.value.session ?: return
        if (session.practiceIndex >= session.questions.lastIndex) return
        val updated = session.copy(practiceIndex = session.practiceIndex + 1)
        _ui.update { it.copy(session = updated, savingError = null) }
        viewModelScope.launch {
            try {
                repo.saveSession(updated)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.update { it.copy(savingError = friendlyAiMessage(t)) }
            }
        }
    }

    fun skip() {
        val session = _ui.value.session ?: return
        if (session.practiceIndex >= session.questions.lastIndex) finish() else next()
    }

    fun finish() {
        val session = _ui.value.session ?: return
        if (_ui.value.finishing || _ui.value.finishedSessionId != null) return
        _ui.update { it.copy(finishing = true, savingError = null) }
        viewModelScope.launch {
            try {
                val duration = ((System.currentTimeMillis() - session.startedAt) / 1000L).coerceAtLeast(0L)
                val final = repo.finishSession(session, duration)
                _ui.update { it.copy(finishing = false, session = final, finishedSessionId = final.id) }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.update { it.copy(finishing = false, savingError = friendlyAiMessage(t)) }
            }
        }
    }

    fun consumeFinished() = _ui.update { it.copy(finishedSessionId = null) }
}
