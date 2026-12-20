package id.lolos.cpns.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.ai.AiClient
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.data.AiConfig
import id.lolos.cpns.data.AiPresets
import id.lolos.cpns.data.ProviderPreset
import id.lolos.cpns.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val ai: AiConfig = AiConfig(),
    val showKey: Boolean = false,
    val testing: Boolean = false,
    val testResult: String? = null,
    val testOk: Boolean = false,
    val linkError: String? = null,
    val done: Boolean = false,
) {
    val preset: ProviderPreset get() = ai.preset
    val baseUrlMissing: Boolean
        get() = preset.id == AiPresets.CUSTOM && ai.baseUrl.isBlank()
    val canUseAi: Boolean
        get() = ai.apiKey.isNotBlank() && ai.effectiveModel.isNotBlank() && !baseUrlMissing && !testing
}

/** State onboarding: konfigurasi penyedia AI, uji koneksi, dan penyelesaian alur awal. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val aiClient: AiClient,
) : ViewModel() {

    private val _ui = MutableStateFlow(OnboardingUiState(ai = settings.aiConfig()))
    val ui: StateFlow<OnboardingUiState> = _ui.asStateFlow()

    fun toggleShowKey() = _ui.update { it.copy(showKey = !it.showKey) }

    fun updateAi(next: AiConfig) {
        _ui.update { it.copy(ai = next, testResult = null, testOk = false) }
        settings.updateAi(next)
    }

    fun selectPreset(providerId: String) {
        if (providerId == _ui.value.ai.providerId) return
        val next = settings.applyPreset(providerId)
        _ui.update { it.copy(ai = next, linkError = null, testResult = null, testOk = false) }
    }

    fun clearLinkError() = _ui.update { it.copy(linkError = null) }

    fun linkFailed(url: String) = _ui.update {
        it.copy(linkError = "Tidak dapat membuka browser. Buka manual: $url")
    }

    fun testConnection() {
        val current = _ui.value.ai
        settings.updateAi(current)
        _ui.update { it.copy(testing = true, testResult = null) }
        viewModelScope.launch {
            try {
                val model = aiClient.testConnection()
                _ui.update {
                    it.copy(
                        testing = false,
                        testResult = "Terhubung! Model ${model.ifBlank { current.effectiveModel }} merespons.",
                        testOk = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _ui.update { it.copy(testing = false, testResult = friendlyAiMessage(t), testOk = false) }
            }
        }
    }

    fun finish() {
        settings.updateAi(_ui.value.ai)
        settings.setOnboarded(true)
        _ui.update { it.copy(done = true) }
    }

    fun skip() {
        settings.setOnboarded(true)
        _ui.update { it.copy(done = true) }
    }
}
