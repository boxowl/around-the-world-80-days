package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.boxowl.aroundtheworld.ExpeditionBackground
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.ExpeditionSurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.boxowl.aroundtheworld.expedition.credit.V2SyncResult
import com.boxowl.aroundtheworld.expedition.credit.V2WagerCalendar
import com.boxowl.aroundtheworld.expedition.globe.GlobeStopCard
import com.boxowl.aroundtheworld.expedition.globe.GlobeStopCardsV1
import com.boxowl.aroundtheworld.expedition.globe.V2CurrentTransport
import com.boxowl.aroundtheworld.expedition.path.V2CompanionRoster
import com.boxowl.aroundtheworld.expedition.reminder.ReminderSettingsControl
import com.boxowl.aroundtheworld.expedition.globe.V2MapNarrative
import com.boxowl.aroundtheworld.expedition.globe.V2StopCardDetails
import com.boxowl.aroundtheworld.expedition.globe.V2BrowsePosition
import com.boxowl.aroundtheworld.expedition.globe.V2GlobeMap
import com.boxowl.aroundtheworld.expedition.route.RouteMeasure
import com.boxowl.aroundtheworld.health.HealthConnectStepsGateway
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** The v2 journey tabs share the same confirmed expedition snapshot. */
@Composable
internal fun V2JourneyScreen(
    current: V2JourneyState.Active,
    onRefresh: () -> Unit,
    onRestart: () -> Unit,
) {
    val snapshot = current.snapshot
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, onRefresh) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val row = snapshot.expedition
    var browseBookMeters by rememberSaveable(row.id) { mutableStateOf<Long?>(null) }
    var selectedStopId by rememberSaveable(row.id) { mutableStateOf(GlobeStopCardsV1.cards.first().occurrenceId) }
    var showStopPicker by rememberSaveable(row.id) { mutableStateOf(false) }
    val confirmedBookMeters = snapshot.ledger.totalBookMeters
    LaunchedEffect(row.id, confirmedBookMeters) {
        browseBookMeters = V2BrowsePosition.squeeze(browseBookMeters, confirmedBookMeters)
    }
    val displayBookMeters = V2BrowsePosition.effective(browseBookMeters, confirmedBookMeters)
    val zone = ZoneId.of(row.zone)
    var now by remember(row.id) { mutableStateOf(Instant.now()) }
    LaunchedEffect(row.id, zone) {
        while (true) {
            now = Instant.now()
            val nextMidnight = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
            delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L))
        }
    }
    val calendar = V2WagerCalendar.evaluate(
        Instant.parse(row.startedAt), zone, JourneyMode.valueOf(row.mode), snapshot.ledger, now,
    )
    val format = remember(zone) { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(zone) }
    var page by rememberSaveable { mutableStateOf("path") }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { onRefresh() }
    val sync = current.sync
    val realKm = snapshot.ledger.totalRealMeters / 1000.0
    val bookKm = snapshot.ledger.totalBookMeters / 1000.0
    val today = now.atZone(zone).toLocalDate()
    val todaySteps = snapshot.stepsByDay[today]
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val narrow = LocalConfiguration.current.screenWidthDp < 360

    Column(Modifier.fillMaxSize().background(ExpeditionBackground)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(key(page) { rememberScrollState() })
                .padding(if (page == "path") 0.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (page) {
                "path" -> {
                    val travel = V2CurrentTransport.at(bookKm)
                    V2PathHeader(confirmedBookMeters, realKm, calendar.dayNumber, todaySteps) {
                        selectedStopId = it
                        browseBookMeters = null
                        page = "map"
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (todaySteps == null && !current.syncing && sync == V2SyncResult.PermissionRequired) {
                            OutlinedButton(onClick = { page = "settings" }) {
                                Text("Доступ к шагам", textAlign = TextAlign.Center)
                            }
                        }
                        val route = "${travel.from} → ${travel.to}"
                        Text(buildAnnotatedString {
                            append("Расчётное реальное расстояние: ")
                            withStyle(SpanStyle(color = ExpeditionGold)) { append("${km(realKm)} км") }
                        }, textAlign = TextAlign.Center)
                        Text("Книжный прогресс: ${preciseBookKm(bookKm)} км",
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center)
                        HorizontalDivider(Modifier.width(64.dp), color = ExpeditionGold)
                        Text(
                            if (travel.completed) "Маршрут завершён · ${travel.transport}: $route"
                            else "Текущий транспорт: ${travel.transport} · $route · глава ${travel.chapter}",
                            fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Спутники: ${V2CompanionRoster.label(bookKm)}", color = ExpeditionMuted,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium)
                        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
                            textAlign = TextAlign.Center,
                        )) {
                            WagerCalendarStatus(calendar, format)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SyncStatus(sync, current.syncing)
                        OutlinedButton(onClick = onRefresh, enabled = !current.syncing) { Text("Сверить шаги") }
                        WeeklySteps(
                            row.id, Instant.parse(row.startedAt).atZone(zone).toLocalDate(), today, snapshot.stepsByDay,
                        )
                        Text("Весь маршрут ≈${String.format(Locale.US, "%.0f", RouteMeasure.totalKm())} книжных км. " +
                            "Реальное расстояние оценивается по длине шага, сохранённой при старте экспедиции, без GPS.",
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                "map" -> {
                    Text("Карта остановок", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        fontFamily = FontFamily.Serif, style = MaterialTheme.typography.headlineMedium)
                    V2GlobeMap(displayBookMeters, V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters)) {
                        selectedStopId = it
                    }
                    Text(
                        if (V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters))
                            "Просмотр прошлого: ${preciseBookKm(displayBookMeters / 1000.0)} книжных км из подтверждённых ${preciseBookKm(confirmedBookMeters / 1000.0)} км."
                        else "Текущая позиция: ${preciseBookKm(confirmedBookMeters / 1000.0)} книжных км.",
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        color = ExpeditionGold, style = MaterialTheme.typography.titleMedium,
                    )
                    Slider(
                        modifier = Modifier.semantics {
                            contentDescription = "Позиция просмотра маршрута"
                            stateDescription = "${preciseBookKm(displayBookMeters / 1000.0)} из ${preciseBookKm(confirmedBookMeters / 1000.0)} книжных километров"
                        },
                        value = if (confirmedBookMeters == 0L) 0f else displayBookMeters.toFloat() / confirmedBookMeters.toFloat(),
                        onValueChange = { fraction ->
                            browseBookMeters = V2BrowsePosition.fromFraction(fraction, confirmedBookMeters)
                                .takeIf { it < confirmedBookMeters }
                        },
                        enabled = confirmedBookMeters > 0L,
                    )
                    if (V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters)) {
                        OutlinedButton(onClick = { browseBookMeters = null }) { Text("Вернуться к текущей") }
                    }
                    Text("Просмотр меняет только карту. Путь, штампы и открытые остановки сохраняются.",
                        color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    val selectedCard = GlobeStopCardsV1.cards.firstOrNull { it.occurrenceId == selectedStopId }
                        ?: GlobeStopCardsV1.cards.first()
                    val detail = V2StopCardDetails.of(selectedCard, confirmedBookMeters)
                    val selectedIndex = GlobeStopCardsV1.cards.indexOf(selectedCard)
                    val note = V2MapNarrative.forCard(selectedCard, snapshot.passport)
                    Column(
                        Modifier.fillMaxWidth().background(ExpeditionSurface).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Остановка ${selectedIndex + 1} из ${GlobeStopCardsV1.cards.size}",
                            color = ExpeditionMuted, style = MaterialTheme.typography.labelLarge)
                        Text(buildAnnotatedString {
                            withStyle(SpanStyle(color = ExpeditionMuted, fontSize = 14.sp)) {
                                append("Выбрана остановка: ")
                            }
                            append(selectedCard.mapLabel())
                        }, fontFamily = FontFamily.Serif, color = ExpeditionGold,
                            style = MaterialTheme.typography.titleLarge)
                        Text("Глава ${detail.chapter} · ${detail.arrival}")
                        Text("Порог: ≈${preciseBookKm(detail.thresholdBookKm)} книжных км",
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium)
                        Text(if (detail.reached) "Достигнута" else "Впереди",
                            color = if (detail.reached) ExpeditionGold else ExpeditionMuted)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Text("Запись главы", fontFamily = FontFamily.Serif,
                            style = MaterialTheme.typography.titleMedium)
                        Text(when {
                            note == null -> "Для этой остановки записи главы пока нет."
                            note.opened -> note.text
                            else -> "Запись пока закрыта."
                        })
                    }
                    OutlinedButton(onClick = { showStopPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать остановку") }
                    val stopControls: @Composable (Modifier) -> Unit = { buttonModifier ->
                        OutlinedButton(
                            modifier = buttonModifier,
                            onClick = { selectedStopId = GlobeStopCardsV1.cards[selectedIndex - 1].occurrenceId },
                            enabled = selectedIndex > 0,
                        ) { Text("Предыдущая остановка", textAlign = TextAlign.Center) }
                        OutlinedButton(
                            modifier = buttonModifier,
                            onClick = { selectedStopId = GlobeStopCardsV1.cards[selectedIndex + 1].occurrenceId },
                            enabled = selectedIndex < GlobeStopCardsV1.cards.lastIndex,
                        ) { Text("Следующая остановка", textAlign = TextAlign.Center) }
                    }
                    if (LocalDensity.current.fontScale >= 1.5f) {
                        stopControls(Modifier.fillMaxWidth())
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            stopControls(Modifier.weight(1f))
                        }
                    }
                    if (showStopPicker) {
                        AlertDialog(
                            onDismissRequest = { showStopPicker = false },
                            title = { Text("Остановки маршрута") },
                            text = {
                                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                                    items(GlobeStopCardsV1.cards, key = { it.occurrenceId }) { card ->
                                        TextButton(onClick = {
                                            selectedStopId = card.occurrenceId
                                            showStopPicker = false
                                        }) { Text(card.mapLabel()) }
                                    }
                                }
                            },
                            confirmButton = { TextButton(onClick = { showStopPicker = false }) { Text("Закрыть") } },
                        )
                    }
                }
                "passport" -> V2PassportPage(snapshot.passport, format) { stamp ->
                    selectedStopId = V2MapNarrative.occurrenceIdFor(stamp)
                    page = "map"
                }
                else -> {
                    Text("Настройки экспедиции", Modifier.fillMaxWidth().semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center)
                    SettingsSection("Шаги из Health Connect") {
                        if (sync == V2SyncResult.PermissionRequired) {
                            Button(
                                onClick = { permissionLauncher.launch(HealthConnectStepsGateway.PERMISSIONS) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Разрешить чтение шагов", textAlign = TextAlign.Center) }
                        }
                        SyncStatus(sync, current.syncing)
                        row.lastReadAt?.let {
                            Text("Последняя успешная сверка: ${format.format(Instant.parse(it))}",
                                style = MaterialTheme.typography.bodyMedium, color = ExpeditionMuted)
                        }
                        OutlinedButton(onClick = onRefresh, enabled = !current.syncing,
                            modifier = Modifier.fillMaxWidth()) { Text("Сверить шаги") }
                        Text("Повторная сверка может исправить итоги прошлых дней.",
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium)
                        StepSourceDetails()
                    }
                    SettingsSection(if (row.mode == JourneyMode.WAGER.name) "Пари на 80 календарных дней"
                        else "Свободное путешествие") {
                        Text("Старт: ${format.format(Instant.parse(row.startedAt))} · пояс ${row.zone}")
                        WagerCalendarStatus(calendar, format)
                        Text("Длина шага: ${String.format(Locale.US, "%.1f", row.strideMillimeters / 10.0)} см (зафиксирована)")
                    }
                    SettingsSection("Напоминания") {
                        ReminderSettingsControl()
                    }
                    SettingsSection("Новая экспедиция") {
                        Text("Прежние экспедиции и данные первой версии сохранятся. Экран истории пока недоступен.")
                        OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
                            Text("Начать новую экспедицию", textAlign = TextAlign.Center)
                        }
                    }
                    SettingsSection("Данные на телефоне") {
                        Text("Прогресс, штампы и дневник хранятся только на этом телефоне. Перенос на другой телефон и резервное копирование пока недоступны.")
                        Text("При удалении приложения или очистке данных вы потеряете все экспедиции. Шаги из Health Connect не восстановят их автоматически.")
                        LocalDataResetControl()
                    }
                }
            }
        }
        NavigationBar(containerColor = ExpeditionSurface) {
            listOf("path" to "Путь", "map" to "Карта", "passport" to "Паспорт", "settings" to "Настройки")
                .forEach { (id, label) ->
                    NavigationBarItem(
                        modifier = if (largeText && id in setOf("passport", "settings")) {
                            Modifier.semantics { contentDescription = label }
                        } else Modifier,
                        selected = page == id,
                        onClick = { page = id },
                        icon = {
                            Icon(when (id) {
                                "path" -> JourneyIcons.Path
                                "map" -> JourneyIcons.Map
                                "passport" -> JourneyIcons.Diary
                                else -> JourneyIcons.Gear
                            }, contentDescription = null)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ExpeditionGold, selectedTextColor = ExpeditionGold,
                            unselectedIconColor = ExpeditionMuted, unselectedTextColor = ExpeditionMuted,
                            indicatorColor = ExpeditionSurface,
                        ),
                        label = {
                            val caption = if (largeText) when (id) {
                                "passport" -> "Пасп."
                                "settings" -> "Опции"
                                else -> label
                            } else label
                            Text(caption, style = if (narrow && largeText) MaterialTheme.typography.labelSmall
                                else MaterialTheme.typography.labelMedium)
                        },
                    )
                }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(ExpeditionSurface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, Modifier.semantics { heading() }, color = ExpeditionGold,
            style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
        content()
    }
}

@Composable
private fun StepSourceDetails() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        Text(if (expanded) "Скрыть подробности" else "Как учитываются шаги и расстояние",
            textAlign = TextAlign.Center)
    }
    if (expanded) {
        Text("Приложение читает общий итог Steps. Состав записей и приоритет устройств определяет Health Connect.")
        Text("Шаги с браслета учитываются, если его приложение записывает их в Health Connect. Прямого подключения к браслету нет.")
        Text("Шаги за день умножаются на длину шага при старте. Результат округляется вниз до целого метра за каждый день. Каждый такой метр даёт 20 метров книжного пути. GPS и Distance не используются.")
    }
}

