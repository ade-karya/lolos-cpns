# Lolos CPNS — Belajar, Simulasi CAT, dan Tanya AI

Aplikasi Android (Kotlin + Jetpack Compose + Material 3) untuk mempersiapkan **Seleksi Kompetensi Dasar (SKD)** dan **Seleksi Kompetensi Bidang (SKB)** CPNS. Bank soal **dibuat oleh AI** mengikuti kisi-kisi resmi, pembahasan **sepenuhnya lewat chat AI "Kak Lolos"**, dan seluruh riwayat belajar tersimpan **offline di perangkat**.

> **Catatan penting:** soal dan pembahasan dihasilkan AI, **bukan naskah soal resmi BKN**. Aplikasi ini bukan aplikasi resmi pemerintah. Verifikasi selalu aturan terbaru di portal SSCASN/BKN.

---

## Fitur

| Fitur | Keterangan |
|---|---|
| **Simulasi CAT SKD** | Format resmi: **110 soal / 100 menit** — TWK 30 soal/30 menit, TIU 35/35, TKP 45/45. Timer per subtes (tidak bisa kembali ke subtes sebelumnya), tanda **ragu-ragu**, navigator nomor soal, jawaban bisa diubah selama subtes berjalan, sesi bisa dijeda & dilanjutkan (waktu tetap berjalan). |
| **Tryout SKB** | Simulasi CAT SKB: **Paket Penuh 80 soal/90 menit** (setara CAT BKN) atau **Paket Ringkas 40 soal/60 menit**. Pilih bidang: Umum & Administrasi, Guru & Pendidikan, Kesehatan, Teknis & Lainnya; opsional isi formasi/jabatan agar soal lebih spesifik. |
| **Latihan per Kategori** | TWK, TIU, TKP, atau SKB; pilih jumlah soal (5–30), tingkat kesulitan (Campuran/Mudah/Sedang/Sulit/HOTS), dan fokus topik opsional. **Umpan balik instan** setelah menjawab; soal bisa dilewati. |
| **Review Soal Salah** | Otomatis mengumpulkan soal yang belum dikuasai. Jawab benar (atau skor ≥ 4 untuk TKP) saat review → soal **otomatis keluar** dari daftar. Bisa juga dihapus manual. |
| **Tanya AI (Kak Lolos)** | Chat pembahasan per soal (dari hasil, review, atau saat latihan): streaming jawaban, saran pertanyaan cepat, tombol Stop, coba lagi. Konteks soal, kunci/skor TKP, dan jawabanmu ikut dikirim ke AI. |
| **Statistik & Progres** | Ringkasan sesi, soal, akurasi, rata-rata skor, streak harian, grafik aktivitas 7 hari, penguasaan per subtes, kelulusan simulasi, riwayat sesi. |
| **Pengaturan AI** | Gemini native (bawaan) atau OpenAI-kompatibel: OpenAI, OpenRouter, DeepSeek, Groq, atau server sendiri (base URL + model + API key). Tombol **Uji koneksi**. |
| **Onboarding & Privasi** | Alur awal berisi penjelasan + pengaturan API key. Semua data belajar di Room lokal; API key di DataStore privat dan hanya dikirim ke penyedia AI yang dipilih. |

### Aturan penilaian yang dipakai

- **SKD (KepmenPANRB No. 674 Tahun 2026 & PermenPANRB No. 18 Tahun 2026):** 110 soal / 100 menit.
  - TWK 30 soal / 30 menit — passing grade **65**
  - TIU 35 soal / 35 menit — passing grade **80**
  - TKP 45 soal / 45 menit — passing grade **166**
  - Total passing grade **311**. TWK/TIU: benar **5**, salah/tidak dijawab **0**. TKP: tiap opsi berskor **1–5**. Lulus SKD jika **semua** passing grade subtes terpenuhi. Skor maksimal SKD 550.
