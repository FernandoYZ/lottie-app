package com.fernandoyz.lottie.presentation.dailylog

import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.TextField
import com.fernandoyz.lottie.presentation.common.LottieFieldShape
import com.fernandoyz.lottie.presentation.common.lottieFieldColors
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import com.fernandoyz.lottie.presentation.common.LottieCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import com.fernandoyz.lottie.presentation.common.LottieChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.DailyLogEditing
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogOptions
import androidx.compose.foundation.selection.toggleable
import com.fernandoyz.lottie.presentation.common.LottieSwitch
import com.fernandoyz.lottie.domain.LogSearch
import com.fernandoyz.lottie.domain.ParsedValue
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Digestion
import com.fernandoyz.lottie.domain.model.Discharge
import com.fernandoyz.lottie.domain.model.MenstrualFlow
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.OvulationTest
import com.fernandoyz.lottie.domain.model.PregnancyTest
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.SexDrive
import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.presentation.common.LevelScale
import com.fernandoyz.lottie.presentation.common.MoodFaces
import com.fernandoyz.lottie.presentation.common.formatLongDate

const val DAILY_LOG_BACK_TAG = "daily_log_back"
const val DAILY_LOG_PREVIOUS_DAY_TAG = "daily_log_previous_day"
const val DAILY_LOG_NEXT_DAY_TAG = "daily_log_next_day"
const val DAILY_LOG_DATE_TAG = "daily_log_date"
const val DAILY_LOG_WATER_REMOVE_TAG = "daily_log_water_remove"
const val DAILY_LOG_WATER_ADD_TAG = "daily_log_water_add"
const val DAILY_LOG_NOTE_TITLE_TAG = "daily_log_note_title"
const val DAILY_LOG_NOTE_TAG = "daily_log_note"

/** Stateful container: connects [DailyLogViewModel] with the stateless [DailyLogScreen]. */
@Composable
fun DailyLogRoute(viewModel: DailyLogViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val draft = uiState.categoryDraft
    if (draft != null) {
        LogCategoriesEditor(
            draft = draft,
            confirmReset = uiState.confirmReset,
            saveFailed = uiState.layoutSaveFailed,
            onChange = viewModel::onCategoriesChanged,
            onDone = viewModel::onCategoriesDone,
            onCancel = viewModel::onCategoriesCancel,
            onResetRequested = viewModel::onResetRequested,
            onResetConfirmed = viewModel::onResetConfirmed,
            onResetDismissed = viewModel::onResetDismissed,
            hiddenByPrivacy = if (uiState.hideSexualContent) setOf(LogCategory.Sex) else emptySet(),
            hasContraceptiveMethod = uiState.contraceptionMethod != ContraceptiveMethod.None,
            modifier = modifier,
        )
        return
    }
    DailyLogScreen(
        uiState = uiState,
        onBack = onBack,
        onPreviousDay = viewModel::onPreviousDay,
        onNextDay = viewModel::onNextDay,
        onRetry = viewModel::retry,
        onEdit = viewModel::onEdit,
        onEditCategories = viewModel::onEditCategories,
        modifier = modifier,
    )
}

/** Log of one day with toggle chips per category (DAILY_LOG §3-§4). Every change is saved at once. */
@Composable
fun DailyLogScreen(
    uiState: DailyLogUiState,
    onBack: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRetry: () -> Unit,
    onEdit: ((DailyLog) -> DailyLog) -> Unit,
    modifier: Modifier = Modifier,
    onEditCategories: () -> Unit = {},
) {
    // Kept across days so the same search can be repeated on the next day (DAILY_LOG §10.1).
    var query by rememberSaveable { mutableStateOf("") }
    // short-daily-log S3: the search field only takes room once the 🔍 icon is tapped.
    var searchOpen by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    Column(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag(DAILY_LOG_BACK_TAG)) {
                Icon(painterResource(R.drawable.ic_solar_arrow_left_linear), contentDescription = stringResource(R.string.daily_log_back))
            }
            Spacer(Modifier.weight(1f))
            if (!searchOpen && !uiState.isLoading && !uiState.loadFailed) {
                IconButton(onClick = { searchOpen = true }) {
                    Icon(painterResource(R.drawable.ic_solar_magnifer_linear), contentDescription = stringResource(R.string.log_search_open))
                }
            }
        }
        DayHeader(uiState, onPreviousDay, onNextDay)

        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            uiState.loadFailed -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.daily_log_load_error))
                Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            }
            // key: a new day starts with its own note text.
            else -> key(uiState.date) { Categories(uiState, query, searchOpen, { query = it }, { query = ""; searchOpen = false }, onEdit, onEditCategories) }
        }
    }
}