@Composable
private fun WeeklySteps(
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
    var expanded by rememberSaveable(expeditionId) { mutableStateOf(false) }
    val date = remember { DateTimeFormatter.ofPattern("dd.MM") }
    val range = if (week.windowDays == 1) date.format(today)
        else "${date.format(week.firstDay)} – ${date.format(today)}"
    Column(Modifier.fillMaxWidth().background(ExpeditionSurface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Шаги за неделю", style = MaterialTheme.typography.titleLarge,
            color = ExpeditionGold, fontFamily = FontFamily.Serif)
        Text("$range · Дней с данными: ${week.knownDays} из ${week.windowDays}")
        Text(
            week.knownSteps?.let { "Всего по доступным данным: ${formatJourneySteps(it)}" }
                ?: "Пока нет данных о шагах",
            style = MaterialTheme.typography.titleMedium,
        )
        if (LocalDensity.current.fontScale < 1.5f && week.knownDays > 0) {
            val days = List(week.windowDays) { week.firstDay.plusDays(it.toLong()) }
            val peak = days.mapNotNull { stepsByDay[it] }.max().coerceAtLeast(1)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                days.forEach { day ->
                    val count = stepsByDay[day]
                    Column(
                        Modifier.weight(1f).clearAndSetSemantics {
                            contentDescription = "${date.format(day)} — ${count?.let(::formatJourneySteps) ?: "нет данных"}"
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (count == null || count == 0L) {
                            Text(if (count == null) "—" else "0", color = ExpeditionMuted)
                        } else {
                            val height = 4.dp + 48.dp * (count.toFloat() / peak.toFloat())
                            Box(Modifier.width(12.dp).height(height).background(ExpeditionGold))
                        }
                        Text(day.dayOfMonth.toString(), fontSize = 12.sp, color = ExpeditionMuted)
                    }
                }
            }
        }
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Скрыть разбивку по дням" else "Показать шаги по дням")
        }
        if (expanded) {
            repeat(week.windowDays) { offset ->
                val day = today.minusDays(offset.toLong())
                val count = stepsByDay[day]?.let(::formatJourneySteps) ?: "нет данных"
                Text("${date.format(day)} — $count")
            }
        }
    }
}

