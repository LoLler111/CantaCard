package dev.cantacard.news

import android.content.Context
import android.content.pm.PackageManager
import dev.cantacard.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Novità già viste e funzioni nuove già usate, solo su questo telefono (fuori da backup e sincronizzazione). */
class NewsPrefs(private val context: Context) {

    private val prefs = context.getSharedPreferences("news", Context.MODE_PRIVATE)

    private val _unseen: MutableStateFlow<Boolean>

    init {
        // Prima apertura di una versione con le Novità: installata da zero o aggiornata?
        if (!prefs.contains(KEY_SEEN)) {
            prefs.edit().putInt(KEY_SEEN, News.initialSeen(isFreshInstall())).apply()
        }
        _unseen = MutableStateFlow(News.hasUnseen(prefs.getInt(KEY_SEEN, 0)))
    }

    /** C'è una voce non ancora vista: pallino sul ⋮ della lista e sulla riga "Novità". */
    val unseen: StateFlow<Boolean> = _unseen.asStateFlow()

    /** Pagina "Novità" aperta: via i pallini. */
    fun markSeen() {
        if (!_unseen.value) return
        _unseen.value = false
        prefs.edit().putInt(KEY_SEEN, News.latest).apply()
    }

    /** "Nuovo" accanto a "Condividi" nel menu della tessera. */
    fun isShareNew(): Boolean =
        News.badgeVisible(News.SHARE_SINCE, BuildConfig.VERSION_CODE, prefs.getBoolean(KEY_SHARE_USED, false))

    fun markShareUsed() {
        if (!prefs.getBoolean(KEY_SHARE_USED, false)) prefs.edit().putBoolean(KEY_SHARE_USED, true).apply()
    }

    private fun isFreshInstall(): Boolean = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.firstInstallTime == info.lastUpdateTime
    } catch (e: PackageManager.NameNotFoundException) {
        true
    }

    private companion object {
        const val KEY_SEEN = "seen"
        const val KEY_SHARE_USED = "shareUsed"
    }
}
