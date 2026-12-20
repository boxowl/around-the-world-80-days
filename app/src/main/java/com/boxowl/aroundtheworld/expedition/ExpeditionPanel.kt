package com.boxowl.aroundtheworld.expedition

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.boxowl.aroundtheworld.ExpeditionGold
import com.boxowl.aroundtheworld.expedition.scene.SeamlessJourneyCanvas
import java.time.LocalTime
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.boxowl.aroundtheworld.ExpeditionMuted
import com.boxowl.aroundtheworld.ExpeditionSurface
import com.boxowl.aroundtheworld.ExpeditionText
import com.boxowl.aroundtheworld.PermissionsRationaleActivity
import com.boxowl.aroundtheworld.health.DiagnosticsPanel
import com.boxowl.aroundtheworld.health.HealthConnectStepsGateway
import com.boxowl.aroundtheworld.expedition.reminder.ReminderSettingsControl
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
fun ExpeditionPanel() {
    val v2Model: V2ExpeditionViewModel = viewModel()
    val v2State by v2Model.state.collectAsStateWithLifecycle()
    var showV2Start by rememberSaveable { mutableStateOf(false) }
    when (val current = v2State) {
        V2JourneyState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        V2JourneyState.NotStarted -> LegacyExpeditionPanel(onV2Start = { showV2Start = true })
        is V2JourneyState.Active -> V2JourneyScreen(
            current,
            onRefresh = v2Model::refresh,
            onRestart = { showV2Start = true },
        )
        V2JourneyState.StorageError -> Column(Modifier.padding(16.dp)) {
            Text("Не удалось прочитать v2-экспедицию. Данные не сброшены.")
            Button(onClick = v2Model::reload) { Text("Повторить чтение") }
        }
    }
    if (showV2Start) V2StartDialog(
        hasActiveV2 = v2State is V2JourneyState.Active,
        onDismiss = { showV2Start = false },
        onConfirm = { mode, strideMillimeters ->
            val expectedSeq = (v2State as? V2JourneyState.Active)?.snapshot?.expedition?.id
            showV2Start = false
            v2Model.startConfirmed(expectedSeq, mode, strideMillimeters)
        },
    )
}

@Composable
private fun LegacyExpeditionPanel(
    model: ExpeditionViewModel = viewModel(),
    onV2Start: () -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val access by model.access.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var selectedModeName by rememberSaveable { mutableStateOf(JourneyMode.WAGER.name) }
    var selectedPace by rememberSaveable { mutableIntStateOf(BASE_PACE) }
    var actionError by remember { mutableStateOf(false) }
    var showPrestartDiagnostics by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) {
        model.checkAccess()
        model.refresh()
    }
    DisposableEffect(owner, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                model.checkAccess()
                model.refresh()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    fun open(intent: Intent) {
        actionError = false
        try { context.startActivity(intent) }
        catch (_: ActivityNotFoundException) { actionError = true }
        catch (_: SecurityException) { actionError = true }
    }
    val requestPermissions: () -> Unit = {
        actionError = false
        try { permissionLauncher.launch(HealthConnectStepsGateway.PERMISSIONS) }
        catch (_: ActivityNotFoundException) { actionError = true }
        catch (_: SecurityException) { actionError = true }
    }
    val current = state
    if (current is JourneyState.Active) {
        ActiveExpedition(current, access, actionError, requestPermissions, ::open,
            model::refresh, model::checkAccess, model::markEventViewed, onV2Start)
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (current) {
                JourneyState.Loading -> CircularProgressIndicator()
                JourneyState.NotStarted -> {
                    WelcomeScene(onV2Start)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text("Классический маршрут", Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge, color = ExpeditionGold,
                        fontFamily = FontFamily.Serif)
                    Text("Выберите режим и темп до старта. Отсчёт шагов начнётся с момента нажатия «Начать экспедицию».")
                    Column(Modifier.selectableGroup()) {
                        JourneyMode.entries.forEach { mode ->
                            StartChoice(
                                selected = selectedModeName == mode.name,
                                label = if (mode == JourneyMode.WAGER) "Пари на 80 календарных дней"
                                    else "Свободное путешествие без срока",
                                onSelect = { selectedModeName = mode.name },
                            )
                        }
                    }
                    if (selectedModeName == JourneyMode.WAGER.name) Text("Срок рассчитывается по часовому поясу на момент старта. Опоздание не удаляет путь или дневник.")
                    Text("Темп, шагов в день", style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.selectableGroup()) {
                        PACES.forEach { pace ->
                            StartChoice(
                                selected = selectedPace == pace,
                                label = "${formatSteps(pace.toLong())} шагов",
                                onSelect = { selectedPace = pace },
                            )
                        }
                    }
                    Text("Полный маршрут: ${formatSteps(selectedPace * 80L)} шагов · Лондон → Суэц: ${formatSteps(selectedPace * 7L)} шагов.")
                    Text("Ближайшее событие: «За лондонскими крышами» — ${formatSteps(scaledThreshold(1_000, selectedPace * 80L))} шагов.")
                    Text("Цель фиксируется при старте; будущая смена темпа не передвинет текущую экспедицию.")
                    StepAccessPanel(access, actionError,
                        request = requestPermissions, open = ::open, retry = model::checkAccess)
                    Button(onClick = { model.start(JourneyMode.valueOf(selectedModeName), selectedPace) }) {
                        Text("Начать экспедицию")
                    }
                    Text("Можно начать без доступа. Подключите шаги позже: выбранные режим и темп сохранятся.")
                }
                JourneyState.StorageError -> {
                    Text("Не удалось прочитать или сохранить экспедицию. Существующая история не сброшена.")
                    Button(onClick = model::reload) { Text("Повторить чтение сохранения") }
                }
                is JourneyState.Active -> Unit
            }
            TextButton(onClick = { showPrestartDiagnostics = !showPrestartDiagnostics }) {
                Text(if (showPrestartDiagnostics) "Скрыть диагностику шагов" else "Диагностика шагов")
            }
            if (showPrestartDiagnostics) DiagnosticsPanel()
        }
    }
}

