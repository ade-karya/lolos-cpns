package id.lolos.cpns

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.lolos.cpns.ui.AppRoot
import id.lolos.cpns.ui.theme.LolosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LolosTheme {
                AppRoot()
            }
        }
    }
}
