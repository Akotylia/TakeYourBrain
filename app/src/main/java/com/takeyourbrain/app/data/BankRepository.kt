package com.takeyourbrain.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.takeyourbrain.app.data.db.BankDao
import com.takeyourbrain.app.data.db.BankTx
import com.takeyourbrain.app.data.db.BankTxReason
import com.takeyourbrain.app.data.db.LimitSnapshot
import com.takeyourbrain.app.data.db.RuleDao
import com.takeyourbrain.app.data.db.RuleWithIntervals
import com.takeyourbrain.app.domain.BankPricing
import com.takeyourbrain.app.domain.RuleEvaluator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

// Отдельный файл DataStore для банка: до какого дня уже всё начислено
private val Context.bankStore by preferencesDataStore(name = "bank")

/**
 * Банк времени: у каждого приложения с лимитом свой счёт.
 * Сэкономленное за день время начисляется на следующий день ("расчёт" — [settle]),
 * в ночь на понедельник банк сгорает (если так настроено). Сам банк не тратится: в день трат человек
 * включает его на сегодня ([openForToday]) — кнопкой на экране блокировки, в уведомлении или на вкладке "Банк".
 * Тогда после лимита служба пускает в приложение и записывает, сколько минут ушло ([setSpentToday]).
 */
class BankRepository(
    private val context: Context,
    private val dao: BankDao,
    private val ruleDao: RuleDao,
    private val usageRepository: UsageRepository,
    private val settingsRepository: SettingsRepository,
) {
    // Расчёт, траты и изменения правил не должны идти одновременно — иначе можно начислить дважды
    private val mutex = Mutex()
    private val lastSettledKey = stringPreferencesKey("last_settled_day")

    /** Балансы приложений (только у кого были операции). */
    val balances: Flow<Map<String, Int>> = dao.observeBalances().map { list -> list.associate { it.packageName to it.balance } }

    /** Последние операции для истории. */
    val recentTx: Flow<List<BankTx>> = dao.observeRecent(HISTORY_SIZE)

    /** Приложения, для которых банк включён на сегодня. */
    val openedToday: Flow<Set<String>> = context.bankStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        prefs.asMap().filter { (key, value) -> key.name.startsWith(OPEN_PREFIX) && value.toString().startsWith(today) }
            .keys.map { it.name.removePrefix(OPEN_PREFIX) }.toSet()
    }.distinctUntilChanged()

    /**
     * Включить банк приложения [packageName] до конца дня. Запоминаем, сколько времени уже прошло:
     * минуты до этого момента (например, по пропуску) из банка не вычитаются.
     */
    suspend fun openForToday(packageName: String) {
        if (spendableToday(packageName) <= 0) return
        val usedMs = usageRepository.getTodayUsage()[packageName] ?: 0L
        val baseMs = (usedMs - spentToday(packageName) * 60_000L).coerceAtLeast(0L)
        context.bankStore.edit { it[openKey(packageName)] = "${LocalDate.now()}|$baseMs" }
    }

    /** Выключить банк приложения: остаток сохраняется, после лимита приложение снова закрывается. */
    suspend fun closeForToday(packageName: String) {
        context.bankStore.edit { it.remove(openKey(packageName)) }
    }

    /** Банк включён на сегодня — с какого времени за день считать траты; null — не включён. */
    suspend fun openBaseMs(packageName: String): Long? {
        val (day, baseMs) = context.bankStore.data.first()[openKey(packageName)]?.split("|") ?: return null
        return if (day == LocalDate.now().toString()) baseMs.toLong() else null
    }

    /** Сколько минут банка можно потратить сегодня; 0 — банк пуст, не день трат или правило не для банка. */
    suspend fun spendableToday(packageName: String): Int =
        if (canSpendToday(packageName)) balance(packageName).coerceAtLeast(0) else 0

    /** Сегодня день трат, и у приложения обычное правило (у "Ч/б режима" и полной блокировки банка нет). */
    private suspend fun canSpendToday(packageName: String): Boolean {
        val rule = ruleDao.get(packageName)?.rule ?: return false
        return !rule.grayscaleMode && !rule.fullBlock &&
            LocalDate.now().dayOfWeek in settingsRepository.bankSpendDays.first()
    }

    private fun openKey(packageName: String) = stringPreferencesKey(OPEN_PREFIX + packageName)

    fun observeBalance(packageName: String): Flow<Int> = dao.observeBalance(packageName)

    /** Баланс приложения (сначала начисляем всё, что накопилось за прошедшие дни). */
    suspend fun balance(packageName: String): Int {
        settle()
        return dao.balance(packageName)
    }

    /** Начислить сэкономленное за прошедшие дни и сжечь банк, если наступил понедельник. */
    suspend fun settle() = mutex.withLock { settleLocked() }

    private suspend fun settleLocked() {
        val today = LocalDate.now()
        val store = context.bankStore
        val lastSettled = store.data.first()[lastSettledKey]?.let(LocalDate::parse)
        if (lastSettled == null) {
            // Банк только что появился: копить начинаем с сегодняшнего дня
            store.edit { it[lastSettledKey] = today.minusDays(1).toString() }
            return
        }
        // Слишком давно не считали — дальше двух месяцев назад не смотрим
        var day = maxOf(lastSettled.plusDays(1), today.minusDays(MAX_DAYS_TO_SETTLE))
        if (!day.isBefore(today)) return

        val cap = settingsRepository.bankCap.first()
        val weeklyReset = settingsRepository.bankWeeklyReset.first()
        val rules = ruleDao.getAll().associateBy { it.rule.packageName }

        while (day.isBefore(today)) {
            // Android хранит подробную статистику около недели: старше — ничего не начисляем
            if (!day.isBefore(today.minusDays(USAGE_HISTORY_DAYS))) earnFor(day, rules, cap)
            val next = day.plusDays(1)
            if (weeklyReset && next.dayOfWeek == DayOfWeek.MONDAY) expireAll(next)
            day = next
        }
        store.edit { it[lastSettledKey] = today.minusDays(1).toString() }
        dao.deleteSnapshotsBefore(today.minusDays(USAGE_HISTORY_DAYS + 1).toString())
    }

    /** Начислить за день [day] каждому приложению: лимит дня минус использованное время. */
    private suspend fun earnFor(day: LocalDate, rules: Map<String, RuleWithIntervals>, cap: Int) {
        val snapshots = dao.snapshotsFor(day.toString()).associateBy { it.packageName }
        val packages = rules.keys + snapshots.keys
        if (packages.isEmpty()) return
        val usage = usageRepository.getUsageOn(day)
        for (pkg in packages) {
            // Если правило в этот день меняли — берём снимок, иначе правило не менялось с начала дня
            val earnable = if (pkg in snapshots) {
                snapshots.getValue(pkg).earnableMinutes
            } else {
                RuleEvaluator.earnableMinutes(rules[pkg], day)
            } ?: continue
            val earned = BankPricing.dailyEarning(earnable, usage[pkg] ?: 0L, dao.balance(pkg), cap)
            if (earned > 0) {
                dao.insertTx(BankTx(packageName = pkg, time = startOf(day.plusDays(1)), amount = earned,
                    reason = BankTxReason.EARN_DAILY, day = day.toString()))
            }
        }
    }

    /** Банк сгорает: обнуляем все балансы в начале дня [monday]. */
    private suspend fun expireAll(monday: LocalDate) {
        dao.balances().filter { it.balance > 0 }.forEach {
            dao.insertTx(BankTx(packageName = it.packageName, time = startOf(monday), amount = -it.balance,
                reason = BankTxReason.EXPIRE, day = monday.toString()))
        }
    }

    /**
     * Вызывать перед каждым изменением правила ([old] → [new], null — правила нет).
     * Запоминает на сегодня меньшее из "сколько можно сэкономить" до и после изменения:
     * поднять лимит вечером ради банка не получится.
     */
    suspend fun recordRuleChange(packageName: String, old: RuleWithIntervals?, new: RuleWithIntervals?) = mutex.withLock {
        settleLocked()
        val today = LocalDate.now()
        val existing = dao.snapshot(packageName, today.toString())
        val before = if (existing != null) existing.earnableMinutes else RuleEvaluator.earnableMinutes(old, today)
        val after = RuleEvaluator.earnableMinutes(new, today)
        val combined = if (before == null || after == null) null else minOf(before, after)
        dao.upsertSnapshot(LimitSnapshot(packageName, today.toString(), combined))
    }

    /** Сколько минут банка приложение [packageName] уже потратило сегодня. */
    suspend fun spentToday(packageName: String): Int =
        -(dao.spendOn(packageName, LocalDate.now().toString())?.amount ?: 0)

    /**
     * Сколько всего минут банка есть на сегодня: уже потраченное сегодня + остаток. 0 — банк не включён.
     * Служба пускает в приложение, пока время сверх лимита не превысит это число.
     */
    suspend fun todayAllowance(packageName: String): Int {
        if (openBaseMs(packageName) == null || !canSpendToday(packageName)) return 0
        settle()
        return (dao.balance(packageName) + spentToday(packageName)).coerceAtLeast(0)
    }

    /** Записать, что сегодня из банка ушло [minutes] минут (одна запись на приложение и день, обновляется). */
    suspend fun setSpentToday(packageName: String, minutes: Int) = mutex.withLock {
        val today = LocalDate.now().toString()
        val now = System.currentTimeMillis()
        val existing = dao.spendOn(packageName, today)
        if (existing == null) {
            if (minutes > 0) {
                dao.insertTx(BankTx(packageName = packageName, time = now, amount = -minutes,
                    reason = BankTxReason.SPEND, day = today))
            }
        } else if (-existing.amount != minutes) {
            dao.updateTx(existing.id, -minutes, now)
        }
    }

    /** Положить в банк приложения до [minutes] минут (не выше потолка). Возвращает, сколько легло. */
    suspend fun addBonus(packageName: String, minutes: Int): Int = mutex.withLock {
        settleLocked()
        val cap = settingsRepository.bankCap.first()
        val added = (cap - dao.balance(packageName)).coerceIn(0, minutes)
        if (added > 0) {
            dao.insertTx(BankTx(packageName = packageName, time = System.currentTimeMillis(), amount = added,
                reason = BankTxReason.BONUS))
        }
        added
    }

    /** Сколько за промежуток [from, to) пришло в банк и сколько из него потрачено (траты минус возвраты). */
    suspend fun totalsBetween(from: Long, to: Long): Pair<Int, Int> {
        val earned = dao.sumBetween(listOf(BankTxReason.EARN_DAILY), from, to)
        val spent = -dao.sumBetween(listOf(BankTxReason.SPEND, BankTxReason.REFUND), from, to)
        return earned to spent
    }

    private fun startOf(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val OPEN_PREFIX = "open:" // ключ "open:пакет" = "дата|с какого времени считать траты"
        const val HISTORY_SIZE = 100
        const val USAGE_HISTORY_DAYS = 7L
        const val MAX_DAYS_TO_SETTLE = 60L
    }
}
