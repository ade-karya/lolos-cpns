package id.lolos.cpns.core

object ExamTypes {
    const val SKD = "SKD"
    const val SKB = "SKB"
}

object Sections {
    const val TWK = "TWK"
    const val TIU = "TIU"
    const val TKP = "TKP"
    const val SKB = "SKB"

    fun label(section: String): String = when (section) {
        TWK -> "TWK"
        TIU -> "TIU"
        TKP -> "TKP"
        SKB -> "SKB"
        else -> section
    }

    fun longLabel(section: String): String = when (section) {
        TWK -> "Tes Wawasan Kebangsaan"
        TIU -> "Tes Intelegensia Umum"
        TKP -> "Tes Karakteristik Pribadi"
        SKB -> "Seleksi Kompetensi Bidang"
        else -> section
    }
}

object Modes {
    const val SIMULASI_SKD = "simulasi_skd"
    const val TRYOUT_SKB = "tryout_skb"
    const val LATIHAN = "latihan"
    const val REVIEW = "review"

    fun label(mode: String): String = when (mode) {
        SIMULASI_SKD -> "Simulasi CAT SKD"
        TRYOUT_SKB -> "Tryout SKB"
        LATIHAN -> "Latihan"
        REVIEW -> "Review Soal Salah"
        else -> mode
    }

    /** Mode dengan timer per subtes (tanpa umpan balik sampai selesai). */
    fun isTimed(mode: String): Boolean = mode == SIMULASI_SKD || mode == TRYOUT_SKB
}

/**
 * Ambang batas (passing grade) SKD CPNS.
 * Acuan: KepmenPANRB No. 674 Tahun 2026 (kebutuhan umum): TWK 65, TIU 80, TKP 166; total 311.
 * SKD: 110 soal, 100 menit (TWK 30, TIU 35, TKP 45).
 */
object PassingGrade {
    const val TWK = 65
    const val TIU = 80
    const val TKP = 166
    const val TOTAL = TWK + TIU + TKP

    fun forSection(section: String): Int? = when (section) {
        Sections.TWK -> TWK
        Sections.TIU -> TIU
        Sections.TKP -> TKP
        else -> null
    }
}

data class SkbField(
    val id: String,
    val label: String,
    val shortDesc: String,
    val scopePrompt: String,
)

object SkbFields {
    val all: List<SkbField> = listOf(
        SkbField(
            id = "umum",
            label = "Umum & Administrasi",
            shortDesc = "Administrasi, keuangan, hukum, SDM, pelayanan publik",
            scopePrompt = "kompetensi bidang administrasi pemerintahan: administrasi perkantoran, manajemen SDM aparatur, " +
                "pengelolaan keuangan negara/APBN, hukum administrasi negara, kearsipan, pelayanan publik, organisasi dan tata laksana, " +
                "serta kompetensi jabatan administrasi (mis. analis SDM aparatur, analis keuangan, arsiparis, pranata komputer, penyuluh)",
        ),
        SkbField(
            id = "guru",
            label = "Guru & Pendidikan",
            shortDesc = "Pedagogik, profesional keguruan, kurikulum",
            scopePrompt = "kompetensi bidang guru dan tenaga kependidikan: kompetensi pedagogik, kompetensi profesional sesuai " +
                "mata pelajaran/bidang studi formasi, kompetensi sosial, kompetensi kepribadian, Kurikulum Merdeka, asesmen pembelajaran, " +
                "dan manajemen pendidikan",
        ),
        SkbField(
            id = "kesehatan",
            label = "Kesehatan",
            shortDesc = "Keperawatan, kebidanan, gizi, farmasi, kesmas",
            scopePrompt = "kompetensi bidang kesehatan: keperawatan, kebidanan, gizi, farmasi, teknologi laboratorium medik, " +
                "kesehatan masyarakat, rekam medis dan informasi kesehatan, serta administrasi rumah sakit sesuai formasi",
        ),
        SkbField(
            id = "teknis",
            label = "Teknis & Lainnya",
            shortDesc = "IT, pertanian, PU, statistika, lingkungan, dll.",
            scopePrompt = "kompetensi teknis sesuai formasi, misalnya teknologi informasi, statistika, pertanian, peternakan, perikanan, " +
                "kehutanan, pekerjaan umum, lingkungan, geodesi, perhubungan, dan keteknikan lain",
        ),
    )

    fun byId(id: String?): SkbField = all.firstOrNull { it.id == id } ?: all.first()
    fun label(id: String?): String = byId(id).label
}

/** Format resmi SKD CAT BKN: 110 soal, 100 menit (30 TWK/30 mnt, 35 TIU/35 mnt, 45 TKP/45 mnt). */
object SkdFormat {
    val sections: List<SectionSpec> = listOf(
        SectionSpec(Sections.TWK, 30, 30 * 60),
        SectionSpec(Sections.TIU, 35, 35 * 60),
        SectionSpec(Sections.TKP, 45, 45 * 60),
    )
    const val TOTAL_QUESTIONS = 110
    const val TOTAL_MINUTES = 100
}

/** Format tryout SKB CAT: 80 soal (jabatan dominan hitungan) atau 100 soal, 90 menit. */
object SkbFormat {
    data class Paket(val id: String, val label: String, val description: String, val count: Int, val durationSec: Int)

    val ringkas = Paket("ringkas", "Paket Ringkas", "40 soal · 60 menit", 40, 60 * 60)
    val penuh = Paket("penuh", "Paket Penuh", "80 soal · 90 menit · setara CAT BKN", 80, 90 * 60)
    val pakets = listOf(ringkas, penuh)
    fun byId(id: String?): Paket = pakets.firstOrNull { it.id == id } ?: ringkas
}
