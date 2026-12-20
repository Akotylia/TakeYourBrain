package com.takeyourbrain.app.ui.profile

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.takeyourbrain.app.R
import com.takeyourbrain.app.ui.common.clearTopBarColors
import com.takeyourbrain.app.ui.common.formatMinutes
import com.takeyourbrain.app.ui.navigation.LocalBottomBarSpace

/** Вкладка "Профиль": дерево и монеты сверху, ниже — банк, статистика, настройки. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onOpenBank: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var shopOpen by remember { mutableStateOf(false) }
    // Купили час — короткое сообщение и закрыть шторку
    state.bought?.let { bought ->
        val text = stringResource(R.string.shop_done, formatMinutes(bought.minutes), bought.label)
        LaunchedEffect(bought) {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            shopOpen = false
            viewModel.boughtShown()
        }
    }
    if (shopOpen) {
        CoinShopSheet(
            coins = state.coins,
            apps = state.shopApps,
            onBuy = viewModel::buyBankHour,
            onDismiss = { shopOpen = false }
        )
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(colors = clearTopBarColors(), title = { Text(stringResource(R.string.nav_profile)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TreeCard(state.streak, state.coins, onSpend = {
                viewModel.loadShop()
                shopOpen = true
            })
            // Пункты одной группой: общая карточка, внутри строки
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    ProfileRow(
                        icon = R.drawable.ic_bank,
                        title = stringResource(R.string.bank_title),
                        subtitle = stringResource(R.string.profile_bank_desc, formatMinutes(state.bankTotal)),
                        onClick = onOpenBank
                    )
                    ProfileRow(
                        icon = R.drawable.ic_stats,
                        title = stringResource(R.string.nav_stats),
                        subtitle = stringResource(R.string.profile_stats_desc),
                        onClick = onOpenStats
                    )
                    ProfileRow(
                        icon = R.drawable.ic_settings,
                        title = stringResource(R.string.nav_settings),
                        subtitle = stringResource(R.string.profile_settings_desc),
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }
}

/** Строка профиля: иконка в скруглённом квадрате, название, пояснение, стрелка. */
@Composable
private fun ProfileRow(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    // Фон даёт карточка вокруг строки
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
}