- **SKB CAT:** 80 soal / 90 menit (jabatan dominan hitungan) atau 100 soal / 90 menit; benar 5, salah 0; skor maksimal = jumlah soal × 5. Di aplikasi tersedia paket 80 soal (90 menit) dan paket ringkas 40 soal (60 menit).
- **Aturan review di aplikasi:** TWK/TIU/SKB salah atau tidak dijawab (pada sesi selesai) → masuk review; TKP skor ≤ 3 → masuk review; dikuasai = benar / skor ≥ 4 → keluar dari review.

---

## Penyedia AI

Tanpa API key, fitur pembuatan soal dan chat tidak bisa dipakai (aplikasi tetap bisa dibuka untuk melihat pengaturan).

| Penyedia | Model bawaan | Keterangan |
|---|---|---|
| **Google Gemini** (rekomendasi) | `gemini-helium` | API native `generateContent`/`streamGenerateContent`. Ada paket gratis di Google AI Studio. Model bisa diganti (saran: `gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`). |
| OpenAI | `gpt-4.1-mini` | Endpoint `/chat/completions`. |
| OpenRouter | `google/gemini-2.5-flash` | Satu kunci untuk banyak model (termasuk beberapa model gratis). |
| DeepSeek | `deepseek-chat` | Murah. |
| Groq | `llama-3.3-70b-versatile` | Inferensi cepat. |
| OpenAI-kompatibel | bebas | Isi base URL (mis. `https://host/api/v1`) dan model. |

### Mendapatkan API key Gemini (gratis)

1. Buka <https://aistudio.google.com/app/apikey> di browser.
2. Masuk dengan akun Google, lalu **Create API key**.
3. Salin kunci (biasanya diawali `AIza...`).
4. Di aplikasi: **Onboarding** atau tab **Pengaturan** → tempel API key → tekan **Uji koneksi** → **Mulai Belajar**.

Model bawaan ada di field *Model* dan dapat diubah — jika suatu model tidak tersedia untuk akunmu, pilih model lain dari saran atau ketik manual.

### Catatan teknis lapisan AI

- **Gemini:** POST `{baseUrl}/models/{model}:streamGenerateContent?alt=sse` (SSE) dan `:generateContent`; header `x-goog-api-key`. Tidak mengirim `temperature`/`topP`/`topK` (tidak didukung/diabaikan model Gemini terbaru); memakai `systemInstruction` dan `generationConfig { maxOutputTokens, responseMimeType }`.
- **OpenAI-kompatibel:** POST `{baseUrl}/chat/completions` dengan `stream: true`, `Authorization: Bearer`, `max_tokens`, dan `response_format: {"type":"json_object"}` saat membuat soal (otomatis diulang tanpa `response_format` bila server menolak dengan 400).
- **Pembuatan soal:** per subtes, dibatch (mis. 15 TWK / 12 TIU / 15 TKP / 10 SKB per permintaan), prompt memuat kisi-kisi resmi, output JSON divalidasi ketat (5 opsi unik, kunci A–E, TKP skor 1–5 semua berbeda), duplikat dibuang, dan kekurangan diulang otomatis. Progres ditampilkan langsung di layar setup.
- **Pembahasan:** streaming token, `onDelta` dari thread jaringan dimarsalkan ke thread utama UI.

---

## Tangkapan Layar Alur

1. **Onboarding** → pilih penyedia, API key, uji koneksi.
2. **Beranda** → kartu Simulasi CAT SKD, Tryout SKB, Latihan per Kategori, Review Soal Salah, Statistik; kartu "Lanjutkan" muncul bila ada sesi terjeda.
3. **Setup** → aturan & opsi → panel progres pembuatan soal AI (bisa dibatalkan).
4. **Ujian / Latihan** → timer, soal, opsi, ragu-ragu, navigator nomor; latihan menampilkan umpan balik + skor + tautan Tanya AI.
5. **Hasil** → skor total, status kelulusan & passing grade per subtes, bedah soal (kunci, skor TKP, alasan), tombol Tanya AI.
6. **Diskusi** → chat dengan Kak Lolos, saran pertanyaan, streaming.
7. **Review & Statistik** → kelola soal salah, lihat tren 7 hari dan penguasaan subtes.

