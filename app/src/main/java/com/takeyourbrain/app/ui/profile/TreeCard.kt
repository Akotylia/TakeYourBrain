package com.takeyourbrain.app.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.takeyourbrain.app.R
import com.takeyourbrain.app.data.StreakInfo
import com.takeyourbrain.app.domain.DayStatus
import com.takeyourbrain.app.domain.Tree
import com.takeyourbrain.app.ui.common.DialogBlurBehind
import com.takeyourbrain.app.ui.common.GrowingTree
import com.takeyourbrain.app.ui.common.formatMinutes

/** Дерево серии: как выросло, серия и рекорд, как идёт сегодня; ниже — монеты и "Потратить". */
@Composable
fun TreeCard(streak: StreakInfo?, coins: Int, onSpend: () -> Unit) {
    val stage = streak?.treeStage ?: 0
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GrowingTree(stage = stage, modifier = Modifier.size(96.dp))
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(R.string.tree_title), style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = when (stage) {
                            0 -> stringResource(R.string.tree_seed)
                            Tree.GROW_DAYS -> stringResource(R.string.tree_grown)
                            else -> stringResource(R.string.tree_growing, stage, Tree.GROW_DAYS)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (streak != null) {
                        val days = pluralStringResource(R.plurals.streak_days, streak.current, streak.current)
                        Text(
                            text = stringResource(R.string.streak_title) + ": " + days,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        if (streak.best > 0) {
                            Text(
                                text = pluralStringResource(R.plurals.streak_best, streak.best, streak.best),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (streak != null) {
                Text(
                    text = stringResource(
                        when (streak.today) {
                            DayStatus.CLEAN -> R.string.streak_today_clean
                            DayStatus.BROKEN -> R.string.streak_today_broken
                            DayStatus.NEUTRAL -> R.string.streak_today_neutral
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            // Монеты
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Icon(painterResource(R.drawable.ic_coin), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = pluralStringResource(R.plurals.coins_count, coins, coins),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = onSpend) { Text(stringResource(R.string.coins_spend)) }
            }
        }
    }
}

/**
 * Шторка "Монеты": на что потратить. "+1 час в банк" — дальше выбор приложения,
 * "2 недели Pro" — пока недоступно (появится вместе с оплатой).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoinShopSheet(
    coins: Int,
    apps: List<ShopApp>?,
    onBuy: (ShopApp) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickApp by remember { mutableStateOf(false) }
    val enough = coins >= Tree.BANK_HOUR_PRICE
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        DialogBlurBehind()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!pickApp) {
                Text(stringResource(R.string.shop_title), style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_coin), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(pluralStringResource(R.plurals.coins_count, coins, coins), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = stringResource(
                        R.string.shop_text,
                        pluralStringResource(R.plurals.coins_count, Tree.COINS_PER_TREE, Tree.COINS_PER_TREE)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val hourPrice = pluralStringResource(R.plurals.coins_count, Tree.BANK_HOUR_PRICE, Tree.BANK_HOUR_PRICE)
                ShopOption(
                    icon = R.drawable.ic_bank,
                    title = stringResource(R.string.shop_bank_hour),
                    subtitle = if (enough) stringResource(R.string.shop_bank_hour_desc, hourPrice)
                    else stringResource(R.string.shop_not_enough, hourPrice),
                    enabled = enough,
                    onClick = { pickApp = true }
                )
                val proPrice = pluralStringResource(R.plurals.coins_count, Tree.PRO_PRICE, Tree.PRO_PRICE)
                ShopOption(
                    icon = R.drawable.ic_shield,
                    title = stringResource(R.string.shop_pro),
                    subtitle = stringResource(R.string.shop_pro_desc, proPrice),
                    enabled = false,
                    onClick = {}
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { pickApp = false }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                    Text(stringResource(R.string.shop_pick_app), style = MaterialTheme.typography.titleLarge)
                }
                when {
                    apps == null -> Unit
                    apps.isEmpty() -> Text(
                        text = stringResource(R.string.shop_no_apps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> apps.forEach { app ->
                        ShopAppRow(app = app, enabled = enough && app.room > 0, onClick = { onBuy(app) })
                    }
                }
            }
        }
    }
}

/** Вариант покупки: иконка, название, цена/пояснение. */
@Composable
private fun ShopOption(@DrawableRes icon: Int, title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Приложение в выборе: сколько минут добавится или "Банк полон". */
@Composable
private fun ShopAppRow(app: ShopApp, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 8.dp)
    ) {
        Image(app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(app.label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (app.room > 0) stringResource(R.string.shop_will_add, formatMinutes(app.room))
                else stringResource(R.string.shop_bank_full),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
