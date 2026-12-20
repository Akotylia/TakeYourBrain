package com.takeyourbrain.app.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

/**
 * Выдача разрешения WRITE_SECURE_SETTINGS (для [Grayscale]) через приложение Shizuku — без компьютера.
 * Shizuku запускается через "Отладку по Wi-Fi" и выполняет команды с правами adb. Мы один раз просим его
 * выполнить `pm grant`, дальше Shizuku не нужен: разрешение остаётся после перезагрузки и обновлений.
 */
object ShizukuGrant {

    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 42
    private const val SITE = "https://shizuku.rikka.app/"

    enum class State {
        NOT_INSTALLED, // Shizuku не установлен
        NOT_RUNNING,   // установлен, но не запущен (или слишком старый)
        NO_PERMISSION, // запущен, но нам ещё не разрешили им пользоваться
        READY,         // можно выдавать
    }

    fun state(context: Context): State {
        if (!isInstalled(context)) return State.NOT_INSTALLED
        return try {
            when {
                !Shizuku.pingBinder() || Shizuku.isPreV11() -> State.NOT_RUNNING
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> State.READY
                else -> State.NO_PERMISSION
            }
        } catch (_: RuntimeException) {
            State.NOT_RUNNING
        }
    }

    private fun isInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    /** Попросить Shizuku пустить нас (он покажет своё окно). Ответ придёт в [onResult]. */
    fun requestPermission(onResult: (Boolean) -> Unit) {
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST_CODE) return
                Shizuku.removeRequestPermissionResultListener(this)
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        try {
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: RuntimeException) {
            Shizuku.removeRequestPermissionResultListener(listener)
            onResult(false)
        }
    }

    /** Выполнить `pm grant` через Shizuku. true — разрешение теперь есть. */
    suspend fun grant(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            // Готовый Shizuku.newProcess в библиотеке закрыт, поэтому зовём сервис Shizuku напрямую
            val service = IShizukuService.Stub.asInterface(Shizuku.getBinder())
            val process = service.newProcess(
                arrayOf("pm", "grant", context.packageName, Manifest.permission.WRITE_SECURE_SETTINGS), null, null
            )
            process.waitFor()
            process.destroy()
        } catch (_: Exception) {
            // Shizuku остановился или отказал — ниже просто проверим, есть ли разрешение
        }
        Grayscale.isAllowed(context)
    }

    /** Открыть Shizuku (чтобы запустить его). */
    fun open(context: Context) {
        context.packageManager.getLaunchIntentForPackage(PACKAGE)?.let {
            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Установить Shizuku: магазин, а если его нет — сайт Shizuku. */
    fun install(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=$PACKAGE".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(market)
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, SITE.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
