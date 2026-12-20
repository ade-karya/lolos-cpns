package id.lolos.cpns.di

import android.content.Context
import id.lolos.cpns.ai.AiClient
import id.lolos.cpns.ai.DynamicAiClient
import id.lolos.cpns.ai.QuestionGenerator
import id.lolos.cpns.ai.QuestionGeneratorImpl
import id.lolos.cpns.ai.Tutor
import id.lolos.cpns.ai.TutorImpl
import id.lolos.cpns.data.Repo
import id.lolos.cpns.data.RepositoryImpl
import id.lolos.cpns.data.SessionFactory
import id.lolos.cpns.data.SettingsStore

/**
 * Wadah dependensi sederhana (tanpa framework DI). Satu instance per proses aplikasi.
 */
class AppGraph private constructor(context: Context) {
    val settings: SettingsStore = SettingsStore(context)
    val repo: Repo = RepositoryImpl(context)
    val ai: AiClient = DynamicAiClient(settings)
    val generator: QuestionGenerator = QuestionGeneratorImpl(ai)
    val tutor: Tutor = TutorImpl(ai)
    val sessionFactory: SessionFactory = SessionFactory(repo, generator)

    companion object {
        @Volatile
        private var instance: AppGraph? = null

        fun get(context: Context): AppGraph {
            return instance ?: synchronized(this) {
                instance ?: AppGraph(context.applicationContext).also { instance = it }
            }
        }
    }
}
