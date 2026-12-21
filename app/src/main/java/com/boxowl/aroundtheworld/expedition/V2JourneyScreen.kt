package com.boxowl.aroundtheworld.expedition

import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.boxowl.aroundtheworld.ExpeditionBackground
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.ExpeditionSurface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import com.boxowl.aroundtheworld.ExpeditionText
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import com.boxowl.aroundtheworld.expedition.globe.GlobeLegend
import com.boxowl.aroundtheworld.expedition.route.RouteMeasure
import com.boxowl.aroundtheworld.health.HealthConnectStepsGateway
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

// Keep Material's continuous slider, keyboard handling and semantics.
// The graduations echo the globe rim and do not represent chapter stops.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlobeScale(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val dragged by interactions.collectIsDraggedAsState()
    val accent = if (enabled) ExpeditionGold else ExpeditionMuted
    Slider(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        interactionSource = interactions,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        thumb = {
            Canvas(Modifier.size(28.dp)) {
                if (enabled && (pressed || dragged || focused)) {
                    drawCircle(ExpeditionText, 13.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
                drawCircle(accent, 10.dp.toPx())
                drawCircle(ExpeditionBackground, 7.dp.toPx())
                drawCircle(if (enabled) ExpeditionText else ExpeditionMuted, 4.dp.toPx())
            }
        },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                fun mark(fraction: Float) = Offset(
                    size.width * (if (rtl) 1f - fraction else fraction), center.y,
                )
                val inactive = ExpeditionMuted.copy(alpha = if (enabled) 0.65f else 0.4f)
                drawLine(inactive, mark(0f), mark(1f), 1.dp.toPx())
                if (enabled) drawLine(accent, mark(0f), mark(state.value), 2.dp.toPx())
                for (i in 0..32) {
                    val fraction = i / 32f
                    val point = mark(fraction)
                    val half = Offset(0f, (if (i % 4 == 0) 7.dp else 3.dp).toPx())
                    drawLine(if (enabled && fraction <= state.value) accent else inactive,
                        point - half, point + half, 1.dp.toPx())
                }
            }
        },
    )
}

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
    var revealStop by remember(row.id) { mutableStateOf(false) }
    fun selectStop(id: String) {
        selectedStopId = id
        revealStop = true
    }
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
    var mapSource by rememberSaveable(row.id) { mutableStateOf<String?>(null) }
    fun openStopOnMap(id: String) {
        mapSource = page
        selectStop(id)
        page = "map"
    }
    BackHandler(enabled = page == "map" && mapSource != null && !showStopPicker) {
        mapSource?.let { page = it }
        mapSource = null
    }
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

    val passportState = key(row.id) { rememberSaveableStateHolder() }
    // Keep the vertical offset alongside the saved spread when a stamp opens the map.
    val passportScroll = key(row.id) { rememberScrollState() }
    val pageScroll = if (page == "passport") passportScroll else key(page) { rememberScrollState() }
    Column(Modifier.fillMaxSize().background(ExpeditionBackground)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(pageScroll)
                .padding(if (page == "path") 0.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (page == "path") 0.dp else 12.dp),
        ) {
            when (page) {
                "path" -> {
                    val travel = V2CurrentTransport.at(bookKm)
                    val startDate = Instant.parse(row.startedAt).atZone(zone).toLocalDate()
                    val weekTarget = remember { BringIntoViewRequester() }
                    val pathScope = rememberCoroutineScope()
                    V2PathHeader(
                        confirmedBookMeters, realKm, calendar.dayNumber, todaySteps,
                        onShowWeek = if (today >= startDate) {
                            { pathScope.launch { weekTarget.bringIntoView() } }
                        } else null,
                    ) {
                        browseBookMeters = null
                        openStopOnMap(it)
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (largeText) 10.dp else 5.dp),
                    ) {
                        val hasReadings = snapshot.ledger.confirmedMetersByDay.isNotEmpty()
                        val needsAccess = !current.syncing && sync == V2SyncResult.PermissionRequired
                        if (!hasReadings) {
                            Text(
                                if (needsAccess) "Чтобы рассчитать расстояние, разрешите чтение шагов в Health Connect."
                                else "Расстояние появится после первого дневного итога шагов.",
                                color = ExpeditionMuted, textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (todaySteps == null && needsAccess) {
                            OutlinedButton(onClick = { page = "settings" }) {
                                Text("Доступ к шагам", textAlign = TextAlign.Center)
                            }
                        }
                        if (hasReadings) {
                            JourneyDistances(
                                todayKm = snapshot.ledger.confirmedMetersByDay[today]?.let { it / 1000.0 },
                                totalKm = realKm,
                                bookKm = bookKm,
                                stacked = largeText || narrow,
                            )
                        }
                        JourneyLegCaption(travel)
                        Text("Спутники: ${V2CompanionRoster.label(bookKm)}", color = ExpeditionMuted,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium)
                        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
                            textAlign = TextAlign.Center,
                        )) {
                            WagerCalendarStatus(calendar, format)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        if (hasReadings || !needsAccess) SyncStatus(sync, current.syncing)
                        OutlinedButton(onClick = onRefresh, enabled = !current.syncing) { Text("Сверить шаги") }
                        if (today >= startDate) {
                            Column(
                                Modifier.fillMaxWidth().bringIntoViewRequester(weekTarget),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                WeeklySteps(row.id, startDate, today, snapshot.stepsByDay)
                                TextButton(onClick = { pathScope.launch { pageScroll.animateScrollTo(0) } }) {
                                    Text("К шагам за сегодня ↑", color = ExpeditionGold, textAlign = TextAlign.Center)
                                }
                            }
                        }
                        Text("Весь маршрут ≈${groupedKm(RouteMeasure.totalKm(), "%,.0f")} книжных км. ".keepMapUnitsTogether(largeText) +
                            "Реальное расстояние оценивается по длине шага, сохранённой при старте экспедиции, без GPS.",
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                "map" -> {
                    val mapScope = rememberCoroutineScope()
                    val cardTarget = remember { BringIntoViewRequester() }
                    val titleTarget = remember { BringIntoViewRequester() }
                    LaunchedEffect(revealStop) {
                        if (revealStop) {
                            try {
                                cardTarget.bringIntoView()
                                // A tall card approached from the picker below can expose only its end.
                                titleTarget.bringIntoView()
                            } finally {
                                revealStop = false
                            }
                        }
                    }
                    val screen = LocalConfiguration.current
                    val wideMap = screen.screenWidthDp >= 520 && screen.screenHeightDp <= 480
                    val compactPortrait = screen.screenHeightDp in screen.screenWidthDp..680
                    val shortMap = wideMap && (largeText || screen.screenHeightDp <= 360)
                    val selectedCard = GlobeStopCardsV1.cards.firstOrNull { it.occurrenceId == selectedStopId }
                        ?: GlobeStopCardsV1.cards.first()
                    val mapTitle: @Composable () -> Unit = {
                        Text("Карта остановок", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Serif, style = if (wideMap || compactPortrait) MaterialTheme.typography.titleLarge
                                    else MaterialTheme.typography.headlineMedium)
                    }
                    val globe: @Composable (Modifier) -> Unit = { modifier ->
                        // Reserve the globe's height while the coastline loads above the selected card.
                        Box(modifier) {
                            V2GlobeMap(
                                displayBookMeters,
                                V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters),
                                onSelectStop = ::selectStop,
                            )
                        }
                    }
                    val browsing = V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters)
                    val scale: @Composable () -> Unit = {
                        // A wrapping position label must not move the slider during a drag.
                        GlobeScale(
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
                    }
                    val positionText: @Composable () -> Unit = {
                        val confirmed = preciseBookKm(confirmedBookMeters / 1000.0)
                        val positionLabel = if (browsing) {
                            val shown = preciseBookKm(displayBookMeters / 1000.0)
                            "Просмотр прошлого: $shown книжных км из подтверждённых $confirmed км."
                        } else {
                            "Текущая позиция: $confirmed книжных км."
                        }
                        Text(
                            positionLabel.keepMapUnitsTogether(largeText),
                            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(positionLabel) },
                            textAlign = TextAlign.Center, color = ExpeditionGold,
                            style = if (compactPortrait && browsing && !largeText) {
                                MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading)
                            } else {
                                MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading)
                            },
                        )
                    }
                    val mapControls: @Composable () -> Unit = {
                        scale()
                        if (!shortMap) positionText()
                        if (browsing) {
                            OutlinedButton(onClick = { browseBookMeters = null }, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    if (shortMap && largeText) "Вернуться" else "Вернуться к текущей",
                                    Modifier.clearAndSetSemantics { text = AnnotatedString("Вернуться к текущей") },
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else if (wideMap) {
                            TextButton(onClick = { revealStop = true }, modifier = Modifier.fillMaxWidth()) {
                                val label = "К карточке — ${selectedCard.mapLabel()} ↓"
                                Text(
                                    if (shortMap) "К карточке ↓" else label,
                                    Modifier.clearAndSetSemantics { text = AnnotatedString(label) },
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading),
                                )
                            }
                        }
                    }
                    if (wideMap) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (shortMap) {
                                globe(Modifier.width(172.dp).height(172.dp))
                            } else {
                                globe(Modifier.weight(1f).height(196.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                mapTitle()
                                mapControls()
                            }
                        }
                        if (shortMap) positionText()
                    } else if (compactPortrait) {
                        // Keep the ruler and position together on short phones. The globe
                        // has the same bounds while loading and while browsing the route.
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            mapTitle()
                            // Reserve space for the system bars, navigation, title, ruler
                            // and wrapped position. Large text needs an extra line for units.
                            val reserved = if (largeText) 400.dp else 352.dp
                            val globeHeight = (screen.screenHeightDp.dp - reserved).coerceIn(212.dp, 320.dp)
                            globe(Modifier.fillMaxWidth().height(globeHeight))
                            mapControls()
                        }
                    } else {
                        mapTitle()
                        globe(Modifier.fillMaxWidth().heightIn(min = 320.dp))
                        mapControls()
                    }
                    Text("Просмотр меняет только карту. Путь, штампы и открытые остановки сохраняются.",
                        color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    GlobeLegend(browsingPast = V2BrowsePosition.isBrowsing(browseBookMeters, confirmedBookMeters))
                    val detail = V2StopCardDetails.of(selectedCard, confirmedBookMeters)
                    val selectedIndex = GlobeStopCardsV1.cards.indexOf(selectedCard)
                    val note = V2MapNarrative.forCard(selectedCard, snapshot.passport)
                    Column(
                        Modifier.fillMaxWidth().bringIntoViewRequester(cardTarget)
                            .background(ExpeditionSurface).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            Modifier.bringIntoViewRequester(titleTarget),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Остановка ${selectedIndex + 1} из ${GlobeStopCardsV1.cards.size}",
                                color = ExpeditionMuted, style = MaterialTheme.typography.labelLarge)
                            val stopName = selectedCard.mapLabel()
                            Text(
                                stopName.replace("-", "-\u200B").replace(" · ", " ·\u00A0"),
                                modifier = Modifier.clearAndSetSemantics {
                                    heading()
                                    text = AnnotatedString("Выбрана остановка: $stopName")
                                },
                                fontFamily = FontFamily.Serif, color = ExpeditionGold,
                                style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                            )
                            val statusColor = if (detail.reached) ExpeditionGold else ExpeditionMuted
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Canvas(Modifier.size(14.dp)) {
                                    drawCircle(statusColor, 6.dp.toPx(), style = Stroke(1.dp.toPx()))
                                    if (detail.reached) drawCircle(statusColor, 3.dp.toPx())
                                }
                                Text(
                                    when {
                                        detail.reached -> "Достигнута"
                                        note?.opened == true -> "Впереди по текущим шагам. Запись сохранена."
                                        else -> "Впереди"
                                    },
                                    color = statusColor,
                                )
                            }
                        }
                        Text("Глава ${detail.chapter} · ${detail.arrival}")
                        val threshold = "Порог: ≈${preciseBookKm(detail.thresholdBookKm)} книжных км"
                        Text(threshold.keepMapUnitsTogether(largeText),
                            Modifier.clearAndSetSemantics { text = AnnotatedString(threshold) },
                            color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        if (note?.opened == true) {
                            ChapterLeaf(
                                stamp = note.stamp,
                                date = snapshot.passport.granted[note.stamp]?.let(format::format),
                                body = note.text,
                            )
                        } else if (note != null) {
                            SealedChapter(note.stamp)
                        } else {
                            Text("Запись главы", fontFamily = FontFamily.Serif,
                                style = MaterialTheme.typography.titleMedium)
                            Text("Для этой остановки записи главы пока нет.")
                        }
                        TextButton(
                            onClick = { mapScope.launch { pageScroll.animateScrollTo(0) } },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("К глобусу ↑", textAlign = TextAlign.Center) }
                    }
                    OutlinedButton(onClick = { showStopPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать остановку") }
                    val stopControls: @Composable (Modifier) -> Unit = { buttonModifier ->
                        for (direction in listOf(-1, 1)) {
                            val previous = direction < 0
                            val target = GlobeStopCardsV1.cards.getOrNull(selectedIndex + direction)
                            val action = if (previous) "Предыдущая остановка" else "Следующая остановка"
                            val destination = target?.mapLabel()
                            val city = destination?.replace("-", "-\u200B")?.replace(" · ", " ·\u00A0")
                            val label = when {
                                city == null -> if (previous) "Начало пути" else "Конец пути"
                                previous -> "←\u00A0$city"
                                else -> "$city\u00A0→"
                            }
                            OutlinedButton(
                                modifier = buttonModifier.semantics {
                                    if (destination != null) stateDescription = destination
                                },
                                onClick = { target?.let { selectStop(it.occurrenceId) } },
                                enabled = target != null,
                            ) {
                                Text(
                                    label, Modifier.clearAndSetSemantics { text = AnnotatedString(action) },
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading),
                                )
                            }
                        }
                    }
                    if (largeText || narrow) {
                        stopControls(Modifier.fillMaxWidth())
                    } else {
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            stopControls(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    if (showStopPicker) {
                        StopPicker(
                            selectedIndex = selectedIndex,
                            onSelect = {
                                selectStop(it)
                                showStopPicker = false
                            },
                            onDismiss = { showStopPicker = false },
                        )
                    }
                }
                "passport" -> passportState.SaveableStateProvider(row.id) {
                    V2PassportPage(snapshot.passport, format) { stamp ->
                        openStopOnMap(V2MapNarrative.occurrenceIdFor(stamp))
                    }
                }
                else -> {
                    Text("Настройки экспедиции", Modifier.fillMaxWidth().semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center)
                    SettingsSection("Шаги из Health Connect", JourneyIcons.Path) {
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
                        else "Свободное путешествие", JourneyIcons.Compass) {
                        Text("Старт: ${format.format(Instant.parse(row.startedAt))} · пояс ${row.zone}")
                        WagerCalendarStatus(calendar, format)
                        Text("Длина шага: ${String.format(Locale.US, "%.1f", row.strideMillimeters / 10.0)} см (зафиксирована)")
                    }
                    SettingsSection("Напоминания", JourneyIcons.Bell) {
                        ReminderSettingsControl()
                    }
                    SettingsSection("Новая экспедиция", JourneyIcons.Pennant) {
                        Text("Прежние экспедиции и данные первой версии сохранятся. Экран истории пока недоступен.")
                        OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
                            Text("Начать новую экспедицию", textAlign = TextAlign.Center)
                        }
                    }
                    SettingsSection("Данные на телефоне", JourneyIcons.Phone) {
                        Text("Прогресс, штампы и дневник хранятся только на этом телефоне. Перенос на другой телефон и резервное копирование пока недоступны.")
                        Text("При удалении приложения или очистке данных вы потеряете все экспедиции. Шаги из Health Connect не восстановят их автоматически.")
                        LocalDataResetControl()
                    }
                }
            }
        }
        val compactLabels = largeText ||
            (LocalConfiguration.current.screenWidthDp < 400 && LocalDensity.current.fontScale >= 1.15f)
        NavigationBar(containerColor = ExpeditionSurface) {
            listOf("path" to "Путь", "map" to "Карта", "passport" to "Паспорт", "settings" to "Настройки")
                .forEach { (id, label) ->
                    NavigationBarItem(
                        modifier = if (compactLabels && id in setOf("passport", "settings")) {
                            Modifier.semantics { contentDescription = label }
                        } else Modifier,
                        selected = page == id,
                        onClick = {
                            mapSource = null
                            page = id
                        },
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
                            val caption = if (compactLabels) when (id) {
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
private fun StopPicker(selectedIndex: Int, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val screen = LocalConfiguration.current
    val wide = screen.screenWidthDp > screen.screenHeightDp && screen.screenHeightDp <= 480
    val fontScale = LocalDensity.current.fontScale
    val largeText = fontScale >= 1.5f
    // Restore the selection, not a saved pixel offset from another window size.
    // Keep manual scrolling local to the current dialog and viewport.
    val list = remember(selectedIndex, screen.screenWidthDp, screen.screenHeightDp, fontScale) {
        LazyListState(firstVisibleItemIndex = selectedIndex)
    }
    val choices: @Composable () -> Unit = {
        LazyColumn(
            modifier = Modifier.heightIn(max = 400.dp).selectableGroup(),
            state = list,
        ) {
            itemsIndexed(GlobeStopCardsV1.cards, key = { _, card -> card.occurrenceId }) { index, card ->
                val selected = index == selectedIndex
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected, role = Role.RadioButton) { onSelect(card.occurrenceId) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(if (largeText) 44.dp else 32.dp)
                            .background(
                                if (selected) ExpeditionGold else ExpeditionBackground,
                                if (selected) MaterialTheme.shapes.small else CircleShape,
                            )
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text((index + 1).toString(), style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ExpeditionBackground else ExpeditionMuted)
                    }
                    val label = card.mapLabel()
                    // Keep long compound names intact on either side of the hyphen.
                    val visible = if (!wide && largeText && label.length > 10) label.replace("-", "-\n") else label
                    Text(visible, Modifier.weight(1f).clearAndSetSemantics { text = AnnotatedString(label) },
                        color = if (selected) ExpeditionGold else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
                }
            }
        }
    }
    val close: @Composable () -> Unit = {
        TextButton(onClick = onDismiss) { Text("Закрыть") }
    }
    if (wide) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.94f),
                shape = MaterialTheme.shapes.extraLarge,
                color = ExpeditionSurface,
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Остановки маршрута", Modifier.weight(1f).semantics { heading() },
                            fontFamily = FontFamily.Serif, color = ExpeditionGold,
                            style = MaterialTheme.typography.titleLarge)
                        close()
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    choices()
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = ExpeditionSurface,
            title = {
                Text("Остановки маршрута", Modifier.semantics { heading() },
                    fontFamily = FontFamily.Serif, color = ExpeditionGold)
            },
            text = choices,
            confirmButton = close,
        )
    }
}

