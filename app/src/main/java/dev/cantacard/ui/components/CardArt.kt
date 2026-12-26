package dev.cantacard.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.RectF
import dev.cantacard.R
import dev.cantacard.image.CardImage
import dev.cantacard.image.Logo
import dev.cantacard.image.LogoFrame
import dev.cantacard.image.NameFit
import dev.cantacard.ui.contentColorOn
import dev.cantacard.ui.lighten

/** Rapporto larghezza/altezza di una carta di credito (ISO/IEC 7810 ID-1). */
const val CARD_RATIO = 1.586f

/** Sfondo "carta": colore pieno del negozio, piatto come l'intestazione (niente sfumature né riflessi). */
fun Modifier.cardSurface(color: Color, corner: Dp = 18.dp): Modifier = this
    .clip(RoundedCornerShape(corner))
    .background(color)

/** Tondo con l'iniziale, come un piccolo logo sulla carta. */
@Composable
fun InitialBadge(initial: String, background: Color, size: Dp, modifier: Modifier = Modifier) {
    val content = contentColorOn(background)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(content.copy(alpha = 0.18f)),
    ) {
        Text(
            text = initial,
            color = content,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.46f).sp,
        )
    }
}

/** Icona del negozio in un tondo bianco, al posto dell'iniziale. */
@Composable
fun IconBadge(image: CardImage, size: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White),
    ) {
        Image(
            bitmap = image.bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .padding(size * 0.14f)
                .fillMaxSize()
                .clip(RoundedCornerShape(size * 0.12f)),
        )
    }
}

/** Icona se l'immagine è un'icona, altrimenti l'iniziale. */
@Composable
fun StoreMark(initial: String, color: Color, image: CardImage?, size: Dp, modifier: Modifier = Modifier) {
    if (image != null && !image.isPhoto) IconBadge(image, size, modifier) else InitialBadge(initial, color, size, modifier)
}

/**
 * Disegno di una tessera (senza codice): usato nella lista e come anteprima nel modulo.
 * Con la foto della tessera la foto la riempie tutta; altrimenti la tessera fa da cornice colorata a
 * un riquadro bianco con il logo, grande quanto ci sta (o l'iniziale nel colore della tessera), e il
 * nome è sulla fascia in basso. Con [nameAsLogo] il nome è scritto grande nel riquadro, al posto del
 * logo, e la fascia non serve. L'eventuale avviso di scadenza sta nel riquadro, sotto il logo.
 * Le dimensioni seguono il modificatore; il testo segue [compact].
 */
@Composable
fun CardArt(
    name: String,
    initial: String,
    color: Color,
    favorite: Boolean,
    modifier: Modifier = Modifier,
    image: CardImage? = null,
    compact: Boolean = true,
    corner: Dp = 18.dp,
    /** Miniatura (cestino, "Riordina"...): cornice sottile, senza nome. */
    mini: Boolean = false,
    /** Tessera senza immagine (non solo ancora da leggere): il nome fa da logo. */
    nameAsLogo: Boolean = false,
    /** Avviso sotto il logo (es. scadenza), `null` se non serve. */
    badge: CardBadge? = null,
) {
    Box(modifier.cardSurface(color, corner)) {
        if (image != null && image.isPhoto) {
            Image(
                bitmap = image.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
            if (badge != null) {
                BadgePill(badge, Modifier.align(Alignment.BottomStart).padding(if (compact) 8.dp else 12.dp))
            }
            if (favorite) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (compact) 8.dp else 12.dp)
                        .size(if (compact) 28.dp else 34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                    )
                }
            }
            return@Box
        }
        val frame = if (mini) 3.dp else if (compact) 5.dp else 8.dp
        val bigName = name.takeIf { nameAsLogo && image == null && it.isNotBlank() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge
            // Due righe di nome solo se al logo resta abbastanza posto: non nelle tessere più basse
            // (schermi stretti, riga "Qui vicino"), con l'avviso o con il testo molto grande.
            val twoLines = with(LocalDensity.current) { style.lineHeight.toDp() * 2 } <= maxHeight * 0.42f
            val nameLines = if (badge == null && twoLines && !(compact && maxHeight < 95.dp)) 2 else 1
            Column(Modifier.fillMaxSize().padding(start = frame, end = frame, top = frame, bottom = if (bigName != null) frame else 0.dp)) {
                LogoPanel(
                    initial = initial,
                    color = color,
                    logo = image?.logo,
                    bigName = bigName,
                    favorite = favorite,
                    badge = badge,
                    compact = compact,
                    // Lato dell'icona nel tondo bianco usato prima della cornice.
                    formerSide = this@BoxWithConstraints.maxHeight * 0.36f,
                    padding = if (mini) 3.dp else if (compact) 8.dp else 14.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(corner - frame)),
                )
                if (bigName != null) {
                    // Il nome è già nel riquadro.
                } else if (name.isEmpty()) {
                    Spacer(Modifier.height(if (mini) 8.dp else 26.dp))
                } else {
                    Text(
                        text = name,
                        color = contentColorOn(color),
                        style = style,
                        textAlign = TextAlign.Center,
                        maxLines = nameLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = if (compact) 5.dp else 9.dp),
                    )
                }
            }
        }
    }
}

