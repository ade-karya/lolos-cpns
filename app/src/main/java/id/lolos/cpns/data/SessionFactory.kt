package id.lolos.cpns.data

import id.lolos.cpns.ai.GenerateSpec
import id.lolos.cpns.ai.QuestionGenerator
import id.lolos.cpns.core.ExamTypes
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.SectionSpec
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionConfig
import id.lolos.cpns.core.SkdFormat
import id.lolos.cpns.core.SkbField
import id.lolos.cpns.core.SkbFields
import id.lolos.cpns.core.SkbFormat

/**
 * Pabrik sesi belajar: menyusun soal (via AI untuk simulasi/tryout/latihan, atau dari daftar
 * review) lalu menyimpannya lewat [Repo].
 */
class SessionFactory(
    private val repo: Repo,
    private val generator: QuestionGenerator,
) {

    suspend fun createSkdSimulation(
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Session {
        val total = SkdFormat.sections.sumOf { it.count }.toFloat().coerceAtLeast(1f)
        val questions = ArrayList<Question>(SkdFormat.sections.sumOf { it.count })
        var done = 0
        for (spec in SkdFormat.sections) {
            val labelSection = Sections.label(spec.section)
            onProgress(done / total, "Menyusun $labelSection 0/${spec.count}")
            val generated = generator.generate(
                GenerateSpec(
                    exam = ExamTypes.SKD,
                    section = spec.section,
                    count = spec.count,
                    difficulty = "Campuran",
                )
            ) { p, label ->
                val local = p.coerceIn(0f, 1f)
                val global = (done + local * spec.count) / total
                onProgress(
                    global.coerceIn(0f, 1f),
                    if (label.isNotBlank()) label else "Menyusun $labelSection",
                )
            }
            questions.addAll(generated)
            done += spec.count
        }
        onProgress(1f, "Semua soal siap")
        val config = SessionConfig(
            exam = ExamTypes.SKD,
            mode = Modes.SIMULASI_SKD,
            sections = SkdFormat.sections,
            timed = true,
        )
        return repo.createSession(config, questions, "Simulasi CAT SKD")
    }

    suspend fun createSkbTryout(
        paket: SkbFormat.Paket,
        field: SkbField,
        formasi: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Session {
        val formasiBersih = formasi?.trim()?.takeIf { it.isNotEmpty() }
        val spec = GenerateSpec(
            exam = ExamTypes.SKB,
            section = Sections.SKB,
            count = paket.count,
            fieldId = field.id,
            formasi = formasiBersih,
            difficulty = "Campuran",
        )
        val questions = generator.generate(spec) { p, label ->
            onProgress(p.coerceIn(0f, 1f), label)
        }
        onProgress(1f, "Semua soal siap")
        val config = SessionConfig(
            exam = ExamTypes.SKB,
            mode = Modes.TRYOUT_SKB,
            sections = listOf(SectionSpec(Sections.SKB, paket.count, paket.durationSec)),
            timed = true,
            fieldId = field.id,
            fieldLabel = field.label,
            formasi = formasiBersih,
        )
        return repo.createSession(
            config,
            questions,
            "Tryout SKB · ${field.label} (${paket.label})",
        )
    }

    suspend fun createPractice(
        section: String,
        count: Int,
        topic: String? = null,
        difficulty: String? = null,
        field: SkbField? = null,
        formasi: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): Session {
        val safeCount = count.coerceIn(1, 50)
        val topicBersih = topic?.trim()?.takeIf { it.isNotEmpty() }
        val formasiBersih = formasi?.trim()?.takeIf { it.isNotEmpty() }
        val isSkb = section == Sections.SKB
        val fieldEff = if (isSkb) (field ?: SkbFields.byId(null)) else null
        val exam = if (isSkb) ExamTypes.SKB else ExamTypes.SKD
        val diff = difficulty?.takeIf { it.isNotBlank() } ?: "Campuran"
        val spec = GenerateSpec(
            exam = exam,
            section = section,
            count = safeCount,
            fieldId = if (isSkb) fieldEff?.id else null,
            formasi = if (isSkb) formasiBersih else null,
            topic = topicBersih,
            difficulty = diff,
        )
        val questions = generator.generate(spec) { p, label ->
            onProgress(p.coerceIn(0f, 1f), label)
        }
        val config = SessionConfig(
            exam = exam,
            mode = Modes.LATIHAN,
            sections = listOf(SectionSpec(section, safeCount, 0)),
            timed = false,
            fieldId = if (isSkb) fieldEff?.id else null,
            fieldLabel = if (isSkb) fieldEff?.label else null,
            formasi = if (isSkb) formasiBersih else null,
            topic = topicBersih,
        )
        val title = "Latihan ${Sections.label(section)}" + (topicBersih?.let { " · $it" } ?: "")
        return repo.createSession(config, questions, title)
    }

    suspend fun createReviewSession(): Session {
        val items = repo.listReviewItems()
        if (items.isEmpty()) throw IllegalStateException("Belum ada soal di daftar review.")

        val grouped = LinkedHashMap<String, MutableList<Question>>()
        for (item in items) {
            val sec = item.question.section
            val list = grouped[sec]
            if (list != null) list.add(item.question) else grouped[sec] = mutableListOf(item.question)
        }
        val order = listOf(Sections.TWK, Sections.TIU, Sections.TKP, Sections.SKB)
        val orderedSections = order.filter { grouped.containsKey(it) } +
            grouped.keys.filter { it !in order }

        val sections = orderedSections.map { sec ->
            SectionSpec(sec, grouped.getValue(sec).size, 0)
        }
        val questions = orderedSections.flatMap { grouped.getValue(it) }
        val allSkb = orderedSections.isNotEmpty() && orderedSections.all { it == Sections.SKB }
        val config = SessionConfig(
            exam = if (allSkb) ExamTypes.SKB else ExamTypes.SKD,
            mode = Modes.REVIEW,
            sections = sections,
            timed = false,
        )
        return repo.createSession(
            config,
            questions,
            "Review Soal Salah (${items.size} soal)",
        )
    }
}
