package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.SkbFields
import id.lolos.cpns.core.SkbFormat
import id.lolos.cpns.data.SessionFactory
import id.lolos.cpns.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SkbSetupUiState(
    val paketId: String = SkbFormat.penuh.id,
    val fieldId: String = SkbFields.all.first().id,
    val formasi: String = "",
    val configured: Boolean = true,
    val generating: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val error: String? = null,
    val startedSessionId: String? = null,
)

/** State halaman setup Tryout SKB (paket, bidang, formasi, pembuatan soal AI). */
@HiltViewModel
class SkbSetupViewModel @Inject constructor(
    settings: SettingsStore,
    private val sessionFactory: SessionFactory,
) : ViewModel() {

    private val _ui = MutableStateFlow(SkbSetupUiState())
    val ui: StateFlow<SkbSetupUiState> = _ui.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            settings.state.collect { value ->
                _ui.update { it.copy(configured = value.ai.isConfigured) }
            }
        }
    }

    fun setPaket(id: String) = _ui.update { it.copy(paketId = id) }
    fun setField(id: String) = _ui.update { it.copy(fieldId = id) }
    fun setFormasi(value: String) = _ui.update { it.copy(formasi = value) }

    fun start() {
        val state = _ui.value
        if (state.generating) return
        _ui.update { it.copy(generating = true, error = null, progress = 0f, status = "Menyiapkan…") }
        job = viewModelScope.launch {
            try {
                val session = sessionFactory.createSkbTryout(
                    paket = SkbFormat.byId(state.paketId),
                    field = SkbFields.byId(state.fieldId),
                    formasi = state.formasi.trim().ifEmpty { null },
                ) { p, msg ->
                    if (_ui.value.generating) {
                        _ui.update { it.copy(progress = p.coerceIn(0f, 1f), status = msg) }
                    }
                }
                _ui.update { it.copy(generating = false, startedSessionId = session.id) }
            } catch (e: CancellationException) {
                _ui.update { it.copy(generating = false, progress = 0f, status = "Dibatalkan") }
                throw e
            } catch (t: Throwable) {
                _ui.update { it.copy(generating = false, error = friendlyAiMessage(t)) }
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun consumeStarted() = _ui.update { it.copy(startedSessionId = null) }
}
