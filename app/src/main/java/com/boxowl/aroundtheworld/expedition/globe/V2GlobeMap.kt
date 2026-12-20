package com.boxowl.aroundtheworld.expedition.globe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.boxowl.aroundtheworld.expedition.path.DistanceLighting
import com.boxowl.aroundtheworld.expedition.credit.BOOK_METERS_PER_REAL_METER
import com.boxowl.aroundtheworld.expedition.route.RouteDatasetV1
import com.boxowl.aroundtheworld.expedition.route.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.random.Random

private val deepSea = Color(0xFF0A2033)
private val sea = Color(0xFF285267)
private val land = Color(0xFF98784F)
private val coast = Color(0xFFEAC98D)
private val ink = Color(0xFF081523)
private val hero = Color(0xFFE65439)

// Normalized points stay fixed while the globe turns underneath the viewer.
private val skyPoints = Random(1880).let { random ->
    List(144) { Offset(random.nextFloat(), random.nextFloat()) }
}

private fun DrawScope.navigationSky(origin: Offset, radius: Float) {
    if (radius <= 0f) return
    val rim = radius * 1.12f
    // Bound the halo to the map so it cannot tint adjacent labels.
    drawRect(
        Brush.radialGradient(
            0.80f to sea.copy(alpha = 0.46f), 1f to sea.copy(alpha = 0f),
            center = origin, radius = size.minDimension / 2f,
        ),
    )
    val margin = rim + 6.dp.toPx()
    skyPoints.forEachIndexed { index, point ->
        val at = Offset(point.x * size.width, point.y * size.height)
        if ((at - origin).getDistanceSquared() > margin * margin) {
            val bright = index % 5 == 0
            drawCircle(if (bright) coast else ExpeditionText,
                radius = (if (bright) 0.95.dp else 0.65.dp).toPx(), center = at,
                alpha = if (bright) 0.78f else 0.42f)
        }
    }
    fun glint(dx: Float, dy: Float) {
        val at = origin + Offset(dx * rim, dy * rim)
        val ray = 5.dp.toPx()
        val vertical = Offset(0f, ray)
        val horizontal = Offset(ray * 0.72f, 0f)
        drawCircle(coast, ray * 1.55f, at, alpha = 0.08f)
        drawLine(coast, at - vertical, at + vertical, 1.dp.toPx(), StrokeCap.Round)
        drawLine(coast, at - horizontal, at + horizontal, 1.dp.toPx(), StrokeCap.Round)
        drawCircle(ExpeditionText, 1.4.dp.toPx(), at)
    }
    glint(-0.88f, -0.75f)
    glint(0.82f, 0.84f)
}

private sealed interface CoastState {
    data object Loading : CoastState
    data class Ready(val rings: List<CoastlineData.Ring>) : CoastState
    data object Error : CoastState
}

