package com.takeyourbrain.app

import com.takeyourbrain.app.domain.TodoTiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoTilesTest {

    @Test
    fun `по умолчанию ежедневник, списки, затем покупки и фокус`() {
        assertEquals(listOf("planner", "list:1", "list:3", "shopping", "focus"), TodoTiles.defaultOrder(listOf(3, 1)))
    }

    @Test
    fun `сохранённый порядок сохраняется`() {
        val known = TodoTiles.defaultOrder(listOf(1))
        assertEquals(
            listOf("focus", "planner", "shopping", "list:1"),
            TodoTiles.arrange(listOf("focus", "planner", "shopping", "list:1"), known)
        )
    }

    @Test
    fun `новый список встаёт в конец, удалённый пропадает`() {
        val known = TodoTiles.defaultOrder(listOf(1, 5))
        assertEquals(
            listOf("shopping", "list:1", "focus", "planner", "list:5"),
            TodoTiles.arrange(listOf("shopping", "list:2", "list:1", "focus"), known)
        )
    }

    @Test
    fun `ключ списка разбирается`() {
        assertEquals(7L, TodoTiles.listId("list:7"))
        assertNull(TodoTiles.listId("shopping"))
        assertNull(TodoTiles.listId("list:abc"))
    }
}
