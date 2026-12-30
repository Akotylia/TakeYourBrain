package com.takeyourbrain.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.takeyourbrain.app.data.db.BankDao
import com.takeyourbrain.app.data.db.DayResult
import com.takeyourbrain.app.data.db.DayResultDao
import com.takeyourbrain.app.data.db.PassDao
import com.takeyourbrain.app.data.db.RuleDao
import com.takeyourbrain.app.domain.DayStatus
import com.takeyourbrain.app.domain.Streak
import com.takeyourbrain.app.domain.Tree
import com.takeyourbrain.app.widget.StreakWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

// Отдельный файл DataStore для серии: до какого дня уже подведены итоги
private val Context.streakStore by preferencesDataStore(name = "streak")

/**
 * Серия и дерево: [current] — дней подряд без срывов (с сегодняшним, если сегодня чисто), [best] — рекорд,
 * [today] — как идёт сегодня, [treeStage] — стадия дерева 0..7, [coins] — монеты, [trees] — сколько деревьев выросло всего.
 */
data class StreakInfo(
    val current: Int,
    val best: Int,
    val today: DayStatus,
    val treeStage: Int = 0,
    val coins: Int = 0,
    val trees: Int = 0,
)

/**
 * Серия дней без превышения лимитов и дерево, которое за неё растёт (монеты за выросшие деревья). Итоги прошедших дней подводятся "лениво" ([settle]) и хранятся в базе,
 * сегодняшний день считается на лету.
 */
class StreakRepository(
    private val context: Context,
    private val dao: DayResultDao,
    private val ruleDao: RuleDao,
    private val passDao: PassDao,
    private val bankDao: BankDao,
    private val usageRepository: UsageRepository,
) {
    private val mutex = Mutex()
    private val lastDayKey = stringPreferencesKey("last_day")
    private val forgiveUntilKey = stringPreferencesKey("forgive_over_until") // до этого дня превышение не обрывает серию (2.1)
    private val rewardedKey = intPreferencesKey("trees_rewarded") // сколько деревьев нынешней серии уже дали монеты
    private val coinsKey = intPreferencesKey("coins")
    private val treesKey = intPreferencesKey("trees_total")
    private val celebrateKey = intPreferencesKey("celebrate_trees") // выросли, но праздник ещё не показан

    /** Монеты (за выросшие деревья). */
    val coins: Flow<Int> = context.streakStore.data.map { it[coinsKey] ?: 0 }

    /** Итоги прошедших дней, от старых к новым. */
    val pastDays: Flow<List<DayStatus>> = dao.observeAll().map { list -> list.map { it.status } }

    /** Подвести итоги прошедших дней, которые ещё не посчитаны. */
    suspend fun settle() = mutex.withLock {
        val today = LocalDate.now()
        val store = context.streakStore
        val lastDay = store.data.first()[lastDayKey]?.let(LocalDate::parse)
        if (lastDay == null) {
            // Серия только появилась: считаем с сегодняшнего дня
            store.edit {
                it[lastDayKey] = today.minusDays(1).toString()
                it[forgiveUntilKey] = today.minusDays(1).toString() // новая установка — прощать нечего
            }
            return@withLock
        }
        // Первый запуск после обновления до 2.1: время теперь считается верно, прошлые ошибки серию не обрывают
        if (store.data.first()[forgiveUntilKey] == null) store.edit { it[forgiveUntilKey] = today.toString() }
        var day = lastDay.plusDays(1)
        while (day.isBefore(today)) {
            // Android помнит время около недели: более старые дни посчитать нельзя — они нейтральные
            val status = if (day.isBefore(today.minusDays(USAGE_HISTORY_DAYS))) DayStatus.NEUTRAL else statusOf(day)
            dao.upsert(DayResult(day.toString(), status))
            day = day.plusDays(1)
        }
        store.edit { it[lastDayKey] = today.minusDays(1).toString() }
    }

    /**
     * Серия и дерево вместе с сегодняшним днём (сначала подводит итоги прошедших).
     * Выросло новое дерево — сразу начисляет монеты и запоминает, что надо показать праздник.
     */
    suspend fun info(): StreakInfo {
        settle()
        val past = pastDays.first()
        val today = statusOf(LocalDate.now())
        val current = Streak.current(past, today)
        val growth = Tree.growth(past, today)
        val prefs = mutex.withLock {
            context.streakStore.edit { p ->
                val rewarded = Tree.rewardedAfter(growth, p[rewardedKey] ?: 0)
                val grown = Tree.newTrees(growth, rewarded)
                if (grown > 0) {
                    p[coinsKey] = (p[coinsKey] ?: 0) + grown * Tree.COINS_PER_TREE
                    p[treesKey] = (p[treesKey] ?: 0) + grown
                    p[celebrateKey] = (p[celebrateKey] ?: 0) + grown
                }
                p[rewardedKey] = rewarded + grown
            }
        }
        val stage = Tree.stage(growth)
        StreakWidget.show(context, current, stage)
        return StreakInfo(
            current = current,
            best = Streak.best(past, today),
            today = today,
            treeStage = stage,
            coins = prefs[coinsKey] ?: 0,
            trees = prefs[treesKey] ?: 0,
        )
    }

    /** Сколько выросших деревьев ещё не отпраздновали (и сбросить счётчик). */
    suspend fun takeCelebration(): Int {
        var count = 0
        context.streakStore.edit { p ->
            count = p[celebrateKey] ?: 0
            p.remove(celebrateKey)
        }
        return count
    }

    /** Потратить [amount] монет. false — не хватает. */
    suspend fun spendCoins(amount: Int): Boolean = mutex.withLock {
        var ok = false
        context.streakStore.edit { p ->
            val have = p[coinsKey] ?: 0
            ok = have >= amount
            if (ok) p[coinsKey] = have - amount
        }
        ok
    }

    /** Вернуть монеты, если купить не вышло (банк оказался полон). */
    suspend fun refundCoins(amount: Int) = mutex.withLock {
        context.streakStore.edit { p -> p[coinsKey] = (p[coinsKey] ?: 0) + amount }
    }

    /** Итог дня [day]: лимиты по нынешним правилам, время, траты банка и пропуски за этот день. */
    private suspend fun statusOf(day: LocalDate): DayStatus {
        val rules = ruleDao.getAll()
        val limits = rules.filterNot { it.rule.fullBlock }
            .mapNotNull { r -> r.rule.limitOn(day)?.let { r.rule.packageName to it } }
            .toMap()
        val forgiveUntil = context.streakStore.data.first()[forgiveUntilKey]?.let(LocalDate::parse)
        val from = startOf(day)
        val to = startOf(day.plusDays(1))
        return Streak.dayStatus(
            hasRules = rules.isNotEmpty(),
            limits = limits,
            usageMs = if (limits.isEmpty()) emptyMap() else usageRepository.getUsageOn(day),
            bankSpent = bankDao.spentBetween(from, to).associate { it.packageName to it.balance },
            passes = passDao.countBetween(from, to),
            forgiveOver = forgiveUntil != null && !day.isAfter(forgiveUntil),
        )
    }

    private fun startOf(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val USAGE_HISTORY_DAYS = 7L
    }
}