---

## Arsitektur & Struktur Kode

```
app/src/main/java/id/lolos/cpns/
├── CpnsApp.kt / MainActivity.kt      # Application + Activity (edge-to-edge)
├── core/                             # Model murni + logika tanpa Android (mudah diuji)
│   ├── Models.kt                     # Question, Session, SessionConfig, SessionSummary, ...
│   ├── Constants.kt                  # ExamTypes, Sections, Modes, PassingGrade, SkbFields, SkdFormat, SkbFormat
│   ├── Scoring.kt                    # Aturan skor, mastery, needsReview, summarize
│   ├── Stats.kt                      # StatsCalculator (streak, 7 hari, per subtes, riwayat)
│   └── Format.kt                     # Format tanggal/durasi/skor Indonesia
├── ai/
│   ├── Ai.kt                         # Kontrak AiClient, QuestionGenerator, Tutor, AiException
│   ├── HttpSupport.kt                # OkHttp, pemetaan error HTTP/IO
│   ├── GeminiClient.kt               # Gemini native (SSE + generateContent)
│   ├── OpenAiClient.kt               # OpenAI-kompatibel (SSE + fallback JSON)
│   ├── DynamicAiClient.kt            # Membaca konfigurasi terkini dari SettingsStore
│   ├── Prompts.kt                    # Prompt kisi-kisi CPNS + prompt tutor
│   ├── QuestionParser.kt             # Parser JSON toleran + validasi ketat → Question
│   ├── QuestionGeneratorImpl.kt      # Batching, dedup, retry, progres
│   └── TutorImpl.kt                  # Chat pembahasan streaming
├── data/
│   ├── Repo.kt / RepositoryImpl.kt   # Kontrak + implementasi Room (sessions, review_items)
│   ├── db/                          # Entitas Room, DAO, database, mapper JSON
│   ├── SessionFactory.kt             # Merakit sesi simulasi/tryout/latihan/review
│   ├── Settings.kt                   # DataStore Preferences + StateFlow
│   └── AiPresets.kt                  # Preset penyedia AI
├── di/                              # Modul Hilt (database, scope aplikasi, layanan AI)
└── ui/
    ├── AppRoot.kt / Nav.kt           # Navigasi type-safe (kotlinx.serialization) + bottom bar
    ├── AppShellViewModel.kt         # Layar awal & badge review
    ├── theme/                        # Warna, tipografi, bentuk, Material3 light/dark
    ├── components/Common.kt          # Komponen UI bersama
    └── screens/                      # Tiap layar + ViewModel-nya (Onboarding, Home, Settings,
                                      # SimulasiSetup, Exam, Result, PracticeSetup, SkbSetup,
                                      # Practice, Review, Discuss, Stats)
```

- **Arsitektur Jetpack:** Hilt (DI), Room (database), DataStore (pengaturan), ViewModel + StateFlow (state tiap layar), Navigation Compose type-safe (rute `@Serializable`), Compose + Material3 (UI), OkHttp + kotlinx.serialization (jaringan & JSON), coroutines (async). Tidak memakai Retrofit atau Coil karena tidak ada kebutuhan gambar/endpoint REST generik.
- **Skema Room** `lolos_cpns_room.db`:
  - `sessions(id PK, mode, exam, field, title, started_at, finished_at, total_score, max_score, passed, summary_json, data_json)` — `data_json` menyimpan `Session` lengkap (termasuk progres untuk melanjutkan).
  - `review_items(question_id PK, question_json, section, topic, added_at, wrong_count, last_wrong_at, source_mode)`.
  - Saat pertama dibuka setelah update, data dari database SQLite manual versi 1.0.0 (`lolos_cpns.db`) diimpor sekali ke Room lalu file lama diganti nama menjadi `lolos_cpns.db.imported`.
