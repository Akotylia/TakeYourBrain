package com.takeyourbrain.app.ui.planner

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.takeyourbrain.app.R
import com.takeyourbrain.app.domain.PlannerEntry
import com.takeyourbrain.app.ui.common.AppAlertDialog
import com.takeyourbrain.app.ui.common.ArrowLoader
import com.takeyourbrain.app.ui.common.CardGroupItem
import com.takeyourbrain.app.ui.common.CardShape
import com.takeyourbrain.app.ui.common.ChoicePill
import com.takeyourbrain.app.ui.common.DialogBlurBehind
import com.takeyourbrain.app.ui.common.EmptyState
import com.takeyourbrain.app.ui.common.TimeSelectDialog
import com.takeyourbrain.app.ui.common.clearTopBarColors
import com.takeyourbrain.app.ui.common.formatTimeOfDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Ежедневник: рутинные дела по дням. Сверху неделя (стрелки — соседние недели), ниже дела выбранного дня.
 * Нажатие — выполнено на этот день (зачёркнуто), долгое нажатие — изменить или удалить.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(onBack: () -> Unit, viewModel: PlannerViewModel = viewModel(factory = PlannerViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = clearTopBarColors(),
                title = { Text(stringResource(R.string.planner_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state.day != today) {
                        TextButton(onClick = { viewModel.selectDay(today) }) { Text(stringResource(R.string.planner_today)) }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openNew,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.planner_add)) }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { ArrowLoader() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp) // запас под кнопку "Добавить"
        ) {
            item {
                WeekStrip(
                    week = state.week,
                    selected = state.day,
                    today = today,
                    busyDays = state.busyDays,
                    onSelect = viewModel::selectDay,
                    onShift = viewModel::shiftWeek
                )
            }
            item { DayHeader(state.day, state.entries) }
            if (state.entries.isEmpty()) {
                item { EmptyState(stringResource(R.string.planner_empty)) }
            }
            itemsIndexed(state.entries, key = { _, entry -> entry.item.id }) { index, entry ->
                CardGroupItem(first = index == 0, last = index == state.entries.lastIndex) {
                    EntryRow(
                        entry = entry,
                        onToggle = { viewModel.toggle(entry) },
                        onEdit = { viewModel.openEdit(entry.item) }
                    )
                }
            }
            if (state.entries.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.planner_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 12.dp)
                    )
                }
            }
        }
    }

    viewModel.draft?.let { draft ->
        PlannerEditSheet(
            draft = draft,
            onSave = viewModel::save,
            onDeleteDay = viewModel::deleteOnlyThisDay,
            onDeleteFrom = viewModel::deleteFromThisDay,
            onDismiss = viewModel::closeEditor
        )
    }
}

