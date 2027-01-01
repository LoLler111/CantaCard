package dev.cantacard.review

import android.app.Activity

/** APK di GitHub: nessuna richiesta di recensione (chi non installa dal Play Store non può lasciarla). */
object InAppReview {
    const val AVAILABLE = false

    fun launch(activity: Activity) = Unit
}
