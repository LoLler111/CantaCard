package dev.cantacard.update

import dev.cantacard.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Controllo degli aggiornamenti su GitHub Releases, a ogni avvio, in background e senza errori
 * visibili. L'app non installa niente: la riga nella lista apre nel browser il link dell'APK della
 * versione più recente, trovato qui a ogni controllo, e l'installazione la fa Android.
 * (Un'app con `REQUEST_INSTALL_PACKAGES` che scarica APK viene segnalata da Play Protect.)
 *
 * Niente API REST di GitHub (`api.github.com`): senza account permette 60 richieste l'ora per
 * indirizzo IP, in comune fra tutti i telefoni della stessa rete. Le versioni si leggono dal feed
 * pubblico `releases.atom` e l'APK si chiama sempre `CantaCard-<versione>.apk`: i link di
 * github.com non hanno quel limite. (`releases/latest` non serve: ignora le pre-release.)
 */
class AppUpdater(private val scope: CoroutineScope, cacheDir: File) {

    // Copia della risposta dell'API salvata dalle versioni fino alla 0.3.0: non serve più.
    private val oldCache = File(cacheDir, "update")

    private val _available = MutableStateFlow<AppRelease?>(null)

    /** La versione più recente di quella installata, `null` se non ce n'è o non si sa. */
    val available: StateFlow<AppRelease?> = _available.asStateFlow()

    private val checked = AtomicBoolean(false)

    /** Una volta per avvio dell'app: chiamarlo quando la lista è già mostrata. */
    fun checkOnStart() {
        if (!checked.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            oldCache.deleteRecursively()
            _available.value = findUpdate()
        }
    }

    /**
     * La versione più alta del feed con il suo APK; se manca l'APK (release appena creata) la
     * successiva, al massimo [MAX_TRIES]. `null` se non c'è niente di nuovo o qualcosa fallisce.
     */
    private fun findUpdate(): AppRelease? = try {
        val atom = fetchFeed()
        atom?.let { UpdateFeed.newerVersions(it, BuildConfig.VERSION_NAME) }.orEmpty()
            .take(MAX_TRIES)
            .firstNotNullOfOrNull { version -> apkSize(apkUrl(version))?.let { AppRelease(version, apkUrl(version), it) } }
    } catch (e: IOException) {
        null
    } catch (e: RuntimeException) {
        // Mai crash per un controllo facoltativo.
        null
    }

    /** Il feed delle release, con timeout brevi; `null` se non risponde bene. */
    private fun fetchFeed(): String? {
        val connection = open(FEED_URL)
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            return connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_BYTES) return null
                }
                out.toByteArray().decodeToString()
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Dimensione dell'APK in byte (0 se sconosciuta), `null` se la release non ce l'ha. Chiede solo il
     * primo byte (`Range`): la risposta `206` riporta la dimensione intera in `Content-Range`.
     */
    private fun apkSize(url: String): Long? {
        val connection = open(url).apply { setRequestProperty("Range", "bytes=0-0") }
        try {
            return when (connection.responseCode) {
                HttpURLConnection.HTTP_PARTIAL ->
                    connection.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: 0L
                HttpURLConnection.HTTP_OK -> connection.contentLengthLong.coerceAtLeast(0L)
                else -> null
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 10_000
        useCaches = false
        // I file delle release rimandano al server dei download di GitHub (sempre HTTPS).
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "CantaCard")
    }

    private companion object {
        const val REPO_URL = "https://github.com/LoLler111/CantaCard"
        const val FEED_URL = "$REPO_URL/releases.atom"
        const val MAX_BYTES = 1024 * 1024
        const val MAX_TRIES = 3

        /** Il nome dell'APK è fisso (vedi le istruzioni di rilascio): si ricava dalla versione. */
        fun apkUrl(version: String) = "$REPO_URL/releases/download/v$version/CantaCard-$version.apk"
    }
}
