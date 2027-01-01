package dev.cantacard.review

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import dev.cantacard.app
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Propone una recensione (riquadro di Google Play, [InAppReview]) tornando alla lista dopo un
 * momento tranquillo: una tessera salvata o le impostazioni chiuse. Mai all'apertura dell'app né
 * tornando da una tessera mostrata in cassa. Stato nelle preferenze
 * `review`, fuori dal file di backup e dalla sincronizzazione.
 */
class ReviewPrompt(private val context: Context) {

    private val prefs by lazy { context.getSharedPreferences("review", Context.MODE_PRIVATE) }
    private var momentAt: Long? = null

    fun calmMoment() {
        momentAt = SystemClock.elapsedRealtime()
    }

    /** Si sta mostrando una tessera (anche dopo averla modificata): tornando alla lista non si chiede niente. */
    fun cancelMoment() {
        momentAt = null
    }

    /** L'utente è andato a recensire dalle impostazioni: non glielo si chiede più. */
    fun markRated() {
        prefs.edit().putBoolean(KEY_RATED, true).apply()
    }

    fun onListShown(activity: ComponentActivity) {
        val moment = momentAt
        momentAt = null
        if (!ReviewRules.isFresh(moment, SystemClock.elapsedRealtime())) return
        activity.lifecycleScope.launch {
            // Prima si vede la lista; se intanto si apre altro, non si chiede niente.
            delay(DELAY_MS)
            if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || !activity.hasWindowFocus()) return@launch
            val now = System.currentTimeMillis()
            val opens = context.app.cards.cards.value.orEmpty().sumOf { it.useCount }
            val ask = ReviewRules.shouldAsk(
                now = now,
                installedAt = installedAt() ?: return@launch,
                opens = opens,
                askedAt = prefs.getLong(KEY_ASKED, 0),
                rated = prefs.getBoolean(KEY_RATED, false),
            )
            if (!ask) return@launch
            prefs.edit().putLong(KEY_ASKED, now).apply()
            InAppReview.launch(activity)
        }
    }

    private fun installedAt(): Long? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        const val KEY_ASKED = "askedAt"
        const val KEY_RATED = "rated"
        const val DELAY_MS = 800L
    }
}
