package com.takeyourbrain.app.ui.beta

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.takeyourbrain.app.R
import com.takeyourbrain.app.service.Grayscale
import com.takeyourbrain.app.service.ShizukuGrant
import com.takeyourbrain.app.ui.common.AppAlertDialog
import com.takeyourbrain.app.ui.common.ArrowLoader
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/**
 * Как выдать разрешение для ч/б режима: 1) на телефоне через Shizuku, 2) командой с компьютера.
 * [onGranted] — разрешение появилось (выдали через Shizuku или нажали "Проверить" после компьютера).
 */
@Composable
fun GrayscaleGrantContent(onGranted: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shizuku by remember { mutableStateOf(ShizukuGrant.state(context)) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    // Shizuku могли установить или запустить, пока мы были в другом приложении
    LifecycleResumeEffect(Unit) {
        shizuku = ShizukuGrant.state(context)
        if (Grayscale.isAllowed(context)) onGranted()
        onPauseOrDispose { }
    }
    // Связь с Shizuku приходит не сразу после запуска приложения — следим за ней
    DisposableEffect(Unit) {
        val received = Shizuku.OnBinderReceivedListener { shizuku = ShizukuGrant.state(context) }
        val dead = Shizuku.OnBinderDeadListener { shizuku = ShizukuGrant.state(context) }
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(dead)
        onDispose {
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
        }
    }

    fun grantNow() {
        busy = true
        failed = false
        scope.launch {
            val ok = ShizukuGrant.grant(context)
            busy = false
            if (ok) onGranted() else failed = true
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.grayscale_permission_intro))

        // Способ 1: Shizuku
        Text(
            text = stringResource(R.string.grayscale_way_shizuku),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(stringResource(R.string.grayscale_shizuku_text), style = MaterialTheme.typography.bodyMedium)
        val status = when (shizuku) {
            ShizukuGrant.State.NOT_INSTALLED -> R.string.shizuku_not_installed
            ShizukuGrant.State.NOT_RUNNING -> R.string.shizuku_not_running
            else -> R.string.shizuku_ready
        }
        Text(
            text = stringResource(status),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (busy) {
            ArrowLoader(Modifier.size(32.dp).align(Alignment.CenterHorizontally))
        } else {
            Button(
                onClick = {
                    when (shizuku) {
                        ShizukuGrant.State.NOT_INSTALLED -> ShizukuGrant.install(context)
                        ShizukuGrant.State.NOT_RUNNING -> ShizukuGrant.open(context)
                        ShizukuGrant.State.NO_PERMISSION -> ShizukuGrant.requestPermission { allowed ->
                            shizuku = ShizukuGrant.state(context)
                            if (allowed) grantNow() else failed = true
                        }
                        ShizukuGrant.State.READY -> grantNow()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val label = when (shizuku) {
                    ShizukuGrant.State.NOT_INSTALLED -> R.string.shizuku_install
                    ShizukuGrant.State.NOT_RUNNING -> R.string.shizuku_open
                    else -> R.string.shizuku_grant
                }
                Text(stringResource(label))
            }
        }
        if (failed) {
            Text(
                text = stringResource(R.string.shizuku_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Способ 2: компьютер
        Text(
            text = stringResource(R.string.grayscale_way_pc),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(stringResource(R.string.grayscale_pc_text), style = MaterialTheme.typography.bodyMedium)
        // Фон экрана (мятный), чтобы команда была видна на белой карточке
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = Grayscale.GRANT_COMMAND,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
        TextButton(
            onClick = {
                // Android 13+ сам показывает, что текст скопирован
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText("adb", Grayscale.GRANT_COMMAND))
            },
            modifier = Modifier.align(Alignment.End)
        ) { Text(stringResource(R.string.grayscale_copy)) }
        Text(stringResource(R.string.grayscale_permission_after), style = MaterialTheme.typography.bodySmall)
    }
}

/** То же в окне — из экрана правила, когда включают ч/б режим без разрешения. */
@Composable
fun GrayscalePermissionDialog(onGranted: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var notYet by remember { mutableStateOf(false) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_theme), contentDescription = null) },
        title = { Text(stringResource(R.string.grayscale_permission_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                GrayscaleGrantContent(onGranted = onGranted)
                if (notYet) {
                    Text(
                        text = stringResource(R.string.grayscale_not_yet),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (Grayscale.isAllowed(context)) onGranted() else notYet = true }) {
                Text(stringResource(R.string.grayscale_check))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}