- **Navigasi:** tab `Home`, `Review`, `Stats`, `Settings` (Scaffold + NavigationBar, badge jumlah review); rute penuh `Onboarding`, `SimulasiSetup`, `PracticeSetup`, `SkbSetup`, `Exam(sessionId)`, `Practice(sessionId)`, `Result(sessionId)`, `Discuss(sessionId, questionId)`.
- **Dependensi utama:** AGP 8.7.3, Kotlin 2.0.20, KSP, Compose BOM 2024.10.01 (Material3), navigation-compose 2.8.1, lifecycle 2.8.6, Hilt 2.52, Room 2.6.1, DataStore 1.1.1, OkHttp 4.12.0, kotlinx-serialization-json 1.7.3, coroutines 1.8.1, JUnit4 + MockWebServer untuk tes.

---

## Build & Instalasi

Prasyarat: JDK 17+ (diuji JDK 21), Android SDK Platform 35 + Build-Tools 35.0.0, koneksi internet untuk mengunduh dependensi.

```bash
export ANDROID_HOME=/opt/android-sdk      # sesuaikan dengan SDK Anda (atau tulis sdk.dir di local.properties)
cd lolos-cpns
./gradlew testDebugUnitTest               # tes unit JVM (skor, statistik, parser, klien AI, generator)
./gradlew assembleRelease                 # APK rilis bertanda tangan (butuh keystore.properties)
```

- **APK rilis:** `app/build/outputs/apk/release/app-release.apk`. Salin ke perangkat lalu izinkan pemasangan dari sumber tak dikenal.
- **Penandatanganan rilis:** `app/build.gradle.kts` membaca `keystore.properties` di akar proyek:
  ```properties
  storeFile=../release-signing/lolos-cpns.keystore
  storePassword=...
  keyAlias=loloscpns
  keyPassword=...
  ```
  Bila file/keystore tidak ada, build rilis jatuh ke kunci debug (tidak untuk dipublikasikan). `keystore.properties`, `*.keystore`, dan `local.properties` tidak disertakan dalam repo (lihat `.gitignore`).
- Rilis memakai `isMinifyEnabled = true`, `isShrinkResources = true`, dengan aturan ProGuard untuk kotlinx.serialization & OkHttp.
- `minSdk 26` (Android 8.0), `targetSdk/compileSdk 35`.

### Tes

```bash
./gradlew testDebugUnitTest
```

Mencakup:
- `ScoringTest` — aturan skor objektif/TKP, mastery, review, passing grade simulasi SKD (lulus/gagal), normalisasi 100.
- `StatsTest` / `FormatTest` — agregasi statistik, streak, aktivitas 7 hari, format durasi/tanggal/skor.
- `QuestionParserTest` — parsing JSON (fence, teks pembuka, objek/array), validasi 5 opsi, kunci huruf/teks/angka, TKP skor unik.
- `QuestionGeneratorTest` — batching, dedup, retry, error non-retryable.
- `AiClientTest` — SSE Gemini & OpenAI-kompatibel via MockWebServer, header, ketiadaan parameter suhu, retry `response_format`, pemetaan error.

---

## Privasi & Batasan

- Data sesi, jawaban, statistik, dan daftar review disimpan di database lokal aplikasi. Tidak ada akun, server backend, iklan, atau analytics.
- API key disimpan di DataStore privat aplikasi dan dikirim hanya ke endpoint penyedia AI yang dipilih pengguna. Base URL kustom memakai HTTPS (cleartext traffic dinonaktifkan).
- Yang dikirim ke AI: permintaan pembuatan soal (kisi-kisi, preferensi) dan pesan chat pembahasan beserta konteks soal/jawaban.
- Kualitas & kecepatan pembuatan soal bergantung pada penyedia, model, kuota, dan koneksi. Generator sudah membatch, memvalidasi, dan mengulang otomatis, tetapi soal AI tetap bisa keliru — gunakan sebagai bahan latihan.
- Aplikasi tidak memiliki emulator/uji instrumentasi di lingkungan build ini; verifikasi dilakukan lewat kompilasi penuh, unit test JVM, dan pemeriksaan APK rilis bertanda tangan.
