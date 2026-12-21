package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.boxowl.aroundtheworld.expedition.credit.BOOK_METERS_PER_REAL_METER
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxowl.aroundtheworld.ExpeditionBackground
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.expedition.globe.RoutePosition
import com.boxowl.aroundtheworld.expedition.globe.V2GlobeMap
import com.boxowl.aroundtheworld.expedition.path.DistanceLighting
import com.boxowl.aroundtheworld.expedition.scene.JourneyBrowse
import com.boxowl.aroundtheworld.expedition.scene.SeamlessJourneyCanvas
import com.boxowl.aroundtheworld.expedition.scene.sceneDescriptionAt
import java.time.LocalTime

// Only shared geographical endpoints bind the art. Intermediate scenery is
// interpolated in canvas space and never creates stops or grants rewards.
private val panorama = listOf(
    SceneKind.LONDON, SceneKind.DOVER, SceneKind.CALAIS, SceneKind.PARIS,
    SceneKind.TURIN, SceneKind.BRINDISI, SceneKind.SUEZ,
).map { scene ->
    val km = if (scene == SceneKind.LONDON) 0.0 else RoutePosition.endKmOfNode(scene.stopId)
    km to JOURNEY_SCENES.indexOf(scene)
}

private fun panoramaPosition(km: Double): Float? {
    val end = panorama.indexOfFirst { it.first >= km }
    if (end < 0) return null
    if (end == 0) return 0f
    val (a, startIndex) = panorama[end - 1]
    val (b, endIndex) = panorama[end]
    return startIndex + (endIndex - startIndex) * ((km - a) / (b - a)).toFloat()
}

// Inverse of panoramaPosition on the same pair of shared endpoints.
// Only lighting uses the interpolated distance. At the confirmed endpoint
// keep the exact saved distance rather than round-tripping through Float.
private fun viewedRealKm(position: Float, target: Float, confirmedKm: Double): Double {
    if (position >= target) return confirmedKm
    val end = panorama.indexOfFirst { it.second >= position }
    if (end == 0) return 0.0
    if (end < 0) return confirmedKm
    val (a, startIndex) = panorama[end - 1]
    val (b, endIndex) = panorama[end]
    val fraction = (position.toDouble() - startIndex) / (endIndex - startIndex)
    return ((a + (b - a) * fraction) / BOOK_METERS_PER_REAL_METER).coerceIn(0.0, confirmedKm)
}

