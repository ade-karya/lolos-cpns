package id.lolos.cpns.ui

/** Semua rute navigasi aplikasi (Navigation Compose). */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val REVIEW = "review"
    const val STATS = "stats"
    const val SETTINGS = "settings"

    const val SETUP_SIMULASI = "setup/simulasi"
    const val SETUP_LATIHAN = "setup/latihan"
    const val SETUP_SKB = "setup/skb"

    const val EXAM = "exam/{sessionId}"
    const val PRACTICE = "practice/{sessionId}"
    const val RESULT = "result/{sessionId}"
    const val DISCUSS = "discuss/{sessionId}/{questionId}"

    /** sessionId semu untuk membuka pembahasan dari daftar review / beranda. */
    const val REVIEW_SESSION_ID = "review"

    fun exam(sessionId: String): String = "exam/$sessionId"
    fun practice(sessionId: String): String = "practice/$sessionId"
    fun result(sessionId: String): String = "result/$sessionId"
    fun discuss(sessionId: String, questionId: String): String = "discuss/$sessionId/$questionId"
    fun discussReview(questionId: String): String = discuss(REVIEW_SESSION_ID, questionId)

    val tabRoutes: Set<String> = setOf(HOME, REVIEW, STATS, SETTINGS)
}
