package com.takeyourbrain.app

import com.takeyourbrain.app.domain.DayStatus
import com.takeyourbrain.app.domain.DayStatus.BROKEN
import com.takeyourbrain.app.domain.DayStatus.CLEAN
import com.takeyourbrain.app.domain.DayStatus.NEUTRAL
import com.takeyourbrain.app.domain.Tree
import org.junit.Assert.assertEquals
import org.junit.Test

class TreeTest {
    private fun clean(n: Int): List<DayStatus> = List(n) { CLEAN }

    @Test
    fun growsOnlyOnFinishedDays() {
        // Сегодняшний день не считается, пока не кончился
        assertEquals(3, Tree.growth(clean(3), CLEAN))
        assertEquals(3, Tree.growth(clean(3), NEUTRAL))
        // Нейтральные дни пропускаются, срыв обрывает
        assertEquals(2, Tree.growth(clean(4) + BROKEN + CLEAN + NEUTRAL + CLEAN, CLEAN))
    }

    @Test
    fun diesRightAwayOnBrokenToday() {
        assertEquals(0, Tree.growth(clean(6), BROKEN))
    }

    @Test
    fun stageShowsFullTreeOnSeventhDay() {
        assertEquals(0, Tree.stage(0))
        assertEquals(6, Tree.stage(6))
        assertEquals(7, Tree.stage(7))
        assertEquals(1, Tree.stage(8))
        assertEquals(7, Tree.stage(14))
    }

    @Test
    fun rewardsEachTreeOnce() {
        assertEquals(0, Tree.newTrees(6, 0))
        assertEquals(1, Tree.newTrees(7, 0))
        assertEquals(0, Tree.newTrees(10, 1))
        // Долго не открывали приложение — выросло сразу два
        assertEquals(2, Tree.newTrees(15, 0))
        // Серия оборвалась и началась снова — новое дерево снова с наградой
        assertEquals(0, Tree.rewardedAfter(3, 1))
        assertEquals(1, Tree.newTrees(7, Tree.rewardedAfter(0, 2)))
    }
}