@Composable
internal fun V2PathHeader(
    bookMeters: Long,
    realKm: Double,
    day: Long,
    steps: Long?,
    onShowWeek: (() -> Unit)?,
    onSelectStop: (String) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val largeText = fontScale >= 1.5f
    val screen = LocalConfiguration.current
    val position = panoramaPosition(bookMeters / 1000.0)
    val compactLandscape = position != null && screen.screenWidthDp in 520..599 &&
        screen.screenHeightDp <= 480
    val alongside = compactLandscape || (screen.screenWidthDp >= 600 && screen.screenHeightDp <= 480)
    val narrow = screen.screenWidthDp < 360 || alongside
    val compact = narrow || fontScale > 1.2f
    val globeTitle: @Composable () -> Unit = {
        Text("Путь вокруг света", fontFamily = FontFamily.Serif,
            fontSize = if (alongside && largeText) 17.sp else 21.sp,
            textAlign = TextAlign.Center)
    }
    val artwork: @Composable () -> Unit = {
        if (position != null) {
            val fraction = if (largeText) 0.38f else 0.48f
            val screenHeight = screen.screenHeightDp.dp
            // Leave room for both distance rows, the week link and navigation on short phones.
            val preferred = screenHeight * fraction
            val height = when {
                alongside -> (screenHeight - 132.dp).coerceIn(180.dp, 220.dp)
                !narrow && !largeText && screen.screenWidthDp < screen.screenHeightDp ->
                    preferred.coerceAtMost(screenHeight - 354.dp).coerceIn(220.dp, 540.dp)
                else -> preferred.coerceIn(220.dp, 540.dp)
            }
            SeamlessJourneyCanvas(
                targetPosition = position,
                description = sceneDescriptionAt(position),
                time = LocalTime.NOON,
                browseEnabled = position > JourneyBrowse.BROWSE_EPSILON,
                showPassepartout = true,
                darknessAtPosition = { viewed ->
                    DistanceLighting.darknessAtRealKm(viewedRealKm(viewed, position, realKm)).toFloat()
                },
                // Keep water reflections from drawing over the day and step label.
                modifier = Modifier.fillMaxWidth().height(height).clipToBounds(),
            ) { browsedLandmark, returnToPresent ->
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.68f),
                    0.2f to Color.Black.copy(alpha = 0.5f), 0.36f to Color.Transparent,
                    0.81f to Color.Transparent, 1f to ExpeditionBackground,
                )))
                if (alongside) {
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                        0.82f to Color.Transparent, 1f to ExpeditionBackground,
                    )))
                }
                if (browsedLandmark != null) {
                    val panel = Modifier.align(Alignment.TopCenter).padding(6.dp)
                        .background(ExpeditionBackground.copy(alpha = 0.9f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp)
                    val compactHistory = largeText
                    if (compactHistory) {
                        Text(
                            "Ранее · $browsedLandmark", panel.padding(vertical = 2.dp),
                            color = Color.White, fontFamily = FontFamily.Serif,
                            fontSize = 13.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
                        )
                    } else {
                        Column(panel.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Просмотр пройденного", color = ExpeditionMuted, fontSize = 12.sp,
                                lineHeight = 16.sp, textAlign = TextAlign.Center)
                            Text(browsedLandmark, color = Color.White, fontFamily = FontFamily.Serif,
                                fontSize = 19.sp, lineHeight = 21.sp,
                                textAlign = TextAlign.Center)
                        }
                    }
                    TextButton(
                        onClick = returnToPresent,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        if (compactHistory) {
                            Text("Вернуться", Modifier.clearAndSetSemantics {
                                contentDescription = "К текущей позиции"
                            }, textAlign = TextAlign.Center)
                        } else {
                            Text("К текущей позиции", textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    Column(
                        Modifier.align(Alignment.TopCenter).padding(horizontal = 14.dp)
                            .padding(top = if (largeText || alongside) 6.dp else 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val titleSize = when {
                            compactLandscape && largeText -> 14.sp
                            narrow && largeText -> 17.sp
                            else -> 21.sp
                        }
                        val contrast = LocalTextStyle.current.copy(
                            shadow = Shadow(color = Color.Black, blurRadius = 6f),
                        )
                        Text(
                            "Путь вокруг света", fontFamily = FontFamily.Serif, fontSize = titleSize,
                            lineHeight = titleSize * 1.2f, textAlign = TextAlign.Center,
                            color = Color.White, style = contrast,
                        )
                        // This names the artwork, independently of passport stamps and route credit.
                        if (fontScale <= 1.2f) {
                            Text(
                                JOURNEY_SCENES[position.toInt()].label,
                                fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                                color = Color(0xFFFFE3A4),
                                style = contrast,
                            )
                        }
                    }
                    if (!largeText && position > JourneyBrowse.BROWSE_EPSILON) {
                        Text(
                            if (compact) "Смахните вправо" else "Смахните вправо, чтобы оглянуться",
                            Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp).padding(bottom = 6.dp),
                            color = ExpeditionMuted, fontSize = 12.sp,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            if (!alongside) globeTitle()
            // Constrain the globe and its touch targets together.
            Box(if (alongside) Modifier.fillMaxWidth().height(220.dp) else Modifier) {
                V2GlobeMap(bookMeters, false, onSelectStop)
            }
        }
    }
    val counter: @Composable () -> Unit = {
        val label = if (compact) "День $day • Шаги сегодня" else "ДЕНЬ $day    ·    ШАГИ СЕГОДНЯ"
        Text(label, Modifier.padding(horizontal = 14.dp), color = ExpeditionMuted, fontSize = 12.sp,
            lineHeight = 16.sp, style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            letterSpacing = if (compact) 0.sp else 2.sp, textAlign = TextAlign.Center)
        val counterSize = when {
            steps == null -> 30.sp
            alongside -> if (largeText) 32.sp else 40.sp
            largeText -> 42.sp
            else -> 54.sp
        }
        Text(steps?.let(::formatJourneySteps) ?: "Нет данных", color = ExpeditionGold,
            fontFamily = FontFamily.Serif, fontSize = counterSize, lineHeight = counterSize * 1.15f,
            textAlign = TextAlign.Center)
        if (onShowWeek != null) {
            val inset = if (alongside) Modifier else Modifier.padding(
                start = 20.dp, end = 20.dp, bottom = if (largeText) 10.dp else 5.dp,
            )
            TextButton(onClick = onShowWeek, modifier = inset) {
                Text("Шаги за неделю ↓", color = ExpeditionGold, textAlign = TextAlign.Center)
            }
        }
    }
    if (alongside) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val artShare = if (compactLandscape && largeText) 0.5f else 0.58f
            Box(Modifier.weight(artShare)) { artwork() }
            Column(Modifier.weight(1f - artShare), horizontalAlignment = Alignment.CenterHorizontally) {
                if (position == null) globeTitle()
                counter()
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            artwork()
            counter()
        }
    }
}
