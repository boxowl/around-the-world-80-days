package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val date = remember { DateTimeFormatter.ofPattern("dd.MM") }
    val weekday = remember { DateTimeFormatter.ofPattern("EE", Locale.forLanguageTag("ru")) }
    val dayLabel = remember { DateTimeFormatter.ofPattern("EE, dd.MM", Locale.forLanguageTag("ru")) }
    val range = if (week.windowDays == 1) date.format(today)
        else "${date.format(week.firstDay)} – ${date.format(today)}"
    val days = List(week.windowDays) { week.firstDay.plusDays(it.toLong()) }
    val peak = (days.mapNotNull { stepsByDay[it] }.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(
        Modifier.fillMaxWidth().background(ExpeditionSurface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Шаги за неделю", Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, color = ExpeditionGold, fontFamily = FontFamily.Serif)
        Text(range, color = ExpeditionMuted)
        Text("Дней с данными: ${week.knownDays} из ${week.windowDays}")
        Text(
            week.knownSteps?.let { "Всего по доступным данным: ${formatJourneySteps(it)}" }
                ?: "Пока нет данных о шагах",
            style = MaterialTheme.typography.titleMedium,
        )
        if (largeText || expanded) {
            days.asReversed().forEach { day ->
                val label = if (day == today) "Сегодня, ${date.format(day)}" else dayLabel.format(day)
                DayLine(label, stepsByDay[day], peak, largeText, day == today)
            }
        } else if (week.knownDays > 0) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                days.forEach { day ->
                    val count = stepsByDay[day]
                    val isToday = day == today
                    val spokenDate = if (isToday) "Сегодня, ${dayLabel.format(day)}" else dayLabel.format(day)
                    Column(
                        Modifier.weight(1f).clearAndSetSemantics {
                            contentDescription = "$spokenDate — ${count?.let(::formatJourneySteps) ?: "нет данных"}"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (count == null || count == 0L) {
                            Text(if (count == null) "—" else "0", color = ExpeditionMuted)
                        } else {
                            val height = 4.dp + 48.dp * (count.toFloat() / peak.toFloat())
                            Box(Modifier.width(12.dp).height(height).background(ExpeditionGold, CircleShape))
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
            if (week.knownDays < week.windowDays) {
                Text("Прочерк означает, что данных нет.", style = MaterialTheme.typography.bodySmall,
                    color = ExpeditionMuted)
            }
        }
        if (!largeText) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (expanded) "Скрыть разбивку по дням" else "Показать шаги по дням",
                    textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun DayLine(label: String, count: Long?, peak: Long, largeText: Boolean, isToday: Boolean) {
    val labelColor = if (isToday) ExpeditionGold else ExpeditionMuted
    val value = count?.let(::formatJourneySteps) ?: "нет данных"
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
        Box(Modifier.fillMaxWidth().height(5.dp).background(ExpeditionSurfaceRaised, CircleShape)) {
            if (count != null && count > 0L) {
                Box(Modifier.fillMaxWidth(count.toFloat() / peak.toFloat()).height(5.dp)
                    .background(ExpeditionGold, CircleShape))
            }
        }
    }
}
