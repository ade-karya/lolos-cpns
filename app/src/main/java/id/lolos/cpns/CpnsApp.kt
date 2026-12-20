package id.lolos.cpns

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import id.lolos.cpns.data.LegacyDataImporter
import javax.inject.Inject

/** Application utama; Hilt mengelola seluruh dependensi proses. */
@HiltAndroidApp
class CpnsApp : Application() {

    @Inject
    lateinit var legacyDataImporter: LegacyDataImporter

    override fun onCreate() {
        super.onCreate()
        legacyDataImporter.importIfNeeded()
    }
}
