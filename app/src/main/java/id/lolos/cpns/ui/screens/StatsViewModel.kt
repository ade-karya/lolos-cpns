package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.StatsCalculator
import id.lolos.cpns.core.StatsOverview
import id.lolos.cpns.data.Repo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatsUiState(
    val sessions: List<Session>? = null,
    val loadError: String? = null,
    val stats: StatsOverview? = null,
)

/** State tab Statistik: memuat sesi selesai lalu menghitung ringkasannya. */
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repo: Repo,
) : ViewModel() {

    private val _ui = MutableStateFlow(StatsUiState())
    val ui: StateFlow<StatsUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                val sessions = repo.listFinishedSessions(500)
                _ui.value = StatsUiState(
                    sessions = sessions,
                    loadError = null,
                    stats = StatsCalculator.compute(sessions),
                )
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(loadError = friendlyAiMessage(t))
            }
        }
    }
}