@Composable
private fun DayHeader(uiState: DailyLogUiState, onPreviousDay: () -> Unit, onNextDay: () -> Unit) {
    // daily-log-redesign: a large title on the left like the tabs, the cycle day under it, and the day
    // arrows together on the right.
    val isToday = uiState.date == uiState.today
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isToday) {
                    stringResource(R.string.daily_log_today)
                } else {
                    formatLongDate(uiState.date).replaceFirstChar { it.uppercase() }
                },
                style = if (isToday) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }.testTag(DAILY_LOG_DATE_TAG),
            )
            uiState.cycleDay?.let {
                Text(
                    text = stringResource(R.string.day_detail_cycle_day, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onPreviousDay, modifier = Modifier.testTag(DAILY_LOG_PREVIOUS_DAY_TAG)) {
            Icon(painterResource(R.drawable.ic_solar_alt_arrow_left_linear), contentDescription = stringResource(R.string.daily_log_previous_day))
        }
        IconButton(onClick = onNextDay, enabled = uiState.canGoNext, modifier = Modifier.testTag(DAILY_LOG_NEXT_DAY_TAG)) {
            Icon(painterResource(R.drawable.ic_solar_alt_arrow_right_linear), contentDescription = stringResource(R.string.daily_log_next_day))
        }
    }
}

@Composable
private fun Categories(
    uiState: DailyLogUiState,
    query: String,
    searchOpen: Boolean,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onEdit: ((DailyLog) -> DailyLog) -> Unit,
    onEditCategories: () -> Unit,
) {
    val log = uiState.log
    // smooth-ui: a lazy list composes only the cards on screen, so the first frame of the slide-in does not
    // build every chip and text field below the fold. Same padding and spacing as the former scrolling Column.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.writeFailed) {
            item(key = "writeError") {
                Text(stringResource(R.string.daily_log_write_error), color = MaterialTheme.colorScheme.error)
            }
        }
        if (searchOpen) item(key = "search") { SearchField(query, onQueryChange, onCloseSearch) }

        if (query.isNotBlank()) {
            // The results replace the cards while there is text (DAILY_LOG §10.1).
            item(key = "results") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SearchResults(query, uiState.shownCategories, log, uiState.contraceptionEvent, onEdit)
                }
            }
            return@LazyColumn
        }

        if (uiState.quickOptions.isNotEmpty()) {
            item(key = "quick") { QuickRow(uiState.quickOptions, uiState.quickByPhase, log, onEdit) }
        }

        // Only the visible cards, in the chosen order (DAILY_LOG §9.5).
        items(uiState.shownCategories, key = { it }) { category -> CategoryContent(category, log, uiState.contraceptionEvent, onEdit) }

        item(key = "editCategories") {
            // daily-log-redesign: a quiet rose text action at the end, not a full width outlined button.
            TextButton(onClick = onEditCategories, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.log_categories_title), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    TextField(
        shape = LottieFieldShape,
        colors = lottieFieldColors(),
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.log_search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_solar_magnifer_linear), contentDescription = null) },
        // X clears the text and closes the field.
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_solar_close_circle_linear), contentDescription = stringResource(R.string.log_search_clear))
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
    )
}

/**
 * Matching cards in the chosen order. A card whose name matches is shown whole, the cards without
 * chips included; otherwise only its matching chips, which save like on the card.
 */
