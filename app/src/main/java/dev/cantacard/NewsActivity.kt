package dev.cantacard

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.cantacard.news.News
import dev.cantacard.ui.CantaCardTheme
import dev.cantacard.ui.news.NewsScreen

/** Pagina "Novità" (dalla prima riga delle impostazioni). Aperta, i pallini spariscono. */
class NewsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        app.news.markSeen()
        setContent {
            CantaCardTheme {
                NewsScreen(News.entries, onBack = ::finish)
            }
        }
    }
}
