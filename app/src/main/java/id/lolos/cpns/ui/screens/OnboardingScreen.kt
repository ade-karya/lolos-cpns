package id.lolos.cpns.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lolos.cpns.ai.friendlyAiMessage
import id.lolos.cpns.data.AiConfig
import id.lolos.cpns.data.AiPresets
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.components.AppCard
import id.lolos.cpns.ui.components.BrandMark
import id.lolos.cpns.ui.components.ChoiceChip
import id.lolos.cpns.ui.components.ErrorCard
import id.lolos.cpns.ui.components.Pill
import id.lolos.cpns.ui.components.PrimaryButton
import id.lolos.cpns.ui.components.SecondaryButton
import id.lolos.cpns.ui.theme.SuccessPalette
import id.lolos.cpns.ui.theme.WarningPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Layar perkenalan sekali tampil (bukan tab): memilih penyedia AI, mengisi API key/model,
 * dan menguji koneksi sebelum pengguna mulai belajar.
 */
@Composable
fun OnboardingScreen(graph: AppGraph, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var ai by remember { mutableStateOf(graph.settings.aiConfig()) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }

    val preset = ai.preset

    fun resetTest() {
        testResult = null
        testOk = false
    }

    fun save(next: AiConfig) {
        ai = next
        graph.settings.updateAi(next)
        resetTest()
    }

    val baseUrlMissing = preset.id == AiPresets.CUSTOM && ai.baseUrl.isBlank()
    val canUseAi = ai.apiKey.isNotBlank() && ai.effectiveModel.isNotBlank() && !baseUrlMissing && !testing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        BrandMark(size = 56.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Lolos CPNS",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Belajar, simulasi, dan bedah soal CPNS dibantu AI — sesuai kisi-kisi resmi.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Pill(
            text = "Soal dibuat AI · Bukan soal resmi BKN",
            palette = WarningPalette,
            icon = Icons.Rounded.Info,
        )
        Spacer(Modifier.height(20.dp))

        AppCard {
            Text(
                text = "Kenapa Lolos CPNS?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            FeatureItem(
                icon = Icons.Rounded.School,
                title = "Simulasi CAT SKD & Tryout SKB",
                description = "Simulasi CAT SKD 110 soal/100 menit + Tryout SKB 80 soal/90 menit, dengan timer per subtes seperti CAT.",
            )
            Spacer(Modifier.height(12.dp))
            FeatureItem(
                icon = Icons.Rounded.CheckCircle,
                title = "Latihan per kategori",
                description = "Latihan TWK, TIU, TKP, dan SKB dengan umpan balik instan di setiap jawaban.",
            )
            Spacer(Modifier.height(12.dp))
            FeatureItem(
                icon = Icons.Rounded.Refresh,
                title = "Review otomatis & tanya \"Kak Lolos\"",
                description = "Soal salah otomatis masuk daftar review, lalu tanyakan pembahasannya ke AI \"Kak Lolos\" kapan saja.",
            )
            Spacer(Modifier.height(12.dp))
            FeatureItem(
                icon = Icons.Rounded.Info,
                title = "Statistik progres & streak belajar",
                description = "Pantau akurasi, skor simulasi, aktivitas 7 hari terakhir, dan streak belajar harianmu.",
            )
        }

        SectionHeading("1 · Pilih penyedia AI")
        AppCard {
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

        SectionHeading("2 · API key & model")
        AppCard {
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
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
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
                enabled = canUseAi,
                icon = Icons.Rounded.Refresh,
            )
            if (testing) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Menghubungi penyedia AI…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val result = testResult
            if (!testing && result != null) {
                Spacer(Modifier.height(10.dp))
                if (testOk) {
                    SuccessResultBox(result)
                } else {
                    ErrorCard(message = result, title = "Koneksi gagal")
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        if (ai.apiKey.isBlank()) {
            Text(
                text = "Isi API key terlebih dahulu, atau lewati dan atur nanti di Pengaturan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        } else if (baseUrlMissing || ai.effectiveModel.isBlank()) {
            Text(
                text = "Lengkapi nama model dan Base URL untuk penyedia OpenAI-kompatibel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
        PrimaryButton(
            text = "Mulai Belajar",
            onClick = {
                save(ai)
                graph.settings.setOnboarded(true)
                onDone()
            },
            enabled = canUseAi,
            icon = Icons.Rounded.School,
        )
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = {
                graph.settings.setOnboarded(true)
                onDone()
            },
        ) {
            Text(
                text = "Lewati dulu",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Soal dan pembahasan dihasilkan AI berdasarkan kisi-kisi resmi. Soal bukan naskah resmi BKN. Kunci API disimpan lokal di perangkat.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun FeatureItem(icon: ImageVector, title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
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
