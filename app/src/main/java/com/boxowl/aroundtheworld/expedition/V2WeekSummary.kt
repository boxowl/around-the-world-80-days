package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.ExpeditionSurface
import com.boxowl.aroundtheworld.ExpeditionSurfaceRaised
import com.boxowl.aroundtheworld.ExpeditionText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Decorative header only. Its silhouette never encodes, or overlaps, the bars.
private fun DrawScope.weekRidge() {
    val w = size.width
    val h = minOf(size.height, 94.dp.toPx())
    if (w <= 0f || h <= 0f) return
    inset(left = 0f, top = 0f, right = 0f, bottom = size.height - h) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF101D32), Color(0xFF465879))))
        stars(0.82f)
        val moon = Offset(w * 0.84f, h * 0.28f)
        drawCircle(Color(0xFFFFEABD), h * 0.16f, moon, alpha = 0.10f)
        drawCircle(Color(0xFFFFEABD), h * 0.082f, moon)
        val peaks = Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.46f, h * 0.8f)
            lineTo(w * 0.61f, h * 0.49f)
            lineTo(w * 0.65f, h * 0.56f)
            lineTo(w * 0.71f, h * 0.32f)
            lineTo(w * 0.84f, h * 0.7f)
            lineTo(w * 0.95f, h * 0.44f)
            lineTo(w, h * 0.54f)
            lineTo(w, h)
            close()
        }
        drawPath(peaks, Color(0xFF192A3F))
        val moonlight = Path().apply {
            moveTo(w * 0.71f, h * 0.32f)
            lineTo(w * 0.84f, h * 0.7f)
            lineTo(w * 0.745f, h * 0.51f)
            lineTo(w * 0.752f, h * 0.56f)
            close()
            moveTo(w * 0.95f, h * 0.44f)
            lineTo(w * 0.91f, h * 0.62f)
            lineTo(w * 0.91f, h * 0.58f)
            lineTo(w * 0.84f, h * 0.7f)
            close()
        }
        drawPath(moonlight, Color(0xFF748CA6))
        val firs = Path().apply {
            for ((x, height) in listOf(0.875f to 0.16f, 0.91f to 0.27f, 0.94f to 0.21f, 0.975f to 0.34f)) {
                val foot = Offset(w * x, h * 0.72f)
                for (tier in 0..2) {
                    val y = foot.y - h * height * (1f - tier * 0.25f)
                    val halfWidth = minOf(w * 0.024f, h * height * (0.13f + tier * 0.04f))
                    moveTo(foot.x, y)
                    lineTo(foot.x - halfWidth, y + h * height * 0.5f)
                    lineTo(foot.x + halfWidth, y + h * height * 0.5f)
                    close()
                }
            }
        }
        drawPath(firs, ExpeditionSurface)
        val ridge = Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.5f, h * 0.6f)
            quadraticTo(w * 0.7f, h, w, h * 0.58f)
            lineTo(w, h)
            close()
        }
        drawPath(ridge, ExpeditionSurface)
        drawRect(Brush.horizontalGradient(
            0.38f to ExpeditionSurface, 0.81f to ExpeditionSurface.copy(alpha = 0f),
        ))
        drawRect(Brush.verticalGradient(
            0.78f to ExpeditionSurface.copy(alpha = 0f), 1f to ExpeditionSurface,
        ))
    }
}

