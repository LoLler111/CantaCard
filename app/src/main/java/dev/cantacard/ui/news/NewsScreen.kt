package dev.cantacard.ui.news

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.cantacard.R
import dev.cantacard.data.Card
import dev.cantacard.news.NewsEntry
import dev.cantacard.ui.Brand
import dev.cantacard.ui.edit.formatDate
import dev.cantacard.ui.edit.sectionColor
import dev.cantacard.ui.settings.SettingsHeader

/** Pallino corallo: c'è qualcosa di nuovo da leggere. */
@Composable
fun NewsDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(9.dp)
            .background(Brand.Coral, CircleShape),
    )
}

/** Etichetta corallo chiaro ("Nuovo", "Nuova") accanto a una funzione o a una versione. */
@Composable
fun NewBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF9A3412),
        modifier = Modifier
            .background(Color(0xFFFFE3DA), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** Pagina "Novità": le versioni dalla più recente, ognuna in un riquadro come nelle impostazioni. */
@Composable
fun NewsScreen(entries: List<NewsEntry>, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SettingsHeader(stringResource(R.string.news_title), onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.versionCode }) { index, entry ->
                EntryCard(entry, latest = index == 0)
            }
        }
    }
}

@Composable
private fun EntryCard(entry: NewsEntry, latest: Boolean) {
    Surface(color = sectionColor(), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.news_version, entry.versionName),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (latest) NewBadge(stringResource(R.string.news_latest))
            }
            Card.parseDate(entry.date)?.let { date ->
                Text(
                    formatDate(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            for (item in stringArrayResource(entry.items)) {
                Row(Modifier.padding(top = 6.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(10.dp))
                    Text(styled(item), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** "Titolo: descrizione" con il titolo in grassetto. */
private fun styled(item: String): AnnotatedString {
    val colon = item.indexOf(": ")
    if (colon !in 1..48) return AnnotatedString(item)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(item.substring(0, colon)) }
        append(item.substring(colon))
    }
}
