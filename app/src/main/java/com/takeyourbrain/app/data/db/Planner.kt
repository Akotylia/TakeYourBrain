package com.takeyourbrain.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Дело ежедневника: рутина на день ("Спортзал", "Английский"). Дни — номера дней (LocalDate.toEpochDay).
 * Без повтора дело есть только в день [day]. С повтором ([repeatMask], бит 0 = понедельник) — в эти дни недели,
 * начиная с [day] и до [endDay] включительно (null — без конца).
 */
@Entity(tableName = "planner_items")
data class PlannerItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val day: Long,
    val minuteOfDay: Int? = null,   // во сколько (минуты от полуночи), можно не указывать
    val repeatMask: Int = 0,
    val endDay: Long? = null,
    val remind: Boolean = false,    // напомнить уведомлением
    val remindMinute: Int? = null,  // во сколько напомнить (минуты от полуночи)
    val createdAt: Long,
)

/**
 * Отметка дела в конкретный день: выполнено ([skipped] = false) или убрано только из этого дня ([skipped] = true).
 */
@Entity(
    tableName = "planner_marks",
    primaryKeys = ["itemId", "day"],
    foreignKeys = [
        ForeignKey(
            entity = PlannerItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("day")],
)
data class PlannerMark(
    val itemId: Long,
    val day: Long,
    val skipped: Boolean = false,
    val at: Long,
)

@Dao
interface PlannerDao {
    @Query("SELECT * FROM planner_items")
    fun observeItems(): Flow<List<PlannerItem>>

    @Query("SELECT * FROM planner_marks")
    fun observeMarks(): Flow<List<PlannerMark>>

    @Query("SELECT * FROM planner_items")
    suspend fun items(): List<PlannerItem>

    @Query("SELECT * FROM planner_marks")
    suspend fun marks(): List<PlannerMark>

    @Query("SELECT * FROM planner_items WHERE id = :id")
    suspend fun get(id: Long): PlannerItem?

    @Insert
    suspend fun insert(item: PlannerItem): Long

    @Update
    suspend fun update(item: PlannerItem)

    @Query("DELETE FROM planner_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMark(mark: PlannerMark)

    @Query("DELETE FROM planner_marks WHERE itemId = :itemId AND day = :day")
    suspend fun deleteMark(itemId: Long, day: Long)
}
