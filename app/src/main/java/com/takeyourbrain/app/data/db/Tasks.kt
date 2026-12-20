package com.takeyourbrain.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Вид напоминания у задачи. */
enum class ReminderType { NONE, ONCE, INTERVAL, WEEKLY, MONTHLY }

/**
 * Список задач — плитка на вкладке "Дела". Название любое ("Заметки по игре", "Гардероб").
 * Первый список ([DEFAULT_ID]) создаётся сам; пока его не переименовали, имя пустое и на экране он "Задачи".
 */
@Entity(tableName = "task_lists")
data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
) {
    companion object {
        const val DEFAULT_ID = 1L
    }
}

/**
 * Задача ежедневника. Правило напоминания хранится в отдельных колонках (какие нужны — зависит от типа).
 * Время — в миллисекундах (как System.currentTimeMillis).
 */
@Entity(tableName = "tasks", indices = [Index("nextFireAt"), Index("listId")])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val createdAt: Long,
    val done: Boolean = false,       // разовая задача выполнена
    val doneAt: Long? = null,
    val lastDoneAt: Long? = null,    // повторяющуюся отмечали выполненной в последний раз
    // Правило напоминания
    val reminderType: ReminderType = ReminderType.NONE,
    val onceAt: Long? = null,             // ONCE
    val intervalMinutes: Int? = null,     // INTERVAL
    val intervalFrom: Long? = null,       // INTERVAL: первый раз
    val intervalFromDone: Boolean = false, // INTERVAL: отсчёт от выполнения
    val weekDaysMask: Int = 0,            // WEEKLY: бит 0 — понедельник
    val minuteOfDay: Int? = null,         // WEEKLY, MONTHLY: время (минуты от полуночи)
    val dayOfMonth: Int? = null,          // MONTHLY
    // Расписание срабатываний
    val occurrenceAt: Long? = null,  // следующее срабатывание по правилу (без учёта тихих часов)
    val snoozedUntil: Long? = null,  // отложено до этого момента
    val firedAt: Long? = null,       // напоминание сработало и ждёт "Готово"
    val nextFireAt: Long? = null,    // когда прозвонит будильник (с тихими часами и "отложить")
    // Место в списке (меньше — выше). Пользователь меняет его, перетаскивая задачу
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    // В каком списке задача (task_lists.id). Задачи до версии 2.0 — в первом списке
    @ColumnInfo(defaultValue = "1") val listId: Long = TaskList.DEFAULT_ID,
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks")
    fun observeAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    /** Задачи, у которых что-то запланировано или есть правило. */
    @Query("SELECT * FROM tasks WHERE done = 0")
    suspend fun getActive(): List<Task>

    @Query("SELECT MIN(nextFireAt) FROM tasks WHERE nextFireAt IS NOT NULL")
    suspend fun earliestFireAt(): Long?

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    /** Самое верхнее место в списке (новая задача встаёт выше него). */
    @Query("SELECT COALESCE(MIN(position), 0) FROM tasks WHERE listId = :listId")
    suspend fun minPosition(listId: Long): Int

    @Query("UPDATE tasks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    /** Новый порядок: задачи [ids] получают места 0, 1, 2… */
    @Transaction
    suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setPosition(id, index) }
    }

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM tasks WHERE done = 1 AND listId = :listId")
    suspend fun deleteDone(listId: Long)

    // Списки задач

    @Query("SELECT * FROM task_lists ORDER BY id")
    fun observeLists(): Flow<List<TaskList>>

    @Query("SELECT * FROM task_lists WHERE id = :id")
    suspend fun getList(id: Long): TaskList?

    @Insert
    suspend fun insertList(list: TaskList): Long

    @Query("UPDATE task_lists SET name = :name WHERE id = :id")
    suspend fun renameList(id: Long, name: String)

    @Query("SELECT id FROM tasks WHERE listId = :listId")
    suspend fun taskIdsInList(listId: Long): List<Long>

    @Query("DELETE FROM tasks WHERE listId = :listId")
    suspend fun deleteTasksInList(listId: Long)

    @Query("DELETE FROM task_lists WHERE id = :id")
    suspend fun deleteListRow(id: Long)

    /** Удалить список вместе со всеми его задачами. */
    @Transaction
    suspend fun deleteList(id: Long) {
        deleteTasksInList(id)
        deleteListRow(id)
    }
}
