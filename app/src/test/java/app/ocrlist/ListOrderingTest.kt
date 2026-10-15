package app.ocrlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListOrderingTest {
    private val first = ListItem(id = "first", text = "Apples", sourceOrder = 1)
    private val second = ListItem(id = "second", text = "Milk", sourceOrder = 2)
    private val third = ListItem(id = "third", text = "Bread", sourceOrder = 3)

    @Test fun movesAnItemBeforeOrAfterTheDropTarget() {
        val items = listOf(first, second, third)
        assertEquals(listOf("second", "third", "first"), items.moveItem("first", "third", true).map { it.id })
        assertEquals(listOf("third", "first", "second"), items.moveItem("third", "first", false).map { it.id })
    }

    @Test fun photoNeighborsIgnoreDisplayOrder() {
        val reordered = listOf(third, first, second)
        assertEquals(first, reordered.photoNeighbors("second").first)
        assertEquals(third, reordered.photoNeighbors("second").second)
        assertNull(reordered.photoNeighbors("first").first)
    }
}
