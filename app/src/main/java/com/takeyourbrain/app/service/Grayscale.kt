package com.takeyourbrain.app.service

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.edit

/**
 * Чёрно-белый экран через системную коррекцию цвета (режим "монохром", как в Специальных возможностях).
 * Нужно разрешение WRITE_SECURE_SETTINGS. Обычным приложениям его не дают — выдаётся один раз
 * с компьютера командой [GRANT_COMMAND] и сохраняется при обновлениях (пропадает при удалении приложения).
 *
 * Что было до нас (вдруг у человека своя коррекция цвета), запоминаем и потом возвращаем.
 * Храним в SharedPreferences, а не в DataStore: выключать нужно сразу, в том числе из onDestroy службы.
 */
object Grayscale {

    const val GRANT_COMMAND = "adb shell pm grant com.takeyourbrain.app android.permission.WRITE_SECURE_SETTINGS"

    // Системные ключи коррекции цвета (Settings.Secure, скрыты в SDK, но есть на всех Android)
    private const val KEY_ENABLED = "accessibility_display_daltonizer_enabled"
    private const val KEY_MODE = "accessibility_display_daltonizer"
    private const val MODE_MONOCHROME = 0

    // Наши записи: включили ли мы ч/б и что было до этого
    private const val PREFS = "grayscale"
    private const val P_ON = "on"
    private const val P_PREV_ENABLED = "prev_enabled"
    private const val P_PREV_MODE = "prev_mode"

    /** Выдано ли разрешение менять системные настройки. */
    fun isAllowed(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Сделать экран чёрно-белым. false — не получилось (нет разрешения). */
    fun turnOn(context: Context): Boolean {
        if (!isAllowed(context)) return false
        val prefs = prefs(context)
        if (prefs.getBoolean(P_ON, false)) return true // уже включили мы
        val resolver = context.contentResolver
        val prevEnabled = readInt(resolver, KEY_ENABLED, 0)
        val prevMode = readInt(resolver, KEY_MODE, -1)
        // Человек сам включил чёрно-белый режим — не трогаем и потом не выключаем
        if (prevEnabled == 1 && prevMode == MODE_MONOCHROME) return true
        // Сначала запоминаем, что было, — даже если процесс умрёт, служба при запуске всё вернёт
        prefs.edit(commit = true) {
            putBoolean(P_ON, true)
            putInt(P_PREV_ENABLED, prevEnabled)
            putInt(P_PREV_MODE, prevMode)
        }
        return try {
            Settings.Secure.putInt(resolver, KEY_MODE, MODE_MONOCHROME)
            Settings.Secure.putInt(resolver, KEY_ENABLED, 1)
            true
        } catch (_: SecurityException) {
            prefs.edit(commit = true) { putBoolean(P_ON, false) }
            false
        }
    }

    /** Вернуть цвета, как было до нас. Если включали не мы — ничего не делаем. */
    fun turnOff(context: Context) {
        val prefs = prefs(context)
        if (!prefs.getBoolean(P_ON, false)) return
        val resolver = context.contentResolver
        val prevEnabled = prefs.getInt(P_PREV_ENABLED, 0)
        val prevMode = prefs.getInt(P_PREV_MODE, -1)
        try {
            if (prevEnabled == 1) {
                // У человека была своя коррекция цвета — возвращаем её режим
                if (prevMode >= 0) Settings.Secure.putInt(resolver, KEY_MODE, prevMode)
                Settings.Secure.putInt(resolver, KEY_ENABLED, 1)
            } else {
                Settings.Secure.putInt(resolver, KEY_ENABLED, 0)
                if (prevMode >= 0) Settings.Secure.putInt(resolver, KEY_MODE, prevMode)
            }
        } catch (_: SecurityException) {
            // Разрешение отозвали — изменить уже ничего нельзя
        }
        prefs.edit(commit = true) { putBoolean(P_ON, false) }
    }

    private fun readInt(resolver: ContentResolver, key: String, default: Int): Int =
        try {
            Settings.Secure.getInt(resolver, key, default)
        } catch (_: SecurityException) {
            default
        }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