@Composable
internal fun WeeklySteps(
    expeditionId: Long,
    startDate: LocalDate,
    today: LocalDate,
    stepsByDay: Map<LocalDate, Long>,
) {
    val week = try {
        ActivityWeek.from(startDate, today, stepsByDay)
    } catch (_: ArithmeticException) {
        null
    }
    if (week == null) {
        Text("Не удалось показать сумму шагов за неделю")
        return
    }
    if (week.windowDays == 0) return
    val largeText = LocalDensity.current.fontScale >= 1.5f
    var expanded by rememberSaveable(expeditionId) { mutableStateOf(false) }
    // Restoring an expanded week must not move the reader away from the panorama.
    var revealDays by remember(expeditionId) { mutableStateOf(false) }
    var revealSummary by remember(expeditionId) { mutableStateOf(false) }
    val summaryTarget = remember { BringIntoViewRequester() }
    val daysTarget = remember { BringIntoViewRequester() }
    val focusedTarget = remember { BringIntoViewRequester() }
    // A row at the viewport edge may show only its date. Scroll on a tap,
    // never when restoring the selection after a configuration change.
    var revealRow by remember(expeditionId, week.firstDay, today) { mutableStateOf<LocalDate?>(null) }
    val date = remember { DateTimeFormatter.ofPattern("dd.MM") }
    val weekday = remember { DateTimeFormatter.ofPattern("EE", Locale.forLanguageTag("ru")) }
    val dayLabel = remember { DateTimeFormatter.ofPattern("EE, dd.MM", Locale.forLanguageTag("ru")) }
    val range = if (week.windowDays == 1) date.format(today)
        else "${date.format(week.firstDay)} – ${date.format(today)}"
    val days = List(week.windowDays) { week.firstDay.plusDays(it.toLong()) }
    val peak = (days.mapNotNull { stepsByDay[it] }.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val screen = LocalConfiguration.current
    val landscape = screen.screenWidthDp >= 520 && screen.screenHeightDp <= 480
    val alongside = landscape && !largeText && !expanded && week.knownDays > 0
    val splitSummary = landscape && largeText
    val weekHeading: @Composable () -> Unit = {
        // Reserve the right edge for the moon even when the heading wraps.
        val headerWidth = Modifier.fillMaxWidth(0.8f)
        Text("Шаги за неделю", headerWidth.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, color = ExpeditionGold, fontFamily = FontFamily.Serif)
        Text(range, headerWidth, color = ExpeditionMuted)
    }
    // Scope restoration to this expedition and window, independently of the visible layout.
    var focused by key(expeditionId, week.firstDay, today) {
        rememberSaveable { mutableStateOf<LocalDate?>(null) }
    }
    fun toggleDay(day: LocalDate) {
        focused = if (focused == day) null else day
    }
    val caption: @Composable () -> Unit = {
        val detail = focused?.let { day ->
            val value = stepsByDay[day]?.let(::formatJourneySteps) ?: "нет данных"
            "Шаги за ${date.format(day)} — $value"
        }
        Text(
            detail ?: if (week.knownDays < week.windowDays) "Выберите день. Прочерк — нет данных."
                else "Выберите день на графике",
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = if (detail == null) ExpeditionMuted else ExpeditionGold,
        )
    }
    val chart: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            days.forEach { day ->
                val count = stepsByDay[day]
                val isToday = day == today
                val spokenDate = if (isToday) "Сегодня, ${dayLabel.format(day)}" else dayLabel.format(day)
                val isFocused = focused == day
                val value = count?.let(::formatJourneySteps) ?: "нет данных"
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .then(
                            if (isFocused) Modifier.background(ExpeditionSurfaceRaised)
                                .border(1.dp, ExpeditionGold, RoundedCornerShape(12.dp))
                            else Modifier
                        )
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (isFocused) "Снять выделение" else "Показать шаги за день",
                        ) { toggleDay(day) }
                        .clearAndSetSemantics {
                            contentDescription = "$spokenDate — $value"
                            selected = isFocused
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.BottomCenter) {
                        if (count == null || count == 0L) {
                            Text(if (count == null) "—" else "0", color = ExpeditionMuted)
                        } else {
                            val height = 4.dp + 48.dp * (count.toFloat() / peak.toFloat())
                            Box(Modifier.width(12.dp).height(height).background(
                                Brush.verticalGradient(listOf(Color(0xFFFFE3A4), ExpeditionGold)),
                                CircleShape,
                            ))
                        }
                    }
                    Text(
                        weekday.format(day), style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) ExpeditionGold else ExpeditionMuted,
                    )
                    Box(
                        Modifier.size(28.dp).then(
                            if (isToday) Modifier.background(ExpeditionGold, CircleShape) else Modifier
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day.dayOfMonth.toString(), fontSize = 12.sp, lineHeight = 16.sp,
                            color = if (isToday) ExpeditionSurface else ExpeditionText,
                        )
                    }
                }
            }
        }
        if (alongside) caption()
    }
    val toggle: @Composable () -> Unit = {
        TextButton(onClick = {
            expanded = !expanded
            revealDays = expanded
            revealSummary = !expanded
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Скрыть разбивку по дням" else "Показать шаги по дням",
                textAlign = TextAlign.Center)
        }
    }
    val sideBySide = alongside || splitSummary
    val backdrop = if (sideBySide) Modifier else Modifier.drawBehind { weekRidge() }.padding(16.dp)
    LaunchedEffect(revealSummary) {
        if (revealSummary) {
            try {
                summaryTarget.bringIntoView()
            } finally {
                revealSummary = false
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(summaryTarget).background(ExpeditionSurface).then(backdrop),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (sideBySide) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).align(Alignment.Top).drawBehind {
                    weekRidge()
                    drawRect(Brush.horizontalGradient(
                        0.88f to ExpeditionSurface.copy(alpha = 0f), 1f to ExpeditionSurface,
                    ))
                }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    weekHeading()
                    if (alongside) WeekTotal(week)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (alongside) {
                        chart()
                        toggle()
                    } else {
                        WeekTotal(week, compact = true)
                    }
                }
            }
        } else {
            weekHeading()
            WeekTotal(week)
        }
        if (largeText || expanded) {
            Column(
                Modifier.fillMaxWidth().bringIntoViewRequester(daysTarget)
                    .then(if (splitSummary) Modifier.padding(16.dp) else Modifier),
            ) {
                days.asReversed().forEach { day ->
                    val label = if (day == today) "Сегодня, ${date.format(day)}" else dayLabel.format(day)
                    DayLine(
                        label, stepsByDay[day], peak, largeText, day == today,
                        focusedTarget = focusedTarget.takeIf { day == focused },
                        onToggle = {
                            toggleDay(day)
                            revealRow = focused
                        },
                    )
                }
                if (!largeText) toggle()
            }
            LaunchedEffect(revealRow) {
                val requested = revealRow ?: return@LaunchedEffect
                try {
                    if (focused == requested) focusedTarget.bringIntoView()
                } finally {
                    if (revealRow == requested) revealRow = null
                }
            }
            LaunchedEffect(revealDays) {
                if (revealDays) {
                    try {
                        daysTarget.bringIntoView()
                        // The oldest day can fall below the fold on a short screen.
                        if (focused != null) focusedTarget.bringIntoView()
                    } finally {
                        revealDays = false
                    }
                }
            }
        } else if (!alongside) {
            if (week.knownDays > 0) {
                // In portrait the bottom of the chart can sit just below the viewport after rotation.
                caption()
                chart()
            }
            toggle()
        }
    }
}

