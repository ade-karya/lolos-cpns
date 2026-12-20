package id.lolos.cpns.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lolos.cpns.BuildConfig
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.data.AiConfig
import id.lolos.cpns.data.AiPresets
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AiWarningCard
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.BrandMark
import id.lolos.cpns.ui.components.ChoiceChip
import id.lolos.cpns.ui.components.ConfirmDialog
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.theme.SuccessPalette
import id.lolos.cpns.ui.theme.WarningPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Isi tab Pengaturan (tanpa Scaffold/bottom bar sendiri — sudah disediakan MainActivity).
 * Semua perubahan AI langsung disimpan ke [id.lolos.cpns.data.SettingsStore].
 */
@Composable
fun SettingsScreen(graph: AppGraph) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var ai by remember { mutableStateOf(graph.settings.aiConfig()) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }

    var target by remember { mutableStateOf(graph.settings.current().dailyTarget.coerceIn(5, 100)) }

    var showDelete by remember { mutableStateOf(false) }
    var dataMessage by remember { mutableStateOf<String?>(null) }
    var dataError by remember { mutableStateOf(false) }

    val preset = ai.preset
    val baseUrlMissing = preset.id == AiPresets.CUSTOM && ai.baseUrl.isBlank()
    val canTest = ai.apiKey.isNotBlank() && ai.effectiveModel.isNotBlank() && !baseUrlMissing && !testing

    fun resetTest() {
        testResult = null
        testOk = false
    }

    fun save(next: AiConfig) {
        ai = next
        graph.settings.updateAi(next)
        resetTest()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SettingsHeader() }

        item {
            AppCard {
                Text(
                    text = "Penyedia AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pilih layanan AI yang membuat soal dan menjawab pertanyaanmu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                ChipFlow(
                    items = AiPresets.all,
                    label = { it.label },
                    isSelected = { it.id == preset.id },
                    onSelect = { p ->
                        if (p.id != ai.providerId) {
                            ai = graph.settings.applyPreset(p.id)
                            linkError = null
                            resetTest()
                        }
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (preset.keyHint.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = preset.keyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                preset.keyUrl?.let { url ->
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            linkError = null
                            try {
                                uriHandler.openUri(url)
                            } catch (t: Throwable) {
                                linkError = "Tidak dapat membuka browser. Buka manual: $url"
                            }
                        },
                    ) {
                        Text(
                            text = "Dapatkan API key",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                linkError?.let { message ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Koneksi AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Pill(
                        text = if (ai.isConfigured) "Siap dipakai" else "Belum lengkap",
                        palette = if (ai.isConfigured) SuccessPalette else WarningPalette,
                        icon = if (ai.isConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Masukkan API key dan model. Perubahan langsung tersimpan di perangkat ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!ai.isConfigured) {
                    Spacer(Modifier.height(10.dp))
                    AiWarningCard(
                        message = "API key/model belum lengkap — fitur pembuatan soal & tanya AI belum bisa dipakai.",
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = ai.apiKey,
                    onValueChange = { save(ai.copy(apiKey = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API key") },
                    placeholder = {
                        Text(
                            text = preset.keyHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "Sembunyikan API key" else "Tampilkan API key",
                            )
                        }
                    },
                    supportingText = { Text("Hanya tersimpan di perangkat ini.") },
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ai.model,
                    onValueChange = { save(ai.copy(model = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Model") },
                    placeholder = { Text(preset.defaultModel.ifBlank { "Nama model" }) },
                    singleLine = true,
                    supportingText = {
                        Text(
                            if (preset.defaultModel.isNotBlank()) {
                                "Kosongkan untuk memakai bawaan: ${preset.defaultModel}"
                            } else {
                                "Wajib diisi untuk penyedia OpenAI-kompatibel."
                            }
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                )
                if (preset.modelSuggestions.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Saran model",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    ChipFlow(
                        items = preset.modelSuggestions,
                        label = { it },
                        isSelected = { it == ai.effectiveModel },
                        onSelect = { saran -> save(ai.copy(model = saran)) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = ai.baseUrl,
                    onValueChange = { save(ai.copy(baseUrl = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Base URL") },
                    placeholder = { Text(preset.defaultBaseUrl.ifBlank { "https://server-anda.com/v1" }) },
                    singleLine = true,
                    supportingText = { Text("Bawaan: ${preset.defaultBaseUrl.ifBlank { "-" }}") },
                    isError = baseUrlMissing,
                    shape = RoundedCornerShape(14.dp),
                )
                if (baseUrlMissing) {
                    Text(
                        text = "Base URL wajib diisi untuk penyedia OpenAI-kompatibel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = if (testing) "Menguji koneksi…" else "Uji koneksi",
                    onClick = {
                        val current = ai
                        save(current)
                        testing = true
                        testResult = null
                        scope.launch {
                            try {
                                val model = graph.ai.testConnection()
                                testResult = "Terhubung! Model ${model.ifBlank { current.effectiveModel }} merespons."
                                testOk = true
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                testResult = friendlyAiMessage(t)
                                testOk = false
                            } finally {
                                testing = false
                            }
                        }
                    },
                    enabled = canTest,
                    loading = testing,
                    icon = Icons.Rounded.Refresh,
                )
                val result = testResult
                if (!testing && result != null) {
                    Spacer(Modifier.height(10.dp))
                    if (testOk) {
                        SuccessResultBox(result)
                    } else {
                        ErrorCard(message = result)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Mendukung Google Gemini (native) dan API kompatibel OpenAI (OpenAI, OpenRouter, DeepSeek, Groq, server sendiri).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            AppCard {
                Text(
                    text = "Target Belajar Harian",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Target: $target soal per hari",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = target.toFloat(),
                    onValueChange = { target = it.roundToInt() },
                    valueRange = 5f..100f,
                    steps = 18,
                    onValueChangeFinished = { graph.settings.setDailyTarget(target) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "5",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Target bersifat pengingat pribadi, tidak membatasi latihan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            AppCard {
                Text(
                    text = "Data & Privasi",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Semua sesi, jawaban, dan daftar review tersimpan lokal di perangkat. Yang dikirim ke penyedia AI hanya permintaan pembuatan soal/pembahasan beserta API key Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        dataMessage = null
                        dataError = false
                        showDelete = true
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Hapus semua data belajar",
                        fontWeight = FontWeight.Bold,
                    )
                }
                val message = dataMessage
                if (message != null) {
                    Spacer(Modifier.height(6.dp))
                    if (dataError) {
                        ErrorCard(message = message)
                    } else {
                        SuccessResultBox(message)
                    }
                }
            }
        }

        item {
            AppCard {
                Text(
                    text = "Aturan & Catatan Resmi",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Simulasi CAT SKD: 110 soal / 100 menit (TWK 30/30 mnt, TIU 35/35 mnt, TKP 45/45 mnt). " +
                        "Passing grade: TWK 65 · TIU 80 · TKP 166 (total 311). Benar TWK/TIU = 5, salah = 0; TKP skor 1–5. " +
                        "Tryout SKB CAT: 80 atau 100 soal / 90 menit; disarankan 80 soal. " +
                        "Acuan: KepmenPANRB No. 674 Tahun 2026 & PermenPANRB No. 18 Tahun 2026.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = WarningPalette.container,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = WarningPalette.content,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Soal dibuat AI mengikuti kisi-kisi; bukan soal resmi BKN. Verifikasi selalu aturan di portal resmi SSCASN/BKN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningPalette.content,
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Lolos CPNS v${BuildConfig.VERSION_NAME} · Dibuat dengan AI untuk belajar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Bukan aplikasi resmi pemerintah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Hapus semua data?",
            message = "Seluruh riwayat sesi, hasil, dan daftar review soal salah akan dihapus permanen. Pengaturan AI tidak terhapus.",
            confirmText = "Hapus semua",
            danger = true,
            onConfirm = {
                showDelete = false
                scope.launch {
                    try {
                        graph.repo.clearAllData()
                        dataMessage = "Semua data belajar berhasil dihapus."
                        dataError = false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        dataMessage = friendlyAiMessage(t)
                        dataError = true
                    }
                }
            },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun SettingsHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Penyedia AI, target belajar, dan data",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipFlow(
    items: List<T>,
    label: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            ChoiceChip(
                label = label(item),
                selected = isSelected(item),
                onClick = { onSelect(item) },
            )
        }
    }
}

@Composable
private fun SuccessResultBox(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SuccessPalette.container,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = SuccessPalette.content,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = SuccessPalette.content,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