@Composable
private fun JourneyLegCaption(travel: V2CurrentTransport.Status) {
    val route = "${travel.from} → ${travel.to}"
    val spoken = if (travel.completed) "Маршрут завершён · ${travel.transport}: $route"
        else "Текущий транспорт: ${travel.transport} · $route · глава ${travel.chapter}"
    val chapter = if (travel.completed) "Маршрут завершён" else "Глава\u00A0${travel.chapter}"
    // Give long compound city names a break point before Android
    // resorts to splitting a syllable next to the route arrow.
    val visibleRoute = if (LocalDensity.current.fontScale >= 1.5f) {
        route.replace("-", "-\u200B")
    } else {
        "${travel.from} →\u00A0${travel.to}"
    }
    JourneyTicket(
        heading = "$chapter ·\u00A0${travel.transport}",
        route = visibleRoute,
        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
    )
}

@Composable
private fun JourneyDistances(todayKm: Double?, totalKm: Double, bookKm: Double, stacked: Boolean) {
    val pair: @Composable (Modifier) -> Unit = { modifier ->
        RealDistance("Пройдено сегодня", todayKm, modifier)
        RealDistance("Пройдено всего", totalKm, modifier)
    }
    if (stacked) {
        pair(Modifier.fillMaxWidth())
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom) {
            pair(Modifier.weight(1f))
        }
    }
    val bookValue = preciseBookKm(bookKm)
    Text(
        "По маршруту: $bookValue книжных км".keepMapUnitsTogether(LocalDensity.current.fontScale >= 1.5f),
        modifier = Modifier.clearAndSetSemantics {
            text = AnnotatedString("По маршруту. Книжный прогресс: $bookValue км")
        },
        color = ExpeditionMuted, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
    )
}

