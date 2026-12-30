package com.takeyourbrain.app.ui.bank

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.data.AppsRepository
import com.takeyourbrain.app.data.BankRepository
import com.takeyourbrain.app.data.PinRepository
import com.takeyourbrain.app.data.RulesRepository
import com.takeyourbrain.app.data.SettingsRepository
import com.takeyourbrain.app.data.db.BankTx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** Счёт одного приложения. */
data class BankAccount(
    val packageName: String,
    val label: String,
    val icon: Bitmap?,
    val balance: Int,
    val usable: Boolean, // у правила есть экран блокировки по лимиту (не "Ч/б режим" и не полная блокировка)
    val opened: Boolean, // банк включён на сегодня
)

/** Операция в истории с названием приложения. */
data class BankHistoryItem(val tx: BankTx, val label: String)

data class BankUiState(
    val isLoading: Boolean = true,
    val accounts: List<BankAccount> = emptyList(),
    val history: List<BankHistoryItem> = emptyList(),
    val cap: Int = SettingsRepository.DEFAULT_BANK_CAP,
    val spendDays: Set<DayOfWeek> = emptySet(),
    val showIntro: Boolean = false, // "Как это работает" открытым — только при первом открытии банка
) {
    /** Всё накопленное время, минут (для наливающегося мозга). */
    val total: Int get() = accounts.sumOf { it.balance.coerceAtLeast(0) }
}

class BankViewModel(
    private val bankRepository: BankRepository,
    private val rulesRepository: RulesRepository,
    private val appsRepository: AppsRepository,
    private val settingsRepository: SettingsRepository,
    private val pinRepository: PinRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BankUiState())
    val state: StateFlow<BankUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Сначала начисляем всё, что накопилось за прошедшие дни
            bankRepository.settle()
            combine(
                bankRepository.balances, bankRepository.recentTx, rulesRepository.rules, bankRepository.openedToday
            ) { balances, history, rules, opened ->
                // Счета: приложения с лимитом и те, у кого остались минуты
                val withLimit = rules.values
                    .filter { it.rule.weekdayLimitMinutes != null || it.rule.weekendLimitMinutes != null }
                    .map { it.rule.packageName }
                val packages = (withLimit + balances.filterValues { it != 0 }.keys).distinct()
                // Удалённые с телефона приложения не показываем (их счёт вернётся, если приложение поставить снова)
                val accounts = packages.mapNotNull { pkg ->
                    val app = appsRepository.getApp(pkg) ?: return@mapNotNull null
                    val rule = rules[pkg]?.rule
                    BankAccount(
                        pkg, app.label, app.icon, balances[pkg] ?: 0,
                        usable = rule != null && !rule.grayscaleMode && !rule.fullBlock,
                        opened = pkg in opened
                    )
                }.sortedWith(compareByDescending<BankAccount> { it.balance }.thenBy { it.label.lowercase() })
                val labels = accounts.associate { it.packageName to it.label }
                val items = history.mapNotNull { tx ->
                    val label = labels[tx.packageName] ?: appsRepository.getApp(tx.packageName)?.label
                    label?.let { BankHistoryItem(tx, it) }
                }
                accounts to items
            }.collect { (accounts, items) ->
                _state.update { it.copy(isLoading = false, accounts = accounts, history = items) }
            }
        }
        viewModelScope.launch {
            // Первый раз показываем объяснение и сразу запоминаем: в следующий раз оно будет за "ⓘ"
            if (!settingsRepository.bankIntroSeen.first()) {
                _state.update { it.copy(showIntro = true) }
                settingsRepository.setBankIntroSeen()
            }
        }
        viewModelScope.launch {
            settingsRepository.bankCap.collect { cap -> _state.update { it.copy(cap = cap) } }
        }
        viewModelScope.launch {
            settingsRepository.bankSpendDays.collect { days -> _state.update { it.copy(spendDays = days) } }
        }
    }

    /** Включить или выключить банк приложения на сегодня. PIN не нужен: это честно накопленное время. */
    fun setOpened(packageName: String, on: Boolean) {
        viewModelScope.launch {
            if (on) bankRepository.openForToday(packageName) else bankRepository.closeForToday(packageName)
        }
    }

    /** Дни трат меняем только после PIN: они влияют на силу защиты. */
    fun setSpendDays(days: Set<DayOfWeek>) {
        viewModelScope.launch { settingsRepository.setBankSpendDays(days) }
    }

    suspend fun checkPin(pin: String) = pinRepository.check(pin)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TakeYourBrainApp).container
                BankViewModel(c.bankRepository, c.rulesRepository, c.appsRepository, c.settingsRepository, c.pinRepository)
            }
        }
    }
}
