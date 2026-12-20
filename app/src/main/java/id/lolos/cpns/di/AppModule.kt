package id.lolos.cpns.di

import android.content.Context
import androidx.room.Room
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
import id.lolos.cpns.data.db.LolosDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** Penyedia objek aplikasi (database, scope, layanan AI) untuk Hilt. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LolosDatabase =
        Room.databaseBuilder(context, LolosDatabase::class.java, LolosDatabase.NAME).build()

    @Provides
    @Singleton
    fun provideAiClient(settings: SettingsStore): AiClient = DynamicAiClient(settings)

    @Provides
    @Singleton
    fun provideQuestionGenerator(ai: AiClient): QuestionGenerator = QuestionGeneratorImpl(ai)

    @Provides
    @Singleton
    fun provideTutor(ai: AiClient): Tutor = TutorImpl(ai)

    @Provides
    @Singleton
    fun provideSessionFactory(repo: Repo, generator: QuestionGenerator): SessionFactory =
        SessionFactory(repo, generator)
}

/** Pengikatan antarmuka ke implementasinya. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {

    @Binds
    @Singleton
    abstract fun bindRepo(impl: RepositoryImpl): Repo
}
