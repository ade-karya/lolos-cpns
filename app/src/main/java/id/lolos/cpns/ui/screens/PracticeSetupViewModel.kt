package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.SkbFields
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

data class PracticeSetupUiState(
    val section: String = Sections.TWK,
    val skbFieldId: String = SkbFields.all.first().id,
    val formasi: String = "",
    val count: Int = 10,
    val difficulty: String = "Campuran",
    val topic: String = "",
    val configured: Boolean = true,
    val generating: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val error: String? = null,
    val startedSessionId: String? = null,
)

/** State halaman setup Latihan per Kategori (pilihan + pembuatan soal AI). */
@HiltViewModel
class PracticeSetupViewModel @Inject constructor(
    settings: SettingsStore,
    private val sessionFactory: SessionFactory,
) : ViewModel() {

    private val _ui = MutableStateFlow(PracticeSetupUiState())
    val ui: StateFlow<PracticeSetupUiState> = _ui.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            settings.state.collect { value ->
                _ui.update { it.copy(configured = value.ai.isConfigured) }
            }
        }
    }

    fun setSection(section: String) = _ui.update { it.copy(section = section) }
    fun setSkbField(id: String) = _ui.update { it.copy(skbFieldId = id) }
    fun setFormasi(value: String) = _ui.update { it.copy(formasi = value) }
    fun setCount(value: Int) = _ui.update { it.copy(count = value) }
    fun setDifficulty(value: String) = _ui.update { it.copy(difficulty = value) }
    fun setTopic(value: String) = _ui.update { it.copy(topic = value) }

    fun start() {
        val state = _ui.value
        if (state.generating) return
        _ui.update { it.copy(generating = true, error = null, progress = 0f, status = "Menyiapkan…") }
        job = viewModelScope.launch {
            try {
                val session = sessionFactory.createPractice(
                    section = state.section,
                    count = state.count,
                    topic = state.topic.trim().ifEmpty { null },
                    difficulty = state.difficulty,
                    field = if (state.section == Sections.SKB) SkbFields.byId(state.skbFieldId) else null,
                    formasi = if (state.section == Sections.SKB) state.formasi.trim().ifEmpty { null } else null,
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