/** Неделя: 7 дней-кружков, выбранный залит, сегодня — жирным, точка — есть дела. */
@Composable
private fun WeekStrip(
    week: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    busyDays: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onShift: (Long) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right), stringResource(R.string.planner_prev_week),
                    modifier = Modifier.rotate(180f)
                )
            }
            Text(
                text = monthTitle(week, locale),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(onClick = { onShift(1) }) {
                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.planner_next_week))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            week.forEach { day ->
                val isSelected = day == selected
                Surface(
                    onClick = { onSelect(day) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) },
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                day == today -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .size(5.dp)
                                .background(
                                    color = when {
                                        day !in busyDays -> Color.Transparent
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

/** "Декабрь 2026" (или "Декабрь – январь", если неделя на стыке месяцев). */
private fun monthTitle(week: List<LocalDate>, locale: Locale): String {
    val first = week.first()
    val last = week.last()
    val month = DateTimeFormatter.ofPattern("LLLL", locale)
    fun cap(s: String) = s.replaceFirstChar { it.titlecase(locale) }
    return if (first.month == last.month) {
        cap(DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(first))
    } else {
        "${cap(month.format(first))} – ${month.format(last)}"
    }
}

/** "Среда, 23 декабря" и сколько сделано. */
@Composable
private fun DayHeader(day: LocalDate, entries: List<PlannerEntry>) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = DateTimeFormatter.ofPattern("EEEE, d MMMM", locale).format(day).replaceFirstChar { it.titlecase(locale) },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (entries.isNotEmpty()) {
            Text(
                text = stringResource(R.string.planner_progress, entries.count { it.done }, entries.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Дело: кружок-галочка, название (зачёркнуто, если сделано), время, значки повтора и напоминания. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(entry: PlannerEntry, onToggle: () -> Unit, onEdit: () -> Unit) {
    val item = entry.item
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onToggle, onLongClick = onEdit, onLongClickLabel = stringResource(R.string.planner_edit))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(if (entry.done) R.drawable.ic_check_circle else R.drawable.ic_circle_outline),
            contentDescription = stringResource(if (entry.done) R.string.planner_done else R.string.planner_not_done),
            tint = if (entry.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (entry.done) TextDecoration.LineThrough else null,
            color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (item.repeatMask != 0) {
            Icon(
                painterResource(R.drawable.ic_repeat), contentDescription = stringResource(R.string.planner_repeat),
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).size(18.dp)
            )
        }
        if (item.remind) {
            Icon(
                painterResource(R.drawable.ic_bell), contentDescription = stringResource(R.string.planner_remind),
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp).size(18.dp)
            )
        }
        item.minuteOfDay?.let {
            Text(
                text = formatTimeOfDay(it),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

/** Шторка: название, время, повтор по дням, напоминание; у существующего дела — "Удалить". */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlannerEditSheet(
    draft: PlannerDraft,
    onSave: () -> Unit,
    onDeleteDay: () -> Unit,
    onDeleteFrom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var pickTime by remember { mutableStateOf(false) }
    var pickRemind by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        DialogBlurBehind()
        // У шторки своё окно: фокус берём изнутри неё, иначе клавиатура не закроется
        val focusManager = LocalFocusManager.current
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(if (draft.item == null) R.string.planner_new else R.string.planner_edit),
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = draft.title,
                onValueChange = { draft.title = it.take(MAX_TITLE) },
                label = { Text(stringResource(R.string.planner_what)) },
                placeholder = { Text(stringResource(R.string.planner_what_example)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )

            // Время (необязательно)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.planner_time), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                ChoicePill(
                    text = draft.minute?.let { formatTimeOfDay(it) } ?: stringResource(R.string.planner_no_time),
                    selected = draft.minute != null,
                    onClick = { pickTime = true },
                    horizontalPadding = 16.dp
                )
                if (draft.minute != null) {
                    IconButton(onClick = { draft.minute = null }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.planner_clear_time))
                    }
                }
            }

            // Повтор по дням недели
            // Вся строка нажимается, а не только переключатель
            Row(
                Modifier.toggleable(value = draft.repeat, role = Role.Switch) { draft.repeat = it },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.planner_repeat), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.planner_repeat_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = draft.repeat, onCheckedChange = null)
            }
            if (draft.repeat) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in draft.days
                        FilterChip(
                            selected = selected,
                            onClick = { draft.days = if (selected) draft.days - day else draft.days + day },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) }) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { draft.days = DayOfWeek.entries.toSet() }) { Text(stringResource(R.string.planner_every_day)) }
                    TextButton(onClick = { draft.days = DayOfWeek.entries.take(5).toSet() }) { Text(stringResource(R.string.planner_weekdays)) }
                }
            }

            // Напоминание: время указывает пользователь
            Row(
                Modifier.toggleable(value = draft.remind, role = Role.Switch) { on ->
                    draft.remind = on
                    if (on && draft.remindMinute == null) {
                        // По умолчанию — за 10 минут до дела, а без времени — в 9:00
                        draft.remindMinute = draft.minute?.let { (it - 10).coerceAtLeast(0) } ?: DEFAULT_REMIND
                    }
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.planner_remind), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = draft.remind, onCheckedChange = null)
            }
            if (draft.remind) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.planner_remind_at),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    ChoicePill(
                        text = formatTimeOfDay(draft.remindMinute ?: DEFAULT_REMIND),
                        selected = true,
                        onClick = { pickRemind = true },
                        icon = R.drawable.ic_bell,
                        horizontalPadding = 16.dp
                    )
                }
            }

            Button(
                onClick = onSave,
                enabled = draft.title.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.dialog_save)) }
            if (draft.item != null) {
                TextButton(
                    onClick = { if (draft.item.repeatMask != 0) askDelete = true else onDeleteFrom() },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(stringResource(R.string.planner_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (pickTime) {
        TimeSelectDialog(
            initialMinuteOfDay = draft.minute ?: DEFAULT_TIME,
            onConfirm = {
                draft.minute = it
                pickTime = false
            },
            onDismiss = { pickTime = false }
        )
    }
    if (pickRemind) {
        TimeSelectDialog(
            initialMinuteOfDay = draft.remindMinute ?: DEFAULT_REMIND,
            onConfirm = {
                draft.remindMinute = it
                pickRemind = false
            },
            onDismiss = { pickRemind = false }
        )
    }
    if (askDelete) {
        AppAlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(stringResource(R.string.planner_delete_title)) },
            text = { Text(stringResource(R.string.planner_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = false
                    onDeleteFrom()
                }) { Text(stringResource(R.string.planner_delete_from)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    askDelete = false
                    onDeleteDay()
                }) { Text(stringResource(R.string.planner_delete_day)) }
            }
        )
    }
}

private const val MAX_TITLE = 80
private const val DEFAULT_TIME = 9 * 60
private const val DEFAULT_REMIND = 9 * 60
