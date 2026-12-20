package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.data.Repo
import id.lolos.cpns.data.ReviewItem
import id.lolos.cpns.data.SessionFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewUiState(
    val items: List<ReviewItem> = emptyList(),
    val loading: Boolean = true,
    val loadError: String? = null,
    val expandedId: String? = null,
    val creating: Boolean = false,
    val actionError: String? = null,
    val confirmClear: Boolean = false,
    val confirmRemove: ReviewItem? = null,
    val openSessionId: String? = null,
)

/** State tab Review: daftar soal salah, aksi hapus, dan pembuatan sesi review. */
@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val repo: Repo,
    private val sessionFactory: SessionFactory,
) : ViewModel() {

    private val _ui = MutableStateFlow(ReviewUiState())
    val ui: StateFlow<ReviewUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            repo.reviewCount.collect { load() }
        }
    }

    fun load() {
        viewModelScope.launch {
            try {
                val items = repo.listReviewItems()
                _ui.value = _ui.value.copy(items = items, loadError = null, loading = false)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(loading = false, loadError = friendlyAiMessage(t))
            }
        }
    }

    fun retryLoad() {
        _ui.value = _ui.value.copy(loading = true)
        load()
    }

    fun toggleExpanded(questionId: String) {
        _ui.value = _ui.value.copy(
            expandedId = if (_ui.value.expandedId == questionId) null else questionId,
        )
    }

    fun startReview() {
        if (_ui.value.creating) return
        _ui.value = _ui.value.copy(creating = true, actionError = null)
        viewModelScope.launch {
            try {
                val session = sessionFactory.createReviewSession()
                _ui.value = _ui.value.copy(creating = false, openSessionId = session.id)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(creating = false, actionError = friendlyAiMessage(t))
            }
        }
    }

    fun consumeOpenSession() {
        _ui.value = _ui.value.copy(openSessionId = null)
    }

    fun requestClearAll() {
        _ui.value = _ui.value.copy(confirmClear = true)
    }

    fun dismissClearAll() {
        _ui.value = _ui.value.copy(confirmClear = false)
    }

    fun confirmClearAll() {
        _ui.value = _ui.value.copy(confirmClear = false)
        viewModelScope.launch {
            try {
                repo.clearReviewItems()
                _ui.value = _ui.value.copy(items = emptyList(), expandedId = null, loadError = null)
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(loadError = friendlyAiMessage(t))
            }
        }
    }

    fun requestRemove(item: ReviewItem) {
        _ui.value = _ui.value.copy(confirmRemove = item)
    }

    fun dismissRemove() {
        _ui.value = _ui.value.copy(confirmRemove = null)
    }

    fun confirmRemove(item: ReviewItem) {
        _ui.value = _ui.value.copy(confirmRemove = null)
        viewModelScope.launch {
            try {
                repo.removeReviewItem(item.question.id)
                _ui.value = _ui.value.copy(
                    items = _ui.value.items.filterNot { it.question.id == item.question.id },
                    expandedId = if (_ui.value.expandedId == item.question.id) null else _ui.value.expandedId,
                )
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(loadError = friendlyAiMessage(t))
            }
        }
    }
}