@Composable
private fun WeekTotal(week: ActivityWeek, compact: Boolean = false) {
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (week.knownSteps == null) {
            Text("Пока нет данных о шагах", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium)
        } else {
            Text(if (compact) "Учтено шагов" else "Всего по доступным данным", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium)
            Text(formatJourneySteps(week.knownSteps), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineLarge,
                color = ExpeditionGold, fontFamily = FontFamily.Serif)
        }
        Text("Дней с данными: ${week.knownDays}\u00A0из\u00A0${week.windowDays}",
            textAlign = TextAlign.Center, color = ExpeditionMuted,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DayLine(
    label: String,
    count: Long?,
    peak: Long,
    largeText: Boolean,
    isToday: Boolean,
    focusedTarget: BringIntoViewRequester?,
    onToggle: () -> Unit,
) {
    val isFocused = focusedTarget != null
    val labelColor = if (isToday) ExpeditionGold else ExpeditionMuted
    val value = count?.let(::formatJourneySteps) ?: "нет данных"
    Column(
        Modifier.fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = if (isFocused) "Снять выделение" else "Выделить день",
                onClick = onToggle,
            )
            .semantics { selected = isFocused }
            .then(if (focusedTarget != null) Modifier.bringIntoViewRequester(focusedTarget) else Modifier)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .drawBehind {
                // Paint into the gutters so all bars retain the same scale.
                if (isFocused) inset(horizontal = -6.dp.toPx(), vertical = -3.dp.toPx()) {
                    val radius = CornerRadius(8.dp.toPx())
                    drawRoundRect(ExpeditionSurfaceRaised, cornerRadius = radius)
                    drawRoundRect(ExpeditionGold, cornerRadius = radius, style = Stroke(1.dp.toPx()))
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        if (largeText) {
            Text(label, color = labelColor)
            Text(value, color = if (count == null) ExpeditionMuted else ExpeditionText)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = labelColor)
                Text(value, Modifier.weight(1f), textAlign = TextAlign.End,
                    color = if (count == null) ExpeditionMuted else ExpeditionText)
            }
        }
        val track = if (isFocused) ExpeditionSurface else ExpeditionSurfaceRaised
        val rail = if (count == null) {
            Modifier.drawBehind {
                drawLine(
                    ExpeditionMuted.copy(alpha = 0.45f),
                    Offset(0f, center.y), Offset(size.width, center.y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            }
        } else {
            Modifier.background(track, CircleShape)
        }
        Box(Modifier.fillMaxWidth().height(5.dp).then(rail)) {
            if (count != null && count > 0L) {
                Box(Modifier.fillMaxWidth(count.toFloat() / peak.toFloat()).height(5.dp)
                    .background(ExpeditionGold, CircleShape))
            }
        }
    }
}
