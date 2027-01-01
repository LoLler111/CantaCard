package dev.cantacard.review

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import dev.cantacard.R
import dev.cantacard.app
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Messaggio "Lascia una recensione" in fondo alla lista (solo variante "play"). Nessuna app può
 * sapere chi ha già recensito: per questo c'è "Già fatto". Stato solo su questo telefono, nelle
 * preferenze `review`, fuori dal file di backup e dalla sincronizzazione.
 */
class ReviewInvites(private val context: Context) {

    private val prefs by lazy { context.getSharedPreferences("review", Context.MODE_PRIVATE) }

    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    /** All'apertura della lista, fuori dal thread principale. */
    suspend fun refresh() {
        val cards = context.app.cards.cards.filterNotNull().first()
        _visible.value = ReviewRules.visible(
            now = System.currentTimeMillis(),
            installedAt = installedAt() ?: return,
            opens = cards.sumOf { it.useCount },
            closedAt = prefs.getLong(KEY_CLOSED_AT, 0),
            closed = prefs.getInt(KEY_CLOSED, 0),
            done = prefs.getBoolean(KEY_DONE, false),
        )
    }

    /** La ×: torna dopo una settimana, al massimo [ReviewRules.MAX_CLOSED] volte in tutto. */
    fun close() {
        _visible.value = false
        prefs.edit()
            .putLong(KEY_CLOSED_AT, System.currentTimeMillis())
            .putInt(KEY_CLOSED, prefs.getInt(KEY_CLOSED, 0) + 1)
            .apply()
    }

    /** "Già fatto": non torna più. */
    fun markDone() {
        _visible.value = false
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    /** Apre la scheda del Play Store; il messaggio non torna più. */
    fun openStore(activity: Activity) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(STORE_URL)))
            markDone()
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.update_no_browser, Toast.LENGTH_LONG).show()
        }
    }

    private fun installedAt(): Long? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        const val KEY_CLOSED_AT = "closedAt"
        const val KEY_CLOSED = "closed"
        const val KEY_DONE = "done"
        const val STORE_URL = "https://play.google.com/store/apps/details?id=io.github.loller111.cantacard"
    }
}
