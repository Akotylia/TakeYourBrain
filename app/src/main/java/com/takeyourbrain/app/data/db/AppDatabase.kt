package com.takeyourbrain.app.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * База данных приложения.
 * При каждом изменении таблиц увеличиваем version и добавляем миграцию,
 * чтобы не потерять уже созданные правила.
 * Версия 2: добавлена таблица пропусков (passes).
 * Версия 3: добавлена таблица срабатываний блокировки (block_events).
 * Версия 4: лимит отдельно на выходные, ожидание снятия полной блокировки, банк времени.
 * Версия 5: задачи ежедневника (tasks).
 * Версия 6: списки покупок (shopping_lists, shopping_items, shopping_history).
 * Версия 7: итоги дней для серии (по ней растёт дерево) (day_results).
 * Версия 8: блокировка частей приложения (app_rules.blockedElements, например YouTube Shorts).
 * Версия 9: порядок задач, который задаёт пользователь (tasks.position).
 * Версия 10: "Ч/б режим" — чёрно-белый экран вместо блокировки (app_rules.grayscaleOnLimit).
 * Версия 11: списки задач с любым названием (task_lists, tasks.listId); старые задачи — в первом списке.
 * Версия 12: ежедневник (planner_items, planner_marks).
 */
@Database(
    entities = [
        AppRule::class, ScheduleInterval::class, Pass::class, BlockEvent::class,
        BankTx::class, LimitSnapshot::class, BankSession::class, Task::class,
        ShoppingList::class, ShoppingItem::class, ShoppingHistory::class, DayResult::class, TaskList::class,
        PlannerItem::class, PlannerMark::class,
    ],
    version = 12,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4, spec = AppDatabase.Migration3To4::class),
        AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9), AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11, spec = AppDatabase.Migration10To11::class),
        AutoMigration(from = 11, to = 12),
    ],
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun ruleDao(): RuleDao

    abstract fun passDao(): PassDao

    abstract fun blockEventDao(): BlockEventDao

    abstract fun bankDao(): BankDao

    abstract fun taskDao(): TaskDao

    abstract fun shoppingDao(): ShoppingDao

    abstract fun dayResultDao(): DayResultDao

    abstract fun plannerDao(): PlannerDao

    /** Раньше лимит был один на все дни — теперь он же становится лимитом и на выходные. */
    class Migration3To4 : AutoMigrationSpec {
        override fun onPostMigrate(connection: SQLiteConnection) {
            connection.execSQL("UPDATE app_rules SET weekendLimitMinutes = dailyLimitMinutes")
        }
    }

    /** Появились списки задач: все прежние задачи попадают в первый список (tasks.listId = 1 по умолчанию). */
    class Migration10To11 : AutoMigrationSpec {
        override fun onPostMigrate(connection: SQLiteConnection) {
            connection.execSQL(INSERT_DEFAULT_LIST)
        }
    }

    companion object {
        /** Первый список задач (без имени — на экране он "Задачи"). */
        private const val INSERT_DEFAULT_LIST =
            "INSERT OR IGNORE INTO task_lists (id, name, createdAt) VALUES (1, '', CAST(strftime('%s','now') AS INTEGER) * 1000)"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "take_your_brain.db")
                // Новая база (первая установка) — сразу с первым списком задач
                .addCallback(object : Callback() {
                    override fun onCreate(connection: SQLiteConnection) {
                        connection.execSQL(INSERT_DEFAULT_LIST)
                    }
                })
                .build()
    }
}