@Composable
private fun WagerCalendarStatus(
    calendar: V2WagerCalendar.Result,
    format: DateTimeFormatter,
) {
    calendar.deadline?.let { Text("Срок пари: ${format.format(it)}") }
    when (calendar.status) {
        WagerStatus.ACTIVE -> Text("Пари продолжается. В зачёт срока: ${preciseBookKm(calendar.wagerBookMeters / 1000.0)} книжных км.")
        WagerStatus.WON -> Text("Пари выиграно по подтверждённым дням в пределах срока.")
        WagerStatus.EXPIRED -> Text("Срок пари истёк. Путь продолжается; поздние исправления дней в сроке могут изменить исход.")
        WagerStatus.NOT_APPLICABLE -> Text("Свободное путешествие без срока.")
    }
}

@Composable
private fun SyncStatus(sync: V2SyncResult?, syncing: Boolean) {
    when {
        syncing -> Text("Сверяем дневные шаги…")
        sync is V2SyncResult.Updated -> {
            if (sync.gaps > 0) Text("Нет итога для ${sync.gaps} дневных окон; известный путь может быть неполным.")
            if (sync.limited) Text("Ранние дни вне окна сверки; сохранённые итоги не удалены.")
        }
        sync == V2SyncResult.PermissionRequired -> Text("Нет доступа к шагам. Сохранённый путь не обнулён.")
        sync == V2SyncResult.Unavailable -> Text("Health Connect недоступен на этом устройстве.")
        sync == V2SyncResult.UpdateRequired -> Text("Для шагов требуется обновить Health Connect.")
        sync == V2SyncResult.ReadError -> Text("Не удалось прочитать шаги. Сохранённый путь не обнулён.")
    }
}