/**
 * Riquadro della tessera: logo sul bianco, oppure [bigName] (o l'iniziale, se manca) su una velatura
 * del colore della tessera.
 * Usato anche nelle righe della scelta del negozio.
 */
@Composable
internal fun LogoPanel(
    initial: String,
    color: Color,
    logo: Logo?,
    formerSide: Dp,
    padding: Dp,
    modifier: Modifier = Modifier,
    bigName: String? = null,
    favorite: Boolean = false,
    badge: CardBadge? = null,
    compact: Boolean = true,
) {
    // Colori chiari (es. giallo) non si leggono sul bianco: lì iniziale e stella sono scure.
    val ink = if (color.luminance() < 0.4f) color else Color(0xFF14201E)
    Box(modifier.background(if (logo != null) Color.White else color.lighten(0.88f))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (badge != null) padding / 2 else padding),
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // La stella è nell'angolo del riquadro: qui conta quanto entra nello spazio del logo.
                val star = ((if (favorite) (if (compact) 26.dp else 34.dp) else 0.dp) - padding).coerceAtLeast(0.dp)
                if (logo != null) {
                    val bitmap = remember(logo) { logo.bitmap.asImageBitmap() }
                    val (width, height) = with(LocalDensity.current) {
                        val (w, h) = LogoFrame.size(
                            width = bitmap.width,
                            height = bitmap.height,
                            sourceSide = logo.sourceSide,
                            boxWidth = (maxWidth - padding * 2).toPx(),
                            boxHeight = maxHeight.toPx(),
                            formerSide = formerSide.toPx(),
                            starWidth = star.toPx(),
                            starHeight = star.toPx(),
                        )
                        w.toDp() to h.toDp()
                    }
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier
                            .size(width, height)
                            .then(
                                if (logo.rounded) Modifier.clip(RoundedCornerShape(minOf(width, height) * 0.16f)) else Modifier,
                            ),
                    )
                } else if (bigName != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = padding)
                            .semantics { text = AnnotatedString(bigName) }
                            .drawBehind {
                                val box = RectF(0f, 0f, size.width, size.height)
                                drawIntoCanvas {
                                    NameFit.draw(it.nativeCanvas, bigName, box, ink.toArgb(), star.toPx(), star.toPx())
                                }
                            },
                    )
                } else if (initial.isNotEmpty()) {
                    // In sp ma misurata sullo spazio: è un disegno, non segue la dimensione del testo.
                    val size = with(LocalDensity.current) { (maxHeight * 0.9f).toSp() }
                    Text(
                        text = initial,
                        color = ink,
                        fontWeight = FontWeight.Black,
                        fontSize = size,
                        lineHeight = size,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (badge != null) {
                Spacer(Modifier.height(3.dp))
                BadgePill(badge)
            }
        }
        if (favorite) {
            Icon(
                painter = painterResource(R.drawable.ic_star),
                contentDescription = null,
                tint = ink,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (compact) 6.dp else 10.dp)
                    .size(if (compact) 18.dp else 22.dp),
            )
        }
    }
}

/** Avviso piccolo sulla tessera: [alert] rosso (scaduta), altrimenti giallo (scade presto). */
class CardBadge(val text: String, val alert: Boolean)

@Composable
private fun BadgePill(badge: CardBadge, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelSmall
    // Con il testo di Android molto grande cresce solo fin dove l'avviso sta intero nella tessera.
    val size = with(LocalDensity.current) { minOf(style.fontSize.toDp(), 12.dp).toSp() }
    Text(
        text = badge.text,
        color = if (badge.alert) Color.White else Color(0xFF3D2A00),
        style = style,
        fontSize = size,
        lineHeight = size * 1.45f,
        letterSpacing = size * 0.045f,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .background(if (badge.alert) Color(0xFFB3261E) else Color(0xFFFFC857))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
