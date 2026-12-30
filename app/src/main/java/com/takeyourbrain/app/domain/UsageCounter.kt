package com.takeyourbrain.app.domain

/** Событие экрана телефона. [className] — какой именно экран (Activity) приложения. */
data class ScreenEvent(val type: Type, val time: Long, val packageName: String = "", val className: String = "") {
    enum class Type { RESUMED, PAUSED, STOPPED, SCREEN_OFF }
}

/**
 * Считает время приложений на экране по событиям системы. Чистая логика, проверяется тестами.
 *
 * Приложение на экране, пока открыт хотя бы один его экран. Когда внутри приложения один экран сменяет
 * другой, события идут так: первый PAUSED → второй RESUMED → первый STOPPED. Этот запоздалый STOPPED
 * относится к старому экрану и не должен останавливать счёт (до 2.1 останавливал, и время терялось).
 */
class UsageCounter(private val from: Long) {
    private val totals = HashMap<String, Long>()
    private val openedAt = HashMap<String, Long>()                 // приложение -> когда вышло на экран
    private val openScreens = HashMap<String, MutableSet<String>>() // приложение -> его открытые экраны
    private val waitingStop = HashMap<Pair<String, String>, Int>() // экран уже ушёл (PAUSED), его STOPPED ещё придёт
    private val seen = HashSet<String>()                           // у каких приложений уже были события

    fun add(event: ScreenEvent) {
        val pkg = event.packageName
        val screen = pkg to event.className
        when (event.type) {
            ScreenEvent.Type.RESUMED -> {
                openedAt.putIfAbsent(pkg, event.time)
                openScreens.getOrPut(pkg) { HashSet() } += event.className
                seen += pkg
            }

            ScreenEvent.Type.PAUSED -> {
                waitingStop.merge(screen, 1, Int::plus)
                // Приложение открыли ещё до начала промежутка (например, до полуночи): считаем с его начала
                if (pkg !in seen) openedAt[pkg] = from
                seen += pkg
                closeScreen(event)
            }

            ScreenEvent.Type.STOPPED -> {
                seen += pkg
                val waiting = waitingStop[screen] ?: 0
                // Обычный случай: этот экран уже посчитан при PAUSED. Без PAUSED — закрываем сейчас
                if (waiting > 0) waitingStop[screen] = waiting - 1 else closeScreen(event)
            }

            // Экран погас или телефон выключили: время дальше не идёт
            ScreenEvent.Type.SCREEN_OFF -> closeAll(event.time)
        }
    }

    /** Итог к моменту [to]: приложение, которое сейчас открыто, считается до [to]. */
    fun finish(to: Long): Map<String, Long> {
        closeAll(to)
        return totals
    }

    /** Экран ушёл; если это был последний открытый экран приложения — его сессия закончилась. */
    private fun closeScreen(event: ScreenEvent) {
        val screens = openScreens[event.packageName]
        screens?.remove(event.className)
        if (!screens.isNullOrEmpty()) return
        openedAt.remove(event.packageName)?.let { start -> totals.merge(event.packageName, event.time - start, Long::plus) }
    }

    private fun closeAll(time: Long) {
        openedAt.forEach { (pkg, start) -> totals.merge(pkg, time - start, Long::plus) }
        openedAt.clear()
        openScreens.clear()
    }
}