@Composable
private fun ActiveExpedition(
    current: JourneyState.Active,
    access: StepAccess,
    actionError: Boolean,
    requestPermissions: () -> Unit,
    open: (Intent) -> Unit,
    onRefresh: () -> Unit,
    onCheckAccess: () -> Unit,
    onEventViewed: (String) -> Unit,
    onV2Start: () -> Unit,
) {
    val expedition = current.expedition
    val newEvent = expedition.stops.firstOrNull { it.id in current.unviewedEventIds }
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(Instant.now()) }
    // The clock tick (and thus scene animations) stops while the app is not visible.
    LaunchedEffect(expedition.startedAt, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { now = Instant.now(); delay(30_000) }
        }
    }
    val format = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(expedition.zone)
    var page by rememberSaveable { mutableStateOf("journey") }
    var dismissedEventIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    // Per-tab scroll positions survive tab switches and configuration changes.
    val journeyScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val mapScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val diaryScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val healthScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val shownEvent = newEvent?.takeIf { page != "diary" && it.id !in dismissedEventIds }
            when (page) {
                "journey" -> JourneyHome(expedition, now, current.sync, current.syncing, onRefresh,
                    journeyScroll)
                "map" -> Column(
                    Modifier.fillMaxSize().verticalScroll(mapScroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (shownEvent != null) {
                        NewEventNotification(
                            name = shownEvent.name,
                            onOpen = { page = "diary" },
                            onDismiss = { dismissedEventIds = dismissedEventIds + shownEvent.id },
                        )
                    }
                    FirstLegMap(expedition, onOpenDiary = { page = "diary" })
                }
                "diary" -> Column(
                    Modifier.fillMaxSize().verticalScroll(diaryScroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Дневник путешествия", style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                    Text("Открытые записи остаются здесь, даже если источник шагов позже скорректирует итог.",
                        color = ExpeditionMuted)
                    expedition.stops.filter { it.id in expedition.unlocked }.forEach { stop ->
                        ElevatedCard(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(containerColor = ExpeditionSurface),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stop.name, style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                                Text(stop.diary, color = ExpeditionText.copy(alpha = 0.9f))
                                if (stop.id in current.unviewedEventIds) {
                                    Text("Новая запись", color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelLarge)
                                    OutlinedButton(onClick = { onEventViewed(stop.id) }) {
                                        Text("Отметить прочитанной")
                                    }
                                    if (current.eventActionError) {
                                        Text("Не удалось сохранить отметку. Запись останется новой; попробуйте ещё раз.",
                                            color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(healthScroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (shownEvent != null) {
                        NewEventNotification(
                            name = shownEvent.name,
                            onOpen = { page = "diary" },
                            onDismiss = { dismissedEventIds = dismissedEventIds + shownEvent.id },
                        )
                    }
                    Text("Настройки", style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                    Text("${if (expedition.mode == JourneyMode.FREE) "Свободное путешествие" else "Пари на 80 дней"} · темп ${formatSteps(expedition.paceStepsPerDay.toLong())} шагов/день")
                    Text("Старт: ${format.format(expedition.startedAt)} · пояс ${expedition.zone.id}")
                    Text("День считается в часовом поясе старта. Первый день — с момента старта.")
                    if (expedition.mode == JourneyMode.WAGER) {
                        Text("Срок пари: ${format.format(expedition.deadline)}")
                        if (expedition.wagerStatus(now) == WagerStatus.EXPIRED) Text("Срок пари истёк. Путешествие и дневник сохраняются.")
                    }
                    if (expedition.lastReadAt != null) Text("Последняя успешная сверка: ${format.format(expedition.lastReadAt)}")
                    (current.sync as? SyncResult.Updated)?.let { sync ->
                        if (sync.gaps > 0) Text("Для ${sync.gaps} дневных окон нет итога. Известный путь может быть неполным.")
                        if (sync.limited) Text("Ранние дни вне окна сверки; сохранённые итоги не удалены.")
                    }
                    StepAccessPanel(access, actionError,
                        request = requestPermissions, open = open, retry = onCheckAccess)
                    if (current.syncing) Text("Сверяем дневные шаги…")
                    OutlinedButton(onClick = onRefresh, enabled = !current.syncing) { Text("Сверить шаги") }
                    ReminderSettingsControl()
                    Text("Прогресс и дневник хранятся только на этом телефоне. Приложение пока не переносит их на новый телефон и не создаёт резервную копию. При удалении приложения или очистке его данных они будут утрачены; шаги в Health Connect не восстановят дневник автоматически.")
                    TextButton(onClick = onV2Start) { Text("Начать кругосветную экспедицию v2") }
                    HorizontalDivider()
                    DiagnosticsPanel()
                    LocalDataResetControl()
                }
            }
            if (page == "journey" && shownEvent != null) {
                NewEventNotification(
                    name = shownEvent.name,
                    onOpen = { page = "diary" },
                    onDismiss = { dismissedEventIds = dismissedEventIds + shownEvent.id },
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
                )
            }
        }
        JourneyNavBar(page, current.unviewedEventIds.isNotEmpty(), onSelect = { page = it })
    }
}

/**
 * Compact new-event notice (P06): an invitation to open the diary, not a banner
 * card. Dismissing it only hides the notice for this session — the entry stays
 * unviewed (the nav badge remains) until «Отметить прочитанной» in the diary.
 */
@Composable
private fun NewEventNotification(
    name: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Новое событие · $name",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(onClick = onOpen) { Text("Читать") }
            IconButton(onClick = onDismiss, Modifier.size(36.dp)) {
                Icon(JourneyIcons.Close, contentDescription = "Скрыть уведомление о новом событии",
                    Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StepAccessPanel(
    access: StepAccess,
    actionError: Boolean,
    request: () -> Unit,
    open: (Intent) -> Unit,
    retry: () -> Unit,
) {
    val context = LocalContext.current
    Text("Доступ к шагам", style = MaterialTheme.typography.titleMedium)
    Text("Health Connect нужен только для чтения шагов. Мы сохраняем дневные итоги на этом телефоне; данные могут появляться с задержкой или отсутствовать у источника.")
    when (access) {
        StepAccess.Checking -> Text("Проверяем доступ…")
        StepAccess.Granted -> {
            Text("Чтение шагов разрешено. Если данных пока нет, проверьте источник в Health Connect.")
            TextButton(onClick = { open(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }) { Text("Управлять доступом в Health Connect") }
        }
        StepAccess.PermissionRequired -> {
            Text("Доступ к шагам не выдан или был отозван. Можно продолжить экспедицию и запросить его позже.")
            Button(onClick = request) { Text("Разрешить чтение шагов") }
            TextButton(onClick = { open(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }) { Text("Управлять доступом в Health Connect") }
        }
        StepAccess.Unavailable -> Text("Health Connect недоступен на этом устройстве. Экспедицию можно начать, но шаги пока не будут поступать.")
        StepAccess.UpdateRequired -> {
            Text("Нужно установить или обновить Health Connect. После обновления вернитесь и проверьте доступ.")
            Button(onClick = { open(if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_SETTINGS) else Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata"))) }) { Text(if (Build.VERSION.SDK_INT >= 34) "Открыть настройки" else "Установить Health Connect") }
        }
        StepAccess.ReadError -> {
            Text("Не удалось проверить доступ. Попробуйте ещё раз; сохранённая экспедиция останется.")
            OutlinedButton(onClick = retry) { Text("Проверить доступ") }
        }
    }
    TextButton(onClick = { open(Intent(context, PermissionsRationaleActivity::class.java)) }) { Text("Как используются данные") }
    if (actionError) Text("Не удалось открыть системный экран. Откройте Health Connect через настройки телефона.", color = MaterialTheme.colorScheme.error)
}

private fun formatSteps(value: Long): String = "%,d".format(java.util.Locale.forLanguageTag("ru-RU"), value)

@Composable
private fun WelcomeScene(onV2Start: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(300.dp).clipToBounds()) {
            SeamlessJourneyCanvas(
                targetPosition = 0f,
                description = "Лондон. Фогг и Паспарту у паровоза под часами вокзала.",
                showPassepartout = true,
                time = LocalTime.NOON,
                // Fixed twilight illustration before any journey distance exists.
                distanceDarkness = 0.78f,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0.79f to Color.Transparent, 1f to ExpeditionSurface,
            )))
        }
        Text("Вокруг света за 80 дней", Modifier.semantics { heading() },
            fontFamily = FontFamily.Serif, style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center, color = ExpeditionGold)
        Text("Фогг и Паспарту ждут вас на перроне. Пройдите с ними вокруг света и вернитесь в Лондон.",
            textAlign = TextAlign.Center)
        Text("Ваши шаги открывают остановки, записи и штампы в паспорте. Перед стартом выберите длину шага и режим путешествия.",
            textAlign = TextAlign.Center, color = ExpeditionMuted, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onV2Start, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Настроить кругосветку v2", textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun StartChoice(selected: Boolean, label: String, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label)
    }
}
