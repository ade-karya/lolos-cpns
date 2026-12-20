package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.StatsCalculator
import id.lolos.cpns.core.StatsOverview
import id.lolos.cpns.data.AppSettings
import id.lolos.cpns.data.Repo
import id.lolos.cpns.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val reviewCount: Int = 0,
    val active: Session? = null,
    val stats: StatsOverview? = null,
)

/** State tab Beranda: pengaturan, jumlah review, sesi aktif, dan ringkasan progres. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: Repo,
    settings: SettingsStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(HomeUiState())
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            settings.state.collect { value ->
                _ui.value = _ui.value.copy(settings = value)
            }
        }
        viewModelScope.launch {
            repo.reviewCount.collect { count ->
                _ui.value = _ui.value.copy(reviewCount = count)
            }
        }
        refresh()
    }

    /** Muat ulang sesi aktif & statistik (dipanggil saat Beranda dibuka kembali). */
    fun refresh() {
        viewModelScope.launch {
            try {
                val active = repo.getActiveSession()
                val stats = StatsCalculator.compute(repo.listFinishedSessions(200))
                _ui.value = _ui.value.copy(active = active, stats = stats)
            } catch (_: Throwable) {
                // Biarkan data lama/null: kerangka tetap tampil tanpa data.
            }
        }
    }
}
