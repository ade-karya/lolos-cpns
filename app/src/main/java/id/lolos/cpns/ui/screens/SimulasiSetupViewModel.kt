package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.data.SessionFactory
import id.lolos.cpns.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GenerationUiState(
    val configured: Boolean = true,
    val generating: Boolean = false,
    val progress: Float = 0f,
    val status: String = "Menyiapkan…",
    val error: String? = null,
    val startedSessionId: String? = null,
)

/** State pembuatan soal simulasi CAT SKD. */
@HiltViewModel
class SimulasiSetupViewModel @Inject constructor(
    settings: SettingsStore,
    private val sessionFactory: SessionFactory,
) : ViewModel() {

    private val _ui = MutableStateFlow(GenerationUiState())
    val ui: StateFlow<GenerationUiState> = _ui.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            settings.state.collect { value ->
                _ui.value = _ui.value.copy(configured = value.ai.isConfigured)
            }
        }
    }

    fun start() {
        if (_ui.value.generating) return
        _ui.value = _ui.value.copy(generating = true, error = null, progress = 0f, status = "Menyiapkan…")
        job = viewModelScope.launch {
            try {
                val session = sessionFactory.createSkdSimulation { p, msg ->
                    if (_ui.value.generating) {
                        _ui.value = _ui.value.copy(progress = p.coerceIn(0f, 1f), status = msg)
                    }
                }
                _ui.value = _ui.value.copy(generating = false, startedSessionId = session.id)
            } catch (e: CancellationException) {
                _ui.value = _ui.value.copy(generating = false, progress = 0f, status = "Dibatalkan")
                throw e
            } catch (t: Throwable) {
                _ui.value = _ui.value.copy(generating = false, error = friendlyAiMessage(t))
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun consumeStarted() {
        _ui.value = _ui.value.copy(startedSessionId = null)
    }
}
