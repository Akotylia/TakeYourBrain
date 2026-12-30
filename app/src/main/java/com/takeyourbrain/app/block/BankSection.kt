package com.takeyourbrain.app.block

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.takeyourbrain.app.R
import com.takeyourbrain.app.data.BankRepository
import com.takeyourbrain.app.data.SettingsRepository
import com.takeyourbrain.app.ui.common.daysText
import com.takeyourbrain.app.ui.common.formatMinutes
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Банк на экране блокировки (лимит кончился). Сам банк не тратится: пока не нажали "Использовать время
 * из банка", приложение закрыто. Нельзя взять время сегодня — объясняем почему.
 */
@Composable
fun BankSection(
    packageName: String,
    bankRepository: BankRepository,
    settingsRepository: SettingsRepository,
    onOpenApp: () -> Unit,
) {
    // Остаток и потраченное сегодня; null — ещё читаем
    val bank by produceState<Pair<Int, Int>?>(null, packageName) {
        value = bankRepository.balance(packageName) to bankRepository.spentToday(packageName)
    }
    val spendDays by settingsRepository.bankSpendDays.collectAsStateWithLifecycle(initialValue = null)
    val (balance, spent) = bank ?: return
    val days = spendDays ?: return
    val spendable by produceState(0, packageName) { value = bankRepository.spendableToday(packageName) }
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) } // уже нажали — второй раз не нужно
    val text = when {
        spendable > 0 -> stringResource(R.string.bank_use_hint)
        LocalDate.now().dayOfWeek !in days && balance > 0 ->
            stringResource(R.string.bank_block_later, formatMinutes(balance), daysText(days))
        LocalDate.now().dayOfWeek in days && spent > 0 ->
            stringResource(R.string.bank_block_used, formatMinutes(spent))
        else -> return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (spendable > 0) {
            FilledTonalButton(
                onClick = {
                    opening = true
                    scope.launch {
                        bankRepository.openForToday(packageName)
                        onOpenApp()
                    }
                },
                enabled = !opening,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.bank_use_button, formatMinutes(spendable)))
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
