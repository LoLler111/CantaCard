package dev.cantacard.update

/** Una versione di CantaCard pubblicata su GitHub Releases, con il suo APK. */
data class AppRelease(
    val version: String,
    val apkUrl: String,
    /** Dimensione del file in byte; 0 se sconosciuta. */
    val apkSize: Long,
)

/**
 * Lettura del feed pubblico delle release (`github.com/LoLler111/CantaCard/releases.atom`: le ultime 10,
 * pre-release comprese, bozze escluse) e confronto delle versioni.
 */
object UpdateFeed {

    // <link rel="alternate" type="text/html" href="https://github.com/LoLler111/CantaCard/releases/tag/v0.3.0"/>
    private val tagLink = Regex("""/releases/tag/[vV]?([0-9][^"/?#<\s]*)"""")

    /**
     * Le versioni del feed più recenti di [currentVersion], dalla più alta; vuota se non ce ne sono o se il
     * testo non è un feed. L'ordine del feed non conta.
     */
    fun newerVersions(atom: String, currentVersion: String): List<String> =
        tagLink.findAll(atom).map { it.groupValues[1] }
            .filter { compare(it, currentVersion)?.let { diff -> diff > 0 } == true }
            .distinct()
            .sortedWith { a, b -> compare(b, a) ?: 0 }
            .toList()

    /**
     * Confronta due versioni `X.Y.Z` (anche con meno o più numeri); un suffisso (`1.0.0-beta`)
     * viene prima della stessa versione senza. `null` se una delle due non è una versione.
     */
    fun compare(a: String, b: String): Int? {
        val (coreA, suffixA) = split(a) ?: return null
        val (coreB, suffixB) = split(b) ?: return null
        for (i in 0 until maxOf(coreA.size, coreB.size)) {
            val diff = coreA.getOrElse(i) { 0 }.compareTo(coreB.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return when {
            suffixA == suffixB -> 0
            suffixA.isEmpty() -> 1
            suffixB.isEmpty() -> -1
            else -> suffixA.compareTo(suffixB)
        }
    }

    private fun split(version: String): Pair<List<Int>, String>? {
        val end = version.indexOfFirst { it == '-' || it == '+' }.let { if (it < 0) version.length else it }
        val numbers = version.substring(0, end).split('.').map { it.toIntOrNull() ?: return null }
        if (numbers.isEmpty() || numbers.any { it < 0 }) return null
        return numbers to version.substring(end).removePrefix("-")
    }
}
