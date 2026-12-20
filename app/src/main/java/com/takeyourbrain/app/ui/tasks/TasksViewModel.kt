package com.takeyourbrain.app.ui.tasks

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.alarms.Alarms
import com.takeyourbrain.app.data.TaskRepository
import com.takeyourbrain.app.data.db.Task
import com.takeyourbrain.app.data.db.TaskList
import com.takeyourbrain.app.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class TasksUiState(
    val isLoading: Boolean = true,
    val listName: String? = null,         // название списка; пусто — первый список без имени ("Задачи")
    val active: List<Task> = emptyList(), // в порядке, который задал пользователь
    val done: List<Task> = emptyList(),   // выполненные разовые, новые сверху
    val exactAlarms: Boolean = true,      // разрешены ли точные будильники
)

/** Один список задач (его id — в адресе экрана). */
class TasksViewModel(
    savedStateHandle: SavedStateHandle,
    private val appContext: Context,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    val listId: Long = savedStateHandle[Routes.ARG_LIST_ID] ?: TaskList.DEFAULT_ID

    private val _state = MutableStateFlow(TasksUiState())
    val state: StateFlow<TasksUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            taskRepository.tasks.collect { all ->
                val mine = all.filter { it.listId == listId }
                // Порядок задаёт пользователь (position). Пока не перетаскивал — все места 0,
                // и действует прежний порядок: сработавшие сверху, потом по времени напоминания
                val active = mine.filterNot { it.done }.sortedWith(
                    compareBy<Task> { it.position }
                        .thenByDescending { it.firedAt != null }
                        .thenBy { it.nextFireAt ?: Long.MAX_VALUE }
                        .thenByDescending { it.createdAt }
                )
                val done = mine.filter { it.done }.sortedByDescending { it.doneAt ?: 0L }
                _state.update { it.copy(isLoading = false, active = active, done = done) }
            }
        }
        viewModelScope.launch {
            taskRepository.lists.collect { lists ->
                val name = lists.firstOrNull { it.id == listId }?.name
                _state.update { it.copy(listName = name) }
            }
        }
    }

    /** Перепроверить разрешение на точные будильники (при возврате на экран). */
    fun refresh() {
        _state.update { it.copy(exactAlarms = Alarms.canScheduleExact(appContext)) }
    }

    /** Отметить/снять отметку. Для повторяющейся задачи [onNext] получит следующее напоминание. */
    fun setDone(task: Task, done: Boolean, onNext: (LocalDateTime) -> Unit) {
        viewModelScope.launch {
            taskRepository.setDone(task.id, done)?.let(onNext)
        }
    }

    /** Пользователь перетащил задачу — сохраняем новый порядок (id сверху вниз). */
    fun reorder(ids: List<Long>) {
        viewModelScope.launch { taskRepository.reorder(ids) }
    }

    fun clearDone() {
        viewModelScope.launch { taskRepository.deleteDone(listId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TakeYourBrainApp
                TasksViewModel(createSavedStateHandle(), app, app.container.taskRepository)
            }
        }
    }
}
