package id.lolos.cpns.ui

import kotlinx.serialization.Serializable

/**
 * Destinasi navigasi type-safe (Navigation Compose + kotlinx.serialization).
 * Argumen rute dibawa sebagai properti data class, bukan string manual.
 */
@Serializable
sealed interface Dest {

    @Serializable data object Onboarding : Dest
    @Serializable data object Home : Dest
    @Serializable data object Review : Dest
    @Serializable data object Stats : Dest
    @Serializable data object Settings : Dest

    @Serializable data object SimulasiSetup : Dest
    @Serializable data object PracticeSetup : Dest
    @Serializable data object SkbSetup : Dest

    @Serializable data class Exam(val sessionId: String) : Dest
    @Serializable data class Practice(val sessionId: String) : Dest
    @Serializable data class Result(val sessionId: String) : Dest
    @Serializable data class Discuss(val sessionId: String, val questionId: String) : Dest

    companion object {
        /** sessionId semu untuk membuka pembahasan dari daftar review. */
        const val REVIEW_SESSION_ID = "review"

        fun discussReview(questionId: String): Discuss = Discuss(REVIEW_SESSION_ID, questionId)

        /** Destinasi yang ditampilkan dengan bottom navigation bar. */
        val tabs: Set<Dest> = setOf(Home, Review, Stats, Settings)
    }
}