/** The user map derives its position exclusively from persisted v2 totals. */
@Composable
fun V2GlobeMap(displayBookMeters: Long, browsingPast: Boolean, onSelectStop: (String) -> Unit) {
    val context = LocalContext.current
    val coastState = produceState<CoastState>(CoastState.Loading, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("ne_land.bin").use(CoastlineData::decode) }
                .fold({ CoastState.Ready(it) }, { CoastState.Error })
        }
    }.value
    val rings = (coastState as? CoastState.Ready)?.rings
    when {
        coastState == CoastState.Error -> Text("Карта берегов недоступна. Список остановок доступен ниже.")
        rings == null -> Text("Загружаем карту…")
        else -> {
            val bookKm = displayBookMeters / 1000.0
            val displayRealKm = displayBookMeters.toDouble() / BOOK_METERS_PER_REAL_METER / 1000.0
            val darkness = DistanceLighting.darknessAtRealKm(displayRealKm)
            val route = remember(displayBookMeters) { RoutePosition.buildSceneRoute(bookKm) }
            val (lat, lon) = remember(route) { vecToLatLon(route.heroPos) }
            val stops = remember {
                GlobeStopCardsV1.cards.map { card ->
                    val node = RouteDatasetV1.node(card.nodeId)
                    GlobeStop(card.nameRu, node.lat, node.lon)
                }
            }
            val scene = remember(rings, route, stops) { GlobeScene(rings, route, stops) }
            BoxWithConstraints(Modifier.fillMaxWidth().height(320.dp)) {
                val width = constraints.maxWidth.toFloat()
                val height = constraints.maxHeight.toFloat()
                val layout = remember(scene, width, height, lat, lon) {
                    scene.layout(width, height, lat, lon, 1.0f)
                }
                val chapterTargets = remember(layout, lat, lon) {
                    V2ChapterMarkerHitTest.targets(layout.center, layout.radius, lat, lon)
                }
                Canvas(Modifier.fillMaxWidth().height(320.dp).pointerInput(chapterTargets, onSelectStop) {
                    val touchRadius = 24.dp.toPx()
                    detectTapGestures { tap ->
                        V2ChapterMarkerHitTest.hit(chapterTargets, tap, touchRadius)?.let(onSelectStop)
                    }
                }.semantics {
                    contentDescription = if (browsingPast)
                        "Глобус: просмотр прошлого ${String.format(Locale.US, "%.3f", bookKm)} книжных километров; положение героя на маршруте"
                    else "Глобус: подтверждено ${String.format(Locale.US, "%.3f", bookKm)} книжных километров; положение героя на маршруте"
                }) {
                    val c = layout.center
                    val r = layout.radius
                    navigationSky(c, r)
                    // The brass scale sits outside the projected globe. All route
                    // and touch geometry stays in the original coordinate space.
                    drawCircle(ExpeditionGold.copy(alpha = 0.6f), r * 1.12f, c,
                        style = Stroke(width = 0.8.dp.toPx()))
                    repeat(72) { tick ->
                        rotate(tick * 5f, pivot = c) {
                            val major = tick % 6 == 0
                            drawLine(
                                ExpeditionGold.copy(alpha = if (major) 1f else 0.55f),
                                Offset(c.x, c.y - r * 1.11f),
                                Offset(c.x, c.y - r * if (major) 1.035f else 1.075f),
                                strokeWidth = if (major) 1.6.dp.toPx() else 0.8.dp.toPx(),
                            )
                        }
                    }
                    drawCircle(Brush.radialGradient(listOf(sea, deepSea), c, r), r, c)
                    drawPath(layout.graticule, coast.copy(alpha = 0.24f),
                        style = Stroke(width = 0.7.dp.toPx()))
                    drawPath(layout.land, land)
                    drawPath(layout.coast, coast, style = Stroke(width = 0.8.dp.toPx()))
                    drawCircle(Brush.radialGradient(
                        0f to Color.Transparent, 0.7f to Color.Transparent, 1f to ink.copy(alpha = 0.55f),
                        center = c, radius = r,
                    ), r, c)
                    drawCircle(Color(0xFF071830).copy(alpha = (darkness * 0.65).toFloat()), r, c)
                    drawCircle(coast, r, c, style = Stroke(width = 1.dp.toPx()))
                    val dashes = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                    drawPath(layout.futureRoute, ink, style = Stroke(width = 3.5.dp.toPx(),
                        cap = StrokeCap.Round, pathEffect = dashes))
                    drawPath(layout.futureRoute, ExpeditionText, style = Stroke(width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round, pathEffect = dashes))
                    // Paint the outline first so adjacent round caps do not cut
                    // dark gaps into the coloured route at every waypoint.
                    layout.pastRoute.forEach { (from, to, _) ->
                        drawLine(ink, from, to, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    layout.pastRoute.forEach { (from, to, mode) ->
                        drawLine(transportColor(mode), from, to, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    }
                    chapterTargets.forEach { target ->
                        drawCircle(if (bookKm >= target.reachedBookKm) ExpeditionGold else ExpeditionText,
                            radius = 4.dp.toPx(), center = target.center)
                        drawCircle(ink, radius = 4.dp.toPx(), center = target.center,
                            style = Stroke(width = 1.dp.toPx()))
                    }
                    layout.hero?.let { point ->
                        drawCircle(ink, radius = 9.dp.toPx(), center = point)
                        drawCircle(ExpeditionText, radius = 7.dp.toPx(), center = point)
                        drawCircle(hero, radius = 5.dp.toPx(), center = point)
                    }
                }
            }
        }
    }
}

private fun transportColor(mode: Transport): Color = when (mode) {
    Transport.TRAIN -> Color(0xFFD9822B)
    Transport.SHIP -> Color(0xFF3E6FA8)
    Transport.FERRY -> Color(0xFFB0A26A)
    Transport.WATERWAY -> Color(0xFF3AA6B9)
    Transport.ELEPHANT -> Color(0xFF8B5A2B)
    Transport.SLEDGE -> Color(0xFF7D5BA6)
}


@Composable
internal fun GlobeLegend(browsingPast: Boolean) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth().semantics {
            stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто"
        },
    ) {
        Text(if (expanded) "Скрыть обозначения" else "Обозначения на карте")
    }
    if (!expanded) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendLine(if (browsingPast) "Позиция в прошлом" else "Текущая позиция") {
            drawCircle(ExpeditionText, 7.dp.toPx())
            drawCircle(hero, 5.dp.toPx())
        }
        LegendLine("Остановки до выбранной позиции") { drawCircle(ExpeditionGold, 4.dp.toPx()) }
        LegendLine("Остановки впереди") { drawCircle(ExpeditionText, 4.dp.toPx()) }
        LegendLine("Пунктир — путь впереди") {
            drawLine(ExpeditionText, Offset(0f, center.y), Offset(size.width, center.y),
                strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))
        }
        Text("Сплошная линия до выбранной позиции", color = ExpeditionGold,
            style = MaterialTheme.typography.titleSmall)
        val columns = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2
        Transport.entries.chunked(columns).forEach { modes ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEach { mode ->
                    LegendLine(V2CurrentTransport.transportName(mode), Modifier.weight(1f)) {
                        drawLine(transportColor(mode), Offset(0f, center.y), Offset(size.width, center.y),
                            strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendLine(label: String, modifier: Modifier = Modifier, symbol: DrawScope.() -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(28.dp, 18.dp), onDraw = symbol)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
