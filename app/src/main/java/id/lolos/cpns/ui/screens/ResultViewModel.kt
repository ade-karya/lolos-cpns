package id.lolos.cpns.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionSummary
import id.lolos.cpns.data.Repo
import id.lolos.cpns.ui.Dest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ResultUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val session: Session? = null,
    val summary: SessionSummary? = null,
    val expandedQuestionId: String? = null,
    val filterSection: String? = null,
)

/** State layar hasil: memuat sesi, ringkasan, dan interaksi bedah soal. */
@HiltViewModel
class ResultViewModel @Inject constructor(
    private val repo: Repo,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.toRoute<Dest.Result>().sessionId

    private val _ui = MutableStateFlow(ResultUiState())
    val ui: StateFlow<ResultUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        _ui.value = _ui.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val session = repo.getSession(sessionId)
                if (session == null) {
                    _ui.value = _ui.value.copy(loading = false, error = "Sesi tidak ditemukan.")
                } else {
                    val summary = session.summary ?: Scoring.summarize(
                        session,
                        durationSec = (((session.finishedAt ?: System.currentTimeMillis()) - session.startedAt)
                            .coerceAtLeast(0L)) / 1000L,
                    )
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = null,
                        session = session,
                        summary = summary,
                    )
                }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(loading = false, error = friendlyAiMessage(t))
            }
        }
    }

    fun toggleQuestion(questionId: String) {
        val current = _ui.value.expandedQuestionId
        _ui.value = _ui.value.copy(
            expandedQuestionId = if (current == questionId) null else questionId,
        )
    }

    fun setFilter(section: String?) {
        _ui.value = _ui.value.copy(filterSection = section)
    }
}
