package id.lolos.cpns.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.lolos.cpns.data.Repo
import id.lolos.cpns.data.SettingsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** State akar aplikasi: menunggu pengaturan termuat lalu menentukan layar awal. */
@HiltViewModel
class AppShellViewModel @Inject constructor(
    settings: SettingsStore,
) : ViewModel() {

    val startDestination: StateFlow<Dest?> =
        combine(settings.loaded, settings.state) { loaded, value ->
            if (!loaded) null else if (value.onboarded) Dest.Home else Dest.Onboarding
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/** Badge jumlah review pada bottom navigation. */
@HiltViewModel
class TabViewModel @Inject constructor(
    repo: Repo,
) : ViewModel() {

    val reviewCount: StateFlow<Int> = repo.reviewCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
