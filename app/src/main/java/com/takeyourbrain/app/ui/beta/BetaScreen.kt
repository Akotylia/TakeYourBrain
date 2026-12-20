package com.takeyourbrain.app.ui.beta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.takeyourbrain.app.R
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.data.RulesRepository
import com.takeyourbrain.app.data.SettingsRepository
import com.takeyourbrain.app.service.Grayscale
import com.takeyourbrain.app.ui.common.AppAlertDialog
import com.takeyourbrain.app.ui.common.CardShape
import com.takeyourbrain.app.ui.common.SettingsRow
import com.takeyourbrain.app.ui.common.clearTopBarColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Что показывает экран бета-функций. */
data class BetaUiState(
    val grayscale: Boolean = false,
    val grayscaleRules: Int = 0, // сколько правил сейчас с ч/б режимом
)

class BetaViewModel(
    private val settingsRepository: SettingsRepository,
    private val rulesRepository: RulesRepository,
) : ViewModel() {

    val state: StateFlow<BetaUiState> = combine(settingsRepository.betaGrayscale, rulesRepository.rules) { on, rules ->
        BetaUiState(grayscale = on, grayscaleRules = rules.values.count { it.rule.grayscaleMode })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BetaUiState())

    fun setGrayscale(on: Boolean) {
        viewModelScope.launch {
            if (!on) rulesRepository.turnOffGrayscaleEverywhere()
            settingsRepository.setBetaGrayscale(on)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TakeYourBrainApp).container
                BetaViewModel(container.settingsRepository, container.rulesRepository)
            }
        }
    }
}

/**
 * "Бета-функции" (Настройки → Дополнительно): то, что работает не на всех телефонах или требует
 * особых шагов. Пока здесь один пункт — "Ч/б режим" и выдача разрешения для него.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BetaScreen(
    onBack: () -> Unit,
    viewModel: BetaViewModel = viewModel(factory = BetaViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Grayscale.isAllowed(context)) }
    var confirmOff by remember { mutableStateOf(false) }
    // Разрешение могли выдать с компьютера, пока экран был открыт
    LifecycleResumeEffect(Unit) {
        allowed = Grayscale.isAllowed(context)
        onPauseOrDispose { }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = clearTopBarColors(),
                title = { Text(stringResource(R.string.beta_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.beta_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp)
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                SettingsRow(
                    icon = R.drawable.ic_theme,
                    title = stringResource(R.string.rule_grayscale),
                    subtitle = stringResource(R.string.beta_grayscale_desc),
                    onClick = {
                        when {
                            !state.grayscale -> viewModel.setGrayscale(true)
                            state.grayscaleRules > 0 -> confirmOff = true
                            else -> viewModel.setGrayscale(false)
                        }
                    },
                    trailing = { Switch(checked = state.grayscale, onCheckedChange = null) }
                )
                if (state.grayscale) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    if (allowed) {
                        SettingsRow(
                            icon = R.drawable.ic_shield,
                            title = stringResource(R.string.beta_permission_granted),
                            subtitle = stringResource(R.string.beta_permission_granted_desc)
                        )
                    } else {
                        GrayscaleGrantContent(
                            onGranted = { allowed = true },
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (confirmOff) {
        AppAlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text(stringResource(R.string.beta_grayscale_off_title)) },
            text = { Text(pluralStringResource(R.plurals.beta_grayscale_off_text, state.grayscaleRules, state.grayscaleRules)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOff = false
                    viewModel.setGrayscale(false)
                }) { Text(stringResource(R.string.beta_turn_off)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = false }) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }
}