@Composable
internal fun V2StartDialog(
    hasActiveV2: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (JourneyMode, Long) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(JourneyMode.WAGER) }
    var strideCentimeters by rememberSaveable { mutableStateOf("75") }
    val strideMillimeters = remember(strideCentimeters) {
        runCatching { BigDecimal(strideCentimeters.replace(',', '.')).movePointRight(1).longValueExact() }
            .getOrNull()?.takeIf { it > 0L }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ExpeditionSurface,
        title = {
            Text("Новая экспедиция v2", fontFamily = FontFamily.Serif, color = ExpeditionGold)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JourneyMode.entries.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = mode == item, onClick = { mode = item }, role = Role.RadioButton)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = mode == item, onClick = null)
                        Text(if (item == JourneyMode.WAGER) "Пари на 80 дней" else "Свободное путешествие")
                    }
                }
                OutlinedTextField(
                    value = strideCentimeters,
                    onValueChange = { strideCentimeters = it },
                    label = { Text("Длина шага, см") },
                    supportingText = {
                        Text(if (strideMillimeters == null) "Введите длину больше нуля с точностью до миллиметра, например 75,5 см."
                            else "75 см — начальная оценка. Её можно изменить до старта.")
                    },
                    isError = strideMillimeters == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Text("Шаги × выбранная длина дают расчётные километры. После старта длина не меняется.")
                Text("Пари на 80 дней при текущем балансе трудно завершить вовремя; истечение срока не удаляет путь.")
                Text(
                    if (hasActiveV2) "После подтверждения текущая v2-попытка завершится. Её шаги и штампы сохранятся, но история пока недоступна."
                    else "Данные v1 сохранятся, но после старта v2 переключение назад пока недоступно.",
                )
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { strideMillimeters?.let { onConfirm(mode, it) } },
                    enabled = strideMillimeters != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Подтвердить старт", textAlign = TextAlign.Center) }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
            }
        },
    )
}

private fun km(value: Double): String = String.format(Locale.US, "%.1f", value)
private fun preciseBookKm(value: Double): String = String.format(Locale.US, "%.3f", value)

private fun GlobeStopCard.mapLabel(): String = when (occurrenceId) {
    "london#1" -> "$nameRu · старт"
    "london#2" -> "$nameRu · финиш"
    else -> nameRu
}
