package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.LineBreak
import com.boxowl.aroundtheworld.ExpeditionBackground
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import kotlinx.coroutines.launch
import kotlin.random.Random
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.expedition.passport.PassportSnapshot
import com.boxowl.aroundtheworld.expedition.passport.StampId
import java.time.format.DateTimeFormatter

@Composable
internal fun V2PassportPage(
    passport: PassportSnapshot,
    format: DateTimeFormatter,
    openMap: (StampId) -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val measurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.typography.titleLarge.copy(
        fontFamily = FontFamily.Serif, lineBreak = LineBreak.Heading,
    )
    val screen = LocalConfiguration.current
    val landscape = screen.screenWidthDp >= 520 && screen.screenHeightDp <= 480
    val wide = landscape && screen.screenWidthDp >= 600 && !largeText
    val singleColumnLandscape = landscape && !wide
    val spreads = remember { StampId.entries.chunked(2) }
    val pager = rememberPagerState(pageCount = { spreads.size })
    val scope = rememberCoroutineScope()
    val title: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Паспорт экспедиции", fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
                style = if (wide) nameStyle else MaterialTheme.typography.headlineMedium)
            Text("Получено штампов: ${passport.granted.size}\u00a0из\u00a0${StampId.entries.size}",
                color = ExpeditionGold, textAlign = TextAlign.Center)
        }
    }
    val controls: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier,
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val page = pager.currentPage
            TextButton(
                enabled = page > 0,
                onClick = { scope.launch { pager.animateScrollToPage(page - 1) } },
                modifier = Modifier.semantics { contentDescription = "Предыдущий разворот" },
            ) { Text("←", style = MaterialTheme.typography.titleLarge) }
            Text(
                "Разворот ${page + 1}\u00a0из\u00a0${spreads.size}",
                Modifier.weight(1f).semantics { heading() },
                textAlign = TextAlign.Center, color = ExpeditionGold,
            )
            TextButton(
                enabled = page < spreads.lastIndex,
                onClick = { scope.launch { pager.animateScrollToPage(page + 1) } },
                modifier = Modifier.semantics { contentDescription = "Следующий разворот" },
            ) { Text("→", style = MaterialTheme.typography.titleLarge) }
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            title(Modifier.weight(1f))
            controls(Modifier.weight(1f))
        }
    } else {
        title(Modifier.fillMaxWidth())
        controls(Modifier.fillMaxWidth())
    }
    HorizontalPager(
        state = pager, modifier = Modifier.fillMaxWidth(), pageSpacing = 16.dp,
        verticalAlignment = Alignment.Top,
    ) { page ->
        val cover = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF653D29)).padding(4.dp)
        val stamps = spreads[page]
        val leaf: @Composable (StampId, Modifier) -> Unit = { stamp, modifier ->
            val granted = stamp in passport.granted
            val name = stampName(stamp)
            val visibleName = name.replace("-", "-\u200B").replace(" · ", "\u00A0·\u00A0")
            val details: @Composable () -> Unit = {
                Text(visibleName, Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
                    style = nameStyle, textAlign = TextAlign.Center, color = paperInk)
                Text(
                    if (granted) passport.granted[stamp]?.let(format::format) ?: "дата неизвестна"
                    else "впереди",
                    color = if (granted) stampInk else paperInk,
                )
                TextButton(
                    onClick = { openMap(stamp) },
                    modifier = Modifier.semantics {
                        stateDescription = if (granted) "Штамп получен" else "Штамп впереди"
                    },
                ) {
                    Text(if (singleColumnLandscape) "На карте →" else "На карте: $visibleName",
                        Modifier.clearAndSetSemantics { text = AnnotatedString("На карте: $name") },
                        color = linkInk, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading))
                }
            }
            BoxWithConstraints(modifier.padding(if (landscape) 10.dp else 14.dp)) {
                // A long city name needs room beside the 80 dp seal and 12 dp gutter.
                val room = constraints.maxWidth - with(LocalDensity.current) { 92.dp.roundToPx() }
                // Keep both seals aligned when only one city needs a full line.
                val stack = (largeText && !landscape) || (if (wide) stamps else listOf(stamp)).any {
                    measurer.measure(stampName(it), style = nameStyle).size.width > room
                }
                if (stack) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        CitySeal(stamp, granted) { openMap(stamp) }
                        details()
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        CitySeal(stamp, granted) { openMap(stamp) }
                        Column(Modifier.weight(1f)) { details() }
                    }
                }
            }
        }
        if (wide && stamps.size == 2) {
            Box(cover) {
                // Both sheets run the full height of the taller stamp, even when a name wraps.
                Row(Modifier.matchParentSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight().paper(true))
                    PassportBinding(vertical = true)
                    Box(Modifier.weight(1f).fillMaxHeight().paper(false))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    stamps.forEach { leaf(it, Modifier.weight(1f)) }
                }
            }
        } else {
            Column(cover) {
                stamps.forEachIndexed { index, stamp ->
                    if (index > 0) PassportBinding(vertical = false)
                    leaf(stamp, Modifier.fillMaxWidth().paper(index == 0))
                }
            }
        }
    }
    Text("Штампы этой попытки сохраняются после корректировок шагов.",
        Modifier.fillMaxWidth(), color = ExpeditionMuted, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun PassportBinding(vertical: Boolean) {
    val strip = if (vertical) Modifier.fillMaxHeight().width(7.dp) else Modifier.fillMaxWidth().height(7.dp)
    Canvas(strip) {
        val length = if (vertical) size.height else size.width
        fun point(along: Float, across: Float = 0f) =
            if (vertical) Offset(center.x + across, along) else Offset(along, center.y + across)
        val margin = 12.dp.toPx()
        val span = length - 2 * margin
        if (span <= 0f) return@Canvas
        val stitches = (span / 12.dp.toPx()).toInt().coerceAtLeast(1)
        val pitch = span / stitches
        val leather = Color(0xFF341E14)
        val thread = Color(0xFFEAC791)
        drawLine(leather, point(0f), point(length), 2.dp.toPx())
        for (i in 0..stitches) {
            val along = margin + i * pitch
            drawCircle(leather, 1.65.dp.toPx(), point(along))
            if (i < stitches) {
                val start = point(along + pitch * 0.1f, 0.35.dp.toPx())
                val end = point(along + pitch * 0.9f, -0.35.dp.toPx())
                drawLine(thread, start, end, 1.1.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

private val paperInk = Color(0xFF423727)
private val stampInk = Color(0xFF963922)
private val linkInk = Color(0xFF164953)

private fun Modifier.paper(top: Boolean) = clip(RoundedCornerShape(8.dp)).drawWithCache {
    val shades = listOf(Color(0xFFFAEFD2), Color(0xFFF4E2BC), Color(0xFFD4B68C))
    val wash = Brush.verticalGradient(if (top) shades else shades.reversed())
    val grain = Random(if (top) 80 else 81)
    val fibers = List(280) { Offset(size.width * grain.nextFloat(), size.height * grain.nextFloat()) }
    val edge = 5.dp.toPx()
    onDrawBehind {
        drawRect(wash)
        fibers.forEach { drawLine(paperInk.copy(alpha = 0.06f), it, it + Offset(edge, 1f)) }
        drawRect(paperInk.copy(alpha = 0.3f), Offset(edge, edge),
            androidx.compose.ui.geometry.Size(size.width - 2 * edge, size.height - 2 * edge),
            style = Stroke(1.dp.toPx()))
    }
}

@Composable
internal fun JourneyTicket(heading: String, route: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 6.dp).paper(top = true).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(heading, Modifier.padding(horizontal = 16.dp), color = stampInk,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading))
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val inset = 13.dp.toPx()
            drawLine(paperInk.copy(alpha = 0.48f), Offset(inset, center.y),
                Offset(size.width - inset, center.y), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
            for (x in listOf(0f, size.width)) {
                drawCircle(ExpeditionBackground, 8.dp.toPx(), Offset(x, center.y))
            }
        }
        Text(route, Modifier.padding(horizontal = 16.dp), color = paperInk,
            fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading))
    }
}

@Composable
internal fun SealedChapter(stamp: StampId) {
    Column(
        Modifier.fillMaxWidth().paper(top = false).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                val flap = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(center.x, center.y + 8.dp.toPx())
                    lineTo(size.width, 0f)
                }
                drawPath(flap, paperInk.copy(alpha = 0.08f))
                drawPath(flap, paperInk.copy(alpha = 0.42f), style = Stroke(1.dp.toPx()))
                drawCircle(Color(0xFFF4E2BC), 26.dp.toPx())
            }
            CitySeal(stamp, granted = false, diameter = 50.dp)
        }
        Text("Запись главы", Modifier.semantics { heading() },
            fontFamily = FontFamily.Serif, color = paperInk, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge)
        Text("Запись пока закрыта.", color = paperInk, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun ChapterLeaf(stamp: StampId, date: String?, body: String) {
    Column(
        Modifier.fillMaxWidth().paper(top = true).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CitySeal(stamp, granted = true, diameter = 52.dp)
            Text("Запись главы", Modifier.weight(1f).semantics { heading() },
                fontFamily = FontFamily.Serif, color = stampInk, style = MaterialTheme.typography.titleLarge)
        }
        Text(body, fontFamily = FontFamily.Serif, color = paperInk, style = MaterialTheme.typography.bodyLarge)
        Text(
            date?.let { "Штамп получен · $it" } ?: "Штамп получен · дата неизвестна",
            color = stampInk, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CitySeal(stamp: StampId, granted: Boolean, diameter: Dp = 80.dp, onOpen: (() -> Unit)? = null) {
    val mark = remember(stamp) { PathParser().parsePathString(stamp.drawing()).toPath() }
    val ink = if (granted) stampInk else paperInk.copy(alpha = 0.62f)
    val rim = remember(granted) {
        if (granted) Stroke(3f) else Stroke(
            width = 1.8f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.2f, 4.1f)),
        )
    }
    val ornament = remember {
        PathParser().parsePathString(
            "M50 77L54 81L50 85L46 81Z M31 76Q37 78 44 81Q36 82 31 76Z " +
                "M69 76Q63 78 56 81Q64 82 69 76Z"
        ).toPath()
    }
    // The adjacent named button exposes the same action to accessibility services.
    val action = if (onOpen == null) Modifier else Modifier.clearAndSetSemantics {}.clickable(onClick = onOpen)
    Canvas(Modifier.size(diameter).then(action)) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            val center = Offset(50f, 50f)
            drawCircle(ink, 47f, center, style = rim)
            if (granted) {
                drawCircle(ink, 42f, center, style = Stroke(1.3f))
                drawPath(ornament, ink)
            }
            drawPath(mark, ink, style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// Original line drawings in a 100 × 100 stamp. London opens with a clock
// tower and closes with a flag so the two occurrences remain distinct.
private fun StampId.drawing(): String = when (this) {
    StampId.LONDON_START -> "M25 72H75 M39 72V37H61V72 M35 37L50 21L65 37Z M50 21V15 " +
        "M50 42A7 7 0 1 1 50 56A7 7 0 1 1 50 42 M50 45V49L46 47 M46 62V72 M54 62V72"
    StampId.SUEZ_FINISH -> "M19 61L39 30L58 61Z M39 30L46 61 M53 53L64 37L81 61H58 " +
        "M25 69Q31 65 37 69T49 69T61 69T73 69"
    StampId.BOMBAY_FINISH -> "M24 69H76 M29 69V41H71V69 M41 69V58Q50 42 59 58V69 " +
        "M34 41V35Q50 17 66 35V41 M50 27V21 M34 51V58 M66 51V58"
    StampId.CALCUTTA_FINISH -> "M19 62H81 M24 62L34 38L46 62L57 38L70 62 M34 38H57L81 62 " +
        "M34 38V70 M57 38V70 M24 70H73"
    StampId.HONG_KONG_FINISH -> "M21 57H79L69 69H32Z M49 57V21 M49 24Q65 33 70 50H49 " +
        "M42 30L26 50H42Z M50 34L60 35 M50 42L66 43"
    StampId.YOKOHAMA_FINISH -> "M22 30Q50 38 78 30 M26 39H74 M28 47H72 M36 39L33 71 " +
        "M64 39L67 71 M50 39V47 M26 71H41 M59 71H74"
    StampId.SAN_FRANCISCO_FINISH -> "M17 59H83 M33 29V71 M67 29V71 M18 51L33 32Q50 66 67 32L82 51 " +
        "M41 45V59 M50 49V59 M59 45V59 M25 71H75"
    StampId.NEW_YORK_FINISH -> "M23 70H77 M31 70V45H42V70 M42 45V32H57V70 M50 32V19 " +
        "M57 52H70V70 M48 40V45 M48 52V57 M36 52V57 M63 58V63"
    StampId.LONDON_FINISH -> "M34 72V24Q43 18 53 24T74 24V49Q64 55 53 49T34 49 " +
        "M24 72H56 M42 34L50 42L64 31"
}

private fun stampName(stamp: StampId): String = when (stamp) {
    StampId.LONDON_START -> "Лондон · старт"
    StampId.SUEZ_FINISH -> "Суэц"
    StampId.BOMBAY_FINISH -> "Бомбей"
    StampId.CALCUTTA_FINISH -> "Калькутта"
    StampId.HONG_KONG_FINISH -> "Гонконг"
    StampId.YOKOHAMA_FINISH -> "Иокогама"
    StampId.SAN_FRANCISCO_FINISH -> "Сан-Франциско"
    StampId.NEW_YORK_FINISH -> "Нью-Йорк"
    StampId.LONDON_FINISH -> "Лондон · финиш"
}
