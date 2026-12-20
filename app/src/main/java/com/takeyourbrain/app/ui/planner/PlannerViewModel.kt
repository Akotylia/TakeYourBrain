package com.takeyourbrain.app.ui.planner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.data.PlannerRepository
import com.takeyourbrain.app.data.db.PlannerItem
import com.takeyourbrain.app.data.db.daysFromMask
import com.takeyourbrain.app.data.db.daysToMask
import com.takeyourbrain.app.domain.Planner
import com.takeyourbrain.app.domain.PlannerEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class PlannerUiState(
    val isLoading: Boolean = true,
    val day: LocalDate = LocalDate.now(),         // выбранный день
    val week: List<LocalDate> = emptyList(),      // пн–вс недели выбранного дня
    val busyDays: Set<LocalDate> = emptySet(),    // дни недели, где есть дела (точка под числом)
    val entries: List<PlannerEntry> = emptyList(), // дела выбранного дня
)

/** Форма дела (новое или изменяемое). Поля — Compose-переменные, чтобы ввод не лагал. */
class PlannerDraft(val item: PlannerItem?) {
    var title by mutableStateOf(item?.title.orEmpty())
    var minute by mutableStateOf(item?.minuteOfDay)
    var repeat by mutableStateOf((item?.repeatMask ?: 0) != 0)
    var days by mutableStateOf(daysFromMask(item?.repeatMask ?: 0))
    var remind by mutableStateOf(item?.remind == true)
    var remindMinute by mutableStateOf(item?.remindMinute)
}

class PlannerViewModel(private val repository: PlannerRepository) : ViewModel() {

    private val selected = MutableStateFlow(LocalDate.now())

    val state: StateFlow<PlannerUiState> = combine(selected, repository.items, repository.marks) { day, items, marks ->
        val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = (0L..6L).map { monday.plusDays(it) }
        PlannerUiState(
            isLoading = false,
            day = day,
            week = week,
            busyDays = week.filter { d -> Planner.entriesFor(items, marks, d).isNotEmpty() }.toSet(),
            entries = Planner.entriesFor(items, marks, day),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlannerUiState())

    /** Открытая форма (null — закрыта). */
    var draft by mutableStateOf<PlannerDraft?>(null)
        private set

    fun selectDay(day: LocalDate) {
        selected.value = day
    }

    fun shiftWeek(weeks: Long) {
        selected.value = selected.value.plusWeeks(weeks)
    }

    fun toggle(entry: PlannerEntry) {
        viewModelScope.launch { repository.setDone(entry.item.id, entry.day, !entry.done) }
    }

    fun openNew() {
        draft = PlannerDraft(null).apply { days = setOf(selected.value.dayOfWeek) }
    }

    fun openEdit(item: PlannerItem) {
        draft = PlannerDraft(item)
    }

    fun closeEditor() {
        draft = null
    }

    fun save() {
        val d = draft ?: return
        val title = d.title.trim()
        if (title.isEmpty()) return
        val mask = if (d.repeat) daysToMask(d.days) else 0
        val base = d.item ?: PlannerItem(title = title, day = selected.value.toEpochDay(), createdAt = System.currentTimeMillis())
        val item = base.copy(
            title = title,
            minuteOfDay = d.minute,
            repeatMask = mask,
            remind = d.remind && d.remindMinute != null,
            remindMinute = d.remindMinute.takeIf { d.remind },
        )
        draft = null
        viewModelScope.launch { repository.save(item) }
    }

    /** Повторяющееся дело: убрать только из выбранного дня. */
    fun deleteOnlyThisDay() {
        val item = draft?.item ?: return
        draft = null
        viewModelScope.launch { repository.skipDay(item.id, selected.value) }
    }

    /** Удалить с выбранного дня и дальше (у разового — просто удалить). */
    fun deleteFromThisDay() {
        val item = draft?.item ?: return
        draft = null
        viewModelScope.launch { repository.deleteFrom(item, selected.value) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TakeYourBrainApp).container
                PlannerViewModel(container.plannerRepository)
            }
        }
    }
}
