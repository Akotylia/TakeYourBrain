package com.takeyourbrain.app.ui.profile

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.data.AppsRepository
import com.takeyourbrain.app.data.BankRepository
import com.takeyourbrain.app.data.RulesRepository
import com.takeyourbrain.app.data.SettingsRepository
import com.takeyourbrain.app.data.StreakInfo
import com.takeyourbrain.app.data.StreakRepository
import com.takeyourbrain.app.domain.Tree
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val streak: StreakInfo? = null, // null — ещё считается
    val bankTotal: Int = 0,         // минут во всех счетах банка (у установленных приложений)
    val coins: Int = 0,
    val shopApps: List<ShopApp>? = null, // приложения, в банк которых можно купить час (null — ещё не загружены)
    val bought: Bought? = null,          // только что купили час — показать сообщение
)

/** Приложение в окне покупки: [room] — сколько минут из часа влезет до потолка банка. */
data class ShopApp(val packageName: String, val label: String, val icon: Bitmap, val room: Int)

/** Покупка удалась: [minutes] минут легло в банк приложения [label]. */
data class Bought(val minutes: Int, val label: String)

class ProfileViewModel(
    private val streakRepository: StreakRepository,
    private val bankRepository: BankRepository,
    private val appsRepository: AppsRepository,
    private val rulesRepository: RulesRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            bankRepository.balances.collect { balances ->
                // Как на экране банка: удалённые с телефона приложения не считаем
                val total = balances.filter { (pkg, minutes) -> minutes > 0 && appsRepository.getApp(pkg) != null }.values.sum()
                _state.update { it.copy(bankTotal = total) }
            }
        }
        viewModelScope.launch {
            streakRepository.coins.collect { coins -> _state.update { it.copy(coins = coins) } }
        }
    }

    /** Список приложений для "+1 час в банк": есть лимит, банк для них работает (не ч/б, не полная блокировка). */
    fun loadShop() {
        viewModelScope.launch {
            bankRepository.settle()
            val cap = settingsRepository.bankCap.first()
            val balances = bankRepository.balances.first()
            val apps = rulesRepository.rules.first().values
                .map { it.rule }
                .filter { (it.weekdayLimitMinutes != null || it.weekendLimitMinutes != null) && !it.grayscaleMode && !it.fullBlock }
                .mapNotNull { rule ->
                    val app = appsRepository.getApp(rule.packageName) ?: return@mapNotNull null
                    val room = (cap - (balances[rule.packageName] ?: 0)).coerceIn(0, Tree.BANK_HOUR_MINUTES)
                    ShopApp(app.packageName, app.label, app.icon, room)
                }
                .sortedBy { it.label.lowercase() }
            _state.update { it.copy(shopApps = apps) }
        }
    }

    /** Купить час в банк приложения [app] за монеты. Монеты берём, только если в банк что-то легло. */
    fun buyBankHour(app: ShopApp) {
        viewModelScope.launch {
            if (!streakRepository.spendCoins(Tree.BANK_HOUR_PRICE)) return@launch
            val added = bankRepository.addBonus(app.packageName, Tree.BANK_HOUR_MINUTES)
            if (added == 0) {
                streakRepository.refundCoins(Tree.BANK_HOUR_PRICE)
                return@launch
            }
            _state.update { it.copy(bought = Bought(added, app.label)) }
            loadShop()
        }
    }

    /** Сообщение о покупке показано. */
    fun boughtShown() = _state.update { it.copy(bought = null) }

    /** Пересчитать серию (при каждом открытии: за это время мог наступить новый день). */
    fun refresh() {
        viewModelScope.launch {
            val info = streakRepository.info()
            _state.update { it.copy(streak = info) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TakeYourBrainApp).container
                ProfileViewModel(c.streakRepository, c.bankRepository, c.appsRepository, c.rulesRepository, c.settingsRepository)
            }
        }
    }
}