@Composable
private fun SearchResults(
    query: String,
    visible: List<LogCategory>,
    log: DailyLog,
    contraceptionEvent: ContraceptiveEvent?,
    onEdit: ((DailyLog) -> DailyLog) -> Unit,
) {
    val titles = LogCategory.entries.associateWith { stringResource(it.titleRes()) }
    val labels = LogCategory.entries.flatMap(LogOptions::of).associateWith { stringResource(optionLabelRes(it)) }
    val groups = LogSearch.search(query, visible, title = titles::getValue, label = labels::getValue)
    if (groups.isEmpty()) {
        Text(
            text = stringResource(R.string.log_search_no_results, query.trim()),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    groups.forEach { group ->
        key(group.category) {
            if (group.wholeCategory) {
                CategoryContent(group.category, log, contraceptionEvent, onEdit)
            } else {
                CategoryCard(group.category.titleRes()) { OptionChips(group.options, log, onEdit) }
            }
        }
    }
}

/** "Lo que más registras" (DAILY_LOG §10.2): one tap marks or clears the option for this day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickRow(options: List<Any>, byPhase: Boolean, log: DailyLog, onEdit: ((DailyLog) -> DailyLog) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(if (byPhase) R.string.log_quick_title_phase else R.string.log_quick_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OptionChips(options, log, onEdit) }
    }
}

@Composable
private fun OptionChips(options: List<Any>, log: DailyLog, onEdit: ((DailyLog) -> DailyLog) -> Unit) {
    options.forEach { option ->
        OptionChip(optionLabelRes(option), LogOptions.isMarked(log, option)) { onEdit { LogOptions.toggle(it, option) } }
    }
}

@Composable
private fun CategoryContent(
    category: LogCategory,
    log: DailyLog,
    contraceptionEvent: ContraceptiveEvent?,
    onEdit: ((DailyLog) -> DailyLog) -> Unit,
) {
    when (category) {
        LogCategory.Levels -> LevelsCard(
            moodLevel = log.moodLevel,
            energyLevel = log.energyLevel,
            onMood = { level -> onEdit { DailyLogEditing.toggleMoodLevel(it, level) } },
            onEnergy = { level -> onEdit { DailyLogEditing.toggleEnergyLevel(it, level) } },
        )
        LogCategory.Flow -> CategoryCard(R.string.daily_log_flow) {
            MenstrualFlow.entries.forEach { flow ->
                OptionChip(flow.labelRes(), log.flow == flow) { onEdit { DailyLogEditing.toggleFlow(it, flow) } }
            }
            OptionChip(R.string.flow_clots, log.clots) { onEdit(DailyLogEditing::toggleClots) }
        }
        LogCategory.Mood -> CategoryCard(R.string.daily_log_mood) {
            Mood.entries.forEach { mood ->
                OptionChip(mood.labelRes(), mood in log.moods) { onEdit { DailyLogEditing.toggleMood(it, mood) } }
            }
        }
        LogCategory.Symptoms -> CategoryCard(R.string.daily_log_symptoms) {
            Symptom.entries.forEach { symptom ->
                OptionChip(symptom.labelRes(), symptom in log.symptoms) { onEdit { DailyLogEditing.toggleSymptom(it, symptom) } }
            }
        }
        LogCategory.Discharge -> CategoryCard(R.string.daily_log_discharge) {
            Discharge.entries.forEach { discharge ->
                OptionChip(discharge.labelRes(), discharge in log.discharge) { onEdit { DailyLogEditing.toggleDischarge(it, discharge) } }
            }
        }
        LogCategory.Digestion -> CategoryCard(R.string.daily_log_digestion) {
            Digestion.entries.forEach { digestion ->
                OptionChip(digestion.labelRes(), digestion in log.digestion) { onEdit { DailyLogEditing.toggleDigestion(it, digestion) } }
            }
        }
        LogCategory.Sex -> CategoryCard(R.string.daily_log_sex) {
            SexActivity.entries.forEach { activity ->
                OptionChip(activity.labelRes(), activity in log.sex) { onEdit { DailyLogEditing.toggleSex(it, activity) } }
            }
            SexDrive.entries.forEach { drive ->
                OptionChip(drive.labelRes(), log.sexDrive == drive) { onEdit { DailyLogEditing.toggleSexDrive(it, drive) } }
            }
        }
        // DAILY_LOG §8.
        LogCategory.PregnancyTest -> CategoryCard(R.string.daily_log_pregnancy_test) {
            PregnancyTest.entries.forEach { test ->
                OptionChip(test.labelRes(), log.pregnancyTest == test) { onEdit { DailyLogEditing.togglePregnancyTest(it, test) } }
            }
        }
        LogCategory.OvulationTest -> CategoryCard(R.string.daily_log_ovulation_test) {
            OvulationTest.entries.forEach { test ->
                OptionChip(test.labelRes(), log.ovulationTest == test) { onEdit { DailyLogEditing.toggleOvulationTest(it, test) } }
            }
        }
        LogCategory.Water -> WaterCard(log.waterMl, onRemove = { onEdit(DailyLogEditing::removeWater) }, onAdd = { onEdit(DailyLogEditing::addWater) })
        LogCategory.Weight -> NumberCard(
            title = R.string.daily_log_weight,
            stored = log.weightTenthsKg?.let { formatDecimal(it, 1) }.orEmpty(),
            suffix = "kg",
            error = R.string.daily_log_weight_error,
            parse = DailyLogEditing::parseWeight,
            onValid = { value -> onEdit { it.copy(weightTenthsKg = value) } },
        )
        LogCategory.Temperature -> NumberCard(
            title = R.string.daily_log_temperature,
            stored = log.temperatureHundredthsC?.let { formatDecimal(it, 2) }.orEmpty(),
            suffix = "°C",
            error = R.string.daily_log_temperature_error,
            parse = DailyLogEditing::parseTemperature,
            onValid = { value -> onEdit { it.copy(temperatureHundredthsC = value) } },
        )
        LogCategory.Contraception -> ContraceptionCard(
            question = contraceptionQuestionRes(contraceptionEvent),
            done = log.contraception,
            onToggle = { onEdit(DailyLogEditing::toggleContraception) },
        )
        LogCategory.Note -> JournalCard(
            storedTitle = log.noteTitle,
            storedNote = log.note,
            onTitleChange = { title -> onEdit { DailyLogEditing.withNoteTitle(it, title) } },
            onNoteChange = { text -> onEdit { DailyLogEditing.withNote(it, text) } },
        )
    }
}

/** "¿Cómo te sientes?" (CYCLE_SUMMARY §1): one of 5 levels per row; tapping the marked one clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LevelsCard(moodLevel: Int?, energyLevel: Int?, onMood: (Int) -> Unit, onEnergy: (Int) -> Unit) {
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.daily_log_levels),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            // daily-log-redesign: grey discs, since white ones vanish on the white card.
            val step = MaterialTheme.colorScheme.surfaceContainerHighest
            LevelScale(R.string.daily_log_mood_level, stringArrayResource(R.array.mood_levels), moodLevel, onMood, icons = MoodFaces, stepColor = step)
            LevelScale(R.string.daily_log_energy_level, stringArrayResource(R.array.energy_levels), energyLevel, onEnergy, stepColor = step)
        }
    }
}


@Composable
private fun WaterCard(waterMl: Int, onRemove: () -> Unit, onAdd: () -> Unit) {
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.daily_log_water),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.daily_log_water_amount, formatDecimal(waterMl, 3)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            // material-icons-core has no "remove" icon, so both buttons use text signs with a spoken label.
            val removeLabel = stringResource(R.string.daily_log_water_remove)
            val addLabel = stringResource(R.string.daily_log_water_add)
            FilledTonalIconButton(onClick = onRemove, enabled = waterMl > 0, modifier = Modifier.semantics { contentDescription = removeLabel }.testTag(DAILY_LOG_WATER_REMOVE_TAG)) {
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            FilledTonalIconButton(onClick = onAdd, modifier = Modifier.semantics { contentDescription = addLabel }.testTag(DAILY_LOG_WATER_ADD_TAG)) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/**
 * A typed number (DAILY_LOG §8): valid values are saved as typed, invalid ones only show [error].
 * Local text so typing is not interrupted while each change is saved. Saveable so an invalid value survives
 * the card scrolling out of the lazy list.
 */
@Composable
private fun NumberCard(
    @StringRes title: Int,
    stored: String,
    suffix: String,
    @StringRes error: Int,
    parse: (String) -> ParsedValue,
    onValid: (Int?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(stored) }
    val invalid = parse(text) == ParsedValue.Invalid
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            TextField(
                shape = LottieFieldShape,
                colors = lottieFieldColors(),
                value = text,
                onValueChange = { typed ->
                    text = typed
                    (parse(typed) as? ParsedValue.Valid)?.let { onValid(it.value) }
                },
                suffix = { Text(suffix) },
                isError = invalid,
                supportingText = if (invalid) { { Text(stringResource(error)) } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** contraception S3: one switch whose spoken label is the day's question. */
@Composable
private fun ContraceptionCard(@StringRes question: Int, done: Boolean, onToggle: () -> Unit) {
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.daily_log_contraception),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            // The whole row is the switch, so TalkBack reads the question with its state.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = done, role = Role.Switch, onValueChange = { onToggle() })
                    .testTag("daily_log_contraception"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(question),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).testTag("daily_log_contraception_question"),
                )
                LottieSwitch(checked = done, onCheckedChange = null)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryCard(@StringRes title: Int, content: @Composable () -> Unit) {
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable
private fun OptionChip(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    // e2e: named after the label's string resource, such as "log_option_mood_happy".
    val tag = "log_option_" + LocalResources.current.getResourceEntryName(label)
    LottieChip(stringResource(label), selected, onClick, Modifier.testTag(tag))
}

@Composable
private fun JournalCard(storedTitle: String, storedNote: String, onTitleChange: (String) -> Unit, onNoteChange: (String) -> Unit) {
    // Local text so typing is not interrupted while each change is saved.
    var title by remember { mutableStateOf(storedTitle) }
    var text by remember { mutableStateOf(storedNote) }
    LottieCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.daily_log_note),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            // "Diario" (DAILY_LOG §11): an optional title above the text.
            TextField(
                shape = LottieFieldShape,
                colors = lottieFieldColors(),
                value = title,
                onValueChange = {
                    title = it.replace('\n', ' ').take(DailyLogEditing.NOTE_TITLE_MAX_LENGTH)
                    onTitleChange(title)
                },
                label = { Text(stringResource(R.string.daily_log_note_title)) },
                singleLine = true,
                supportingText = counter(title.length, DailyLogEditing.NOTE_TITLE_MAX_LENGTH),
                modifier = Modifier.fillMaxWidth().testTag(DAILY_LOG_NOTE_TITLE_TAG),
            )
            TextField(
                shape = LottieFieldShape,
                colors = lottieFieldColors(),
                value = text,
                onValueChange = {
                    text = it.take(DailyLogEditing.NOTE_MAX_LENGTH)
                    onNoteChange(text)
                },
                placeholder = { Text(stringResource(R.string.daily_log_note_hint)) },
                supportingText = counter(text.length, DailyLogEditing.NOTE_MAX_LENGTH),
                modifier = Modifier.fillMaxWidth().testTag(DAILY_LOG_NOTE_TAG),
            )
        }
    }
}

/** small-cuts: "48/60" only once the text is close to the limit; an empty counter is noise. */
private fun counter(length: Int, max: Int): (@Composable () -> Unit)? =
    if (length >= max * COUNTER_FROM_RATIO) {
        { Text(stringResource(R.string.daily_log_note_counter, length, max)) }
    } else {
        null
    }

private const val COUNTER_FROM_RATIO = 0.8
