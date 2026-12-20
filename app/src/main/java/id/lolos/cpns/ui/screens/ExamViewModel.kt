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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExamUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val session: Session? = null,
    val nowMs: Long = System.currentTimeMillis(),
    val finishing: Boolean = false,
    val finishError: String? = null,
    val showExitDialog: Boolean = false,
    val showFinishSectionDialog: Boolean = false,
    val showGrid: Boolean = false,
    val finishedSessionId: String? = null,
)

/**
 * State simulasi CAT (SKD/SKB): memuat sesi, menjalankan timer per subtes,
 * menyimpan jawaban/flag/posisi, dan menyelesaikan sesi.
 */
@HiltViewModel
class ExamViewModel @Inject constructor(
    private val repo: Repo,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.toRoute<Dest.Exam>().sessionId

    private val _ui = MutableStateFlow(ExamUiState())
    val ui: StateFlow<ExamUiState> = _ui.asStateFlow()

    private var timerJob: Job? = null
    private var lastAdvanceAt = 0L

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val loaded = repo.getSession(sessionId)
                when {
                    loaded == null -> _ui.update {
                        it.copy(loading = false, loadError = "Sesi tidak ditemukan.")
                    }

                    loaded.finishedAt != null || loaded.summary != null -> _ui.update {
                        it.copy(loading = false, session = loaded, finishedSessionId = loaded.id)
                    }

                    else -> {
                        var current = loaded
                        if (current.sectionEndsAt == null) {
                            val spec = current.config.sections.getOrNull(current.currentSectionIndex)
                                ?: current.config.sections.firstOrNull()
                            val startIndex = firstIndexOfSection(current, current.currentSectionIndex)
                            val ends = System.currentTimeMillis() + (spec?.durationSec ?: 0) * 1000L
                            current = current.copy(
                                sectionEndsAt = ends,
                                currentQuestionIndex = startIndex,
                            )
                            repo.saveSession(current)
                        }
                        _ui.update {
                            it.copy(loading = false, session = current, nowMs = System.currentTimeMillis())
                        }
                        skipEmptySection()
                        startTimer()
                    }
                }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.update { it.copy(loading = false, loadError = friendlyAiMessage(t)) }
            }
        }
    }

    /** Bila subtes aktif tidak punya soal, pindah ke subtes berikutnya. */
    private fun skipEmptySection() {
        val session = _ui.value.session ?: return
        if (session.config.sections.isEmpty() || session.questions.isEmpty()) return
        val spec = session.config.sections.getOrNull(session.currentSectionIndex) ?: return
        if (session.questions.none { it.q.section == spec.section }) {
            advanceSection(expired = false)
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val state = _ui.value
                val session = state.session ?: break
                if (state.finishedSessionId != null || state.finishing) break
                if (session.questions.isEmpty()) break
                val ends = session.sectionEndsAt ?: break
                val now = System.currentTimeMillis()
                _ui.update { it.copy(nowMs = now) }
                if (now >= ends) {
                    advanceSection(expired = true)
                    if (_ui.value.finishing || _ui.value.finishedSessionId != null) break
                }
                delay(200)
            }
        }
    }

    private fun save(updated: Session) {
        viewModelScope.launch {
            try {
                repo.saveSession(updated)
            } catch (t: CancellationException) {
                throw t
            } catch (_: Throwable) {
                // Gagal menyimpan tidak boleh menghentikan ujian; state lokal tetap dipakai.
            }
        }
    }

    fun selectOption(optionIndex: Int) {
        val state = _ui.value
        if (state.finishing) return
        val session = state.session ?: return
        val index = currentGlobalIndex(session) ?: return
        if (index !in session.questions.indices) return
        if (optionIndex !in session.questions[index].q.options.indices) return
        val updated = session.copy(
            questions = session.questions.toMutableList().also {
                it[index] = it[index].copy(selectedIndex = optionIndex)
            },
        )
        _ui.update { it.copy(session = updated) }
        save(updated)
    }

    fun toggleFlag() {
        val state = _ui.value
        if (state.finishing) return
        val session = state.session ?: return
        val index = currentGlobalIndex(session) ?: return
        if (index !in session.questions.indices) return
        val updated = session.copy(
            questions = session.questions.toMutableList().also {
                it[index] = it[index].copy(flagged = !it[index].flagged)
            },
        )
        _ui.update { it.copy(session = updated) }
        save(updated)
    }

    fun goToOffset(delta: Int) {
        val state = _ui.value
        if (state.finishing) return
        val session = state.session ?: return
        val indices = sectionIndicesOf(session)
        if (indices.isEmpty()) return
        val pos = indices.indexOf(session.currentQuestionIndex).let { if (it >= 0) it else 0 }
        val target = indices.getOrNull(pos + delta) ?: return
        if (target == session.currentQuestionIndex) return
        jumpTo(target)
    }

    fun jumpTo(globalIndex: Int) {
        val state = _ui.value
        if (state.finishing) return
        val session = state.session ?: return
        if (globalIndex !in session.questions.indices) return
        val updated = session.copy(currentQuestionIndex = globalIndex)
        _ui.update { it.copy(session = updated, showGrid = false) }
        save(updated)
    }

    /**
     * Pindah ke subtes berikutnya; di subtes terakhir menyelesaikan sesi.
     * Subtes kosong dilewati. Bila [expired] (waktu habis / sesi dilanjutkan lama),
     * sisa waktu dibawa dari batas subtes sebelumnya agar total waktu tidak molor.
     */
    fun advanceSection(expired: Boolean) {
        val state = _ui.value
        val session = state.session ?: return
        if (state.finishing || state.finishedSessionId != null) return
        val now = System.currentTimeMillis()
        if (now - lastAdvanceAt < 600L) return
        lastAdvanceAt = now
        _ui.update { it.copy(showFinishSectionDialog = false, showGrid = false) }

        var next = session.currentSectionIndex + 1
        var ends = if (expired) (session.sectionEndsAt ?: now) else now
        while (next < session.config.sections.size) {
            val spec = session.config.sections[next]
            if (session.questions.any { it.q.section == spec.section }) {
                val updated = session.copy(
                    currentSectionIndex = next,
                    currentQuestionIndex = firstIndexOfSection(session, next),
                    sectionEndsAt = ends + spec.durationSec * 1000L,
                )
                _ui.update { it.copy(session = updated, nowMs = now) }
                save(updated)
                return
            }
            if (expired) ends += spec.durationSec * 1000L
            next++
        }
        finish()
    }

    fun finish() {
        val state = _ui.value
        if (state.finishing || state.finishedSessionId != null) return
        val session = state.session ?: return
        _ui.update { it.copy(finishing = true, finishError = null, showFinishSectionDialog = false) }
        viewModelScope.launch {
            try {
                val duration = ((System.currentTimeMillis() - session.startedAt) / 1000L).coerceAtLeast(0L)
                val final = repo.finishSession(session, duration)
                timerJob?.cancel()
                _ui.update { it.copy(finishing = false, session = final, finishedSessionId = final.id) }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                val ends = _ui.value.session?.sectionEndsAt
                val now = System.currentTimeMillis()
                val expired = ends != null && now >= ends
                _ui.update {
                    it.copy(
                        finishing = false,
                        finishError = friendlyAiMessage(t),
                        nowMs = if (expired) ends ?: it.nowMs else it.nowMs,
                    )
                }
                // Hanya lanjutkan timer bila waktu subtes belum habis; bila habis,
                // tunggu pengguna menekan "Coba lagi" agar tidak terjadi loop.
                if (!expired) startTimer()
            }
        }
    }

    fun requestExit() {
        if (_ui.value.finishing) return
        _ui.update { it.copy(showExitDialog = true) }
    }
    fun dismissExit() = _ui.update { it.copy(showExitDialog = false) }
    fun requestFinishSection() = _ui.update { it.copy(showFinishSectionDialog = true) }
    fun dismissFinishSection() = _ui.update { it.copy(showFinishSectionDialog = false) }
    fun toggleGrid() = _ui.update { it.copy(showGrid = !it.showGrid) }
    fun dismissGrid() = _ui.update { it.copy(showGrid = false) }
    fun consumeFinished() = _ui.update { it.copy(finishedSessionId = null) }

    private fun sectionIndicesOf(session: Session): List<Int> {
        val spec = session.config.sections.getOrNull(session.currentSectionIndex) ?: return emptyList()
        return session.questions.mapIndexedNotNull { i, item -> if (item.q.section == spec.section) i else null }
    }

    private fun currentGlobalIndex(session: Session): Int? {
        val indices = sectionIndicesOf(session)
        if (indices.isEmpty()) return null
        val pos = indices.indexOf(session.currentQuestionIndex).let { if (it >= 0) it else 0 }
        return indices.getOrNull(pos)
    }

    private fun firstIndexOfSection(session: Session, sectionIndex: Int): Int {
        val spec = session.config.sections.getOrNull(sectionIndex) ?: return 0
        return session.questions.indexOfFirst { it.q.section == spec.section }.takeIf { it >= 0 } ?: 0
    }
}
