package id.lolos.cpns

import android.app.Application
import id.lolos.cpns.di.AppGraph

/** Application utama; menjaga satu [AppGraph] selama proses hidup. */
class CpnsApp : Application() {
    val graph: AppGraph by lazy { AppGraph.get(this) }
}
