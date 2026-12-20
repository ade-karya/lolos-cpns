package id.lolos.cpns.di

import javax.inject.Qualifier

/** Scope coroutine sepanjang umur proses aplikasi. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
