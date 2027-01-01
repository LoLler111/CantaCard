package dev.cantacard.review

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Riquadro di Google Play con stelle e commento, senza uscire dall'app. Decide Google se mostrarlo
 * (c'è un limite di frequenza, e mai a chi ha già recensito) e non dice com'è andata: qualunque
 * errore si ignora e l'app va avanti come sempre.
 */
object InAppReview {
    const val AVAILABLE = true

    fun launch(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener(activity) { request ->
            // Nel frattempo si può aver aperto una tessera: sopra il codice non deve comparire niente.
            if (request.isSuccessful && activity.hasWindowFocus()) {
                manager.launchReviewFlow(activity, request.result)
            }
        }
    }
}
