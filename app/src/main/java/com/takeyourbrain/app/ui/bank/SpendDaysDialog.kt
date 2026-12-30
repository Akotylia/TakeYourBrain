package com.takeyourbrain.app.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.takeyourbrain.app.R
import com.takeyourbrain.app.data.db.AppRule
import com.takeyourbrain.app.ui.common.AppAlertDialog
import com.takeyourbrain.app.ui.common.ChoicePill
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Выбор дней, в которые можно тратить банк: быстрые варианты и отдельные дни. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpendDaysDialog(initial: Set<DayOfWeek>, onConfirm: (Set<DayOfWeek>) -> Unit, onDismiss: () -> Unit) {
    var days by remember { mutableStateOf(initial) }
    val locale = LocalConfiguration.current.locales[0]
    val allDays = DayOfWeek.entries.toSet()
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bank_spend_days)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChoicePill(stringResource(R.string.bank_days_all), days == allDays, { days = allDays }, horizontalPadding = 16.dp)
                    ChoicePill(
                        stringResource(R.string.bank_days_weekend), days == AppRule.WEEKEND, { days = AppRule.WEEKEND },
                        horizontalPadding = 16.dp
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in days
                        FilterChip(
                            selected = selected,
                            onClick = { days = if (selected) days - day else days + day },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) }) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            // Пустой набор означает "никогда" — это допустимо (банк только копится)
            TextButton(onClick = { onConfirm(days) }) { Text(stringResource(R.string.dialog_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}
