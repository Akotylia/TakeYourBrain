package com.takeyourbrain.app

import com.takeyourbrain.app.domain.ScreenEvent
import com.takeyourbrain.app.domain.ScreenEvent.Type.PAUSED
import com.takeyourbrain.app.domain.ScreenEvent.Type.RESUMED
import com.takeyourbrain.app.domain.ScreenEvent.Type.SCREEN_OFF
import com.takeyourbrain.app.domain.ScreenEvent.Type.STOPPED
import com.takeyourbrain.app.domain.UsageCounter
import org.junit.Assert.assertEquals
import org.junit.Test

/** Подсчёт времени на экране. */
class UsageCounterTest {
    private fun count(vararg events: ScreenEvent, to: Long = 1_000L): Map<String, Long> =
        UsageCounter(from = 0L).apply { events.forEach(::add) }.finish(to)

    private fun e(type: ScreenEvent.Type, time: Long, screen: String = "Main") = ScreenEvent(type, time, "app", screen)

    @Test
    fun simpleSession() {
        assertEquals(200L, count(e(RESUMED, 100), e(PAUSED, 300), e(STOPPED, 310))["app"])
    }

    /** Та самая ошибка: заставка сменилась главным экраном, и её запоздалый STOPPED обрывал счёт. */
    @Test
    fun lateStopOfPreviousScreenDoesNotEndSession() {
        val usage = count(
            e(RESUMED, 100, "Splash"), e(PAUSED, 110, "Splash"),
            e(RESUMED, 110, "Main"), e(STOPPED, 120, "Splash"),
            e(PAUSED, 900, "Main"), e(STOPPED, 910, "Main"),
        )
        assertEquals(800L, usage["app"])
    }

    /** Два экрана одного класса (лента → такая же лента). */
    @Test
    fun sameScreenClassTwice() {
        val usage = count(e(RESUMED, 100), e(PAUSED, 200), e(RESUMED, 200), e(STOPPED, 210), e(PAUSED, 500), e(STOPPED, 510))
        assertEquals(400L, usage["app"])
    }

    @Test
    fun stillOpenCountsUntilNow() {
        assertEquals(900L, count(e(RESUMED, 100, "Splash"), e(PAUSED, 110, "Splash"), e(RESUMED, 110), e(STOPPED, 120, "Splash"))["app"])
    }

    @Test
    fun openedBeforeMidnightCountsFromStart() {
        assertEquals(50L, count(e(PAUSED, 50), e(STOPPED, 60))["app"])
    }

    @Test
    fun screenOffEndsSession() {
        val off = ScreenEvent(SCREEN_OFF, 300)
        assertEquals(200L, count(e(RESUMED, 100), off, e(PAUSED, 305), e(STOPPED, 310))["app"])
        // Экран включили снова — новая сессия
        assertEquals(300L, count(e(RESUMED, 100), off, e(PAUSED, 305), e(RESUMED, 500), e(PAUSED, 600))["app"])
    }

    /** PAUSED потерялся — сессию закрывает STOPPED. */
    @Test
    fun stopWithoutPauseEndsSession() {
        assertEquals(200L, count(e(RESUMED, 100), e(STOPPED, 300))["app"])
    }
}
