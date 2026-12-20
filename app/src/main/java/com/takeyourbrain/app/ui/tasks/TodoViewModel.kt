package com.takeyourbrain.app.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.data.FocusRepository
import com.takeyourbrain.app.data.PlannerRepository
import com.takeyourbrain.app.data.SettingsRepository
import com.takeyourbrain.app.data.ShoppingRepository
import com.takeyourbrain.app.data.TaskRepository
import com.takeyourbrain.app.domain.Planner
import com.takeyourbrain.app.domain.TodoTiles
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Одна плитка "Дел". Для списка задач заполнены [listId], [listName], [active], [nextFireAt]. */
data class TodoTileUi(
    val key: String,
    val hidden: Boolean,
    val listId: Long? = null,
    val listName: String? = null, // пусто — первый список без имени ("Задачи")
    val active: Int = 0,          // невыполненных задач
    val nextFireAt: Long? = null, // ближайшее напоминание в списке
)

data class TodoUiState(
    val isLoading: Boolean = true,
    val tiles: List<TodoTileUi> = emptyList(), // все плитки в порядке пользователя (и скрытые)
    val toBuy: Int = 0,                         // сколько покупок во всех списках
    val focusEndsAt: Long? = null,              // идёт фокус — до какого времени
    val plannerDone: Int = 0,                   // ежедневник: сделано сегодня
    val plannerTotal: Int = 0,                  // ежедневник: дел на сегодня
)

class TodoViewModel(
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
    shoppingRepository: ShoppingRepository,
    focusRepository: FocusRepository,
    plannerRepository: PlannerRepository,
) : ViewModel() {

    private val tiles = combine(
        taskRepository.lists,
        taskRepository.tasks,
        settingsRepository.todoOrder,
        settingsRepository.todoHidden,
    ) { lists, tasks, order, hidden ->
        val active = tasks.filterNot { it.done }.groupBy { it.listId }
        val known = TodoTiles.defaultOrder(lists.map { it.id })
        TodoTiles.arrange(order, known).map { key ->
            val listId = TodoTiles.listId(key)
            val list = lists.firstOrNull { it.id == listId }
            val inList = active[listId].orEmpty()
            TodoTileUi(
                key = key,
                hidden = key in hidden,
                listId = listId,
                listName = list?.name,
                active = inList.size,
                nextFireAt = inList.mapNotNull { it.nextFireAt }.minOrNull(),
            )
        }
    }

    private val plannerToday = combine(plannerRepository.items, plannerRepository.marks) { items, marks ->
        Planner.entriesFor(items, marks, LocalDate.now())
    }

    val state: StateFlow<TodoUiState> = combine(
        tiles, shoppingRepository.toBuyCount, focusRepository.session, plannerToday,
    ) { tiles, toBuy, session, today ->
        TodoUiState(
            isLoading = false,
            tiles = tiles,
            toBuy = toBuy,
            focusEndsAt = session?.takeIf { it.isActive() }?.endsAt,
            plannerDone = today.count { it.done },
            plannerTotal = today.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    /** Пользователь перетащил плитку — сохраняем порядок всех плиток (и скрытых). */
    fun saveOrder(keys: List<String>) {
        viewModelScope.launch { settingsRepository.setTodoOrder(keys) }
    }

    fun setHidden(key: String, hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setTodoHidden(key, hidden) }
    }

    fun createList(name: String) {
        viewModelScope.launch { taskRepository.createList(name) }
    }

    fun renameList(id: Long, name: String) {
        viewModelScope.launch { taskRepository.renameList(id, name) }
    }

    fun deleteList(id: Long) {
        viewModelScope.launch {
            taskRepository.deleteList(id)
            settingsRepository.setTodoHidden(TodoTiles.list(id), false)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TakeYourBrainApp).container
                TodoViewModel(
                    container.taskRepository, container.settingsRepository,
                    container.shoppingRepository, container.focusRepository, container.plannerRepository,
                )
            }
        }
    }
}
