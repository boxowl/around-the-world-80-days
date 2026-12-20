package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxowl.aroundtheworld.ExpeditionBackground
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.expedition.globe.RoutePosition
import com.boxowl.aroundtheworld.expedition.globe.V2GlobeMap
import com.boxowl.aroundtheworld.expedition.path.DistanceLighting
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

@Composable
internal fun V2PathHeader(
    bookMeters: Long,
    realKm: Double,
    day: Long,
    steps: Long?,
    onSelectStop: (String) -> Unit,
) {
    val position = panoramaPosition(bookMeters / 1000.0)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (position != null) {
            val height = (LocalConfiguration.current.screenHeightDp.dp * 0.48f).coerceIn(220.dp, 540.dp)
            Box(Modifier.fillMaxWidth().height(height)) {
                SeamlessJourneyCanvas(
                    targetPosition = position,
                    description = sceneDescriptionAt(position),
                    time = LocalTime.NOON,
                    distanceDarkness = DistanceLighting.darknessAtRealKm(realKm).toFloat(),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.62f), 0.24f to Color.Transparent,
                    0.81f to Color.Transparent, 1f to ExpeditionBackground,
                )))
                Text("Путь вокруг света", Modifier.align(Alignment.TopCenter).padding(14.dp),
                    fontFamily = FontFamily.Serif, fontSize = 21.sp, color = Color.White)
            }
        } else {
            Text("Путь вокруг света", fontFamily = FontFamily.Serif, fontSize = 21.sp)
            V2GlobeMap(bookMeters, false, onSelectStop)
        }
        Text("ДЕНЬ $day    ·    ШАГИ СЕГОДНЯ", color = ExpeditionMuted, fontSize = 12.sp,
            letterSpacing = 2.sp, textAlign = TextAlign.Center)
        Text(steps?.let(::formatJourneySteps) ?: "Нет данных", color = ExpeditionGold,
            fontFamily = FontFamily.Serif, fontSize = if (steps == null) 32.sp else 54.sp,
            textAlign = TextAlign.Center)
    }
}