@Composable
private fun RealDistance(label: String, distance: Double?, modifier: Modifier) {
    // Preserve a small positive confirmed distance instead of rounding it to 0.0.
    val value = distance?.let { if (it > 0.0 && it < 0.05) String.format(Locale.US, "%.3f", it) else km(it) }
    val spoken = value?.let { "$it км" } ?: "нет данных"
    Column(
        modifier.clearAndSetSemantics {
            text = AnnotatedString("$label. Расчётное реальное расстояние: $spoken")
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Text(
            value?.let { "≈$it\u00A0км" } ?: "Нет данных",
            color = if (value == null) ExpeditionMuted else ExpeditionGold,
            fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun SettingsSection(title: String, symbol: ImageVector, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(ExpeditionSurface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val showSymbol = LocalDensity.current.fontScale < 1.5f
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showSymbol) {
                Icon(symbol, contentDescription = null, tint = ExpeditionGold,
                    modifier = Modifier.size(32.dp)
                        .border(1.dp, ExpeditionGold.copy(alpha = 0.46f), CircleShape).padding(5.dp))
            }
            Text(title, Modifier.weight(1f).semantics { heading() }, color = ExpeditionGold,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (showSymbol) 20.sp else 22.sp,
                    lineBreak = LineBreak.Heading,
                ), fontFamily = FontFamily.Serif)
        }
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
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = ExpeditionSurface, shape = MaterialTheme.shapes.extraLarge) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Новая экспедиция v2", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Serif, color = ExpeditionGold,
                )
                Text("Старт и финиш в Лондоне", color = ExpeditionMuted, style = MaterialTheme.typography.labelLarge)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(Modifier.selectableGroup()) {
                    JourneyMode.entries.forEach { item ->
                        val selected = mode == item
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = selected, onClick = { mode = item }, role = Role.RadioButton)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(
                                if (item == JourneyMode.WAGER) "Пари на 80 дней" else "Свободное путешествие",
                                color = if (selected) ExpeditionGold else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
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
                Text(
                    "Расстояние рассчитывается по шагам и длине шага. После старта изменить её нельзя.",
                    style = MaterialTheme.typography.bodyMedium, color = ExpeditionMuted,
                )
                if (mode == JourneyMode.WAGER) {
                    Text("Пройти маршрут за 80 дней трудно. Если срок истечёт, вы сможете продолжить путь.",
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Путешествуйте в своём темпе без срока.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    if (hasActiveV2) "После подтверждения текущая экспедиция завершится. Шаги и штампы сохранятся, но история пока недоступна. Новый путь начнётся с нуля."
                    else "Данные v1 сохранятся, но после старта v2 переключение назад пока недоступно.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { strideMillimeters?.let { onConfirm(mode, it) } },
                    enabled = strideMillimeters != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Подтвердить старт", textAlign = TextAlign.Center) }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
            }
        }
    }
}

// At large font sizes a whole distance can exceed the available line width.
private fun String.keepMapUnitsTogether(largeText: Boolean): String =
    replace(" км", "\u00A0км").let { if (largeText) it else it.replace(" книжных", "\u00A0книжных") }

private fun km(value: Double): String = groupedKm(value, "%,.1f")
private fun preciseBookKm(value: Double): String = groupedKm(value, "%,.3f")

// Group thousands like the step counter while keeping the existing decimal point.
private fun groupedKm(value: Double, pattern: String): String =
    String.format(Locale.US, pattern, value).replace(',', '\u00A0')

private fun GlobeStopCard.mapLabel(): String = when (occurrenceId) {
    "london#1" -> "$nameRu · старт"
    "london#2" -> "$nameRu · финиш"
    else -> nameRu
}
