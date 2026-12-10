package nl.lijstje

import org.junit.Assert.assertEquals
import org.junit.Test

class ItemListTest {

    private fun ItemList.texts() = all.map { if (it.checkedOff) "(${it.text})" else it.text }

    private fun lijst(vararg texts: String): ItemList {
        val list = ItemList()
        texts.reversed().forEach { list.add(it) } // nieuw komt bovenaan
        return list
    }

    private fun ItemList.id(text: String) = all.first { it.text == text }.id

    @Test
    fun newItemGoesToTop() {
        val list = lijst("brood", "kaas")
        assertEquals(ItemList.AddResult.ADDED, list.add("melk"))
        assertEquals(listOf("melk", "brood", "kaas"), list.texts())
    }

    @Test
    fun checkedOffItemReturnsToOriginalPlace() {
        val list = lijst("brood", "kaas", "melk")
        list.checkOff(list.id("kaas"))
        assertEquals(listOf("brood", "melk"), list.visible.map { it.text })
        assertEquals(listOf("kaas"), list.checkedOffTexts)
        assertEquals(ItemList.AddResult.RESTORED, list.add("  Kaas "))
        assertEquals(listOf("brood", "kaas", "melk"), list.texts())
    }

    @Test
    fun duplicateActiveItemIsNotAdded() {
        val list = lijst("brood")
        assertEquals(ItemList.AddResult.ALREADY_ON_LIST, list.add("BROOD"))
        assertEquals(ItemList.AddResult.EMPTY, list.add("   "))
        assertEquals(1, list.all.size)
    }

    @Test
    fun deleteRemovesCompletelyAndCanBeUndone() {
        val list = lijst("brood", "kaas", "melk")
        val (index, item) = list.delete(list.id("kaas"))!!
        assertEquals(listOf("brood", "melk"), list.texts())
        assertEquals(emptyList<String>(), list.checkedOffTexts)
        list.restoreDeleted(index, item)
        assertEquals(listOf("brood", "kaas", "melk"), list.texts())
    }

    @Test
    fun moveDownKeepsCheckedOffItemsInPlace() {
        // a, (x), b, c  -> sleep a onder b
        val list = lijst("a", "x", "b", "c")
        list.checkOff(list.id("x"))
        list.moveVisible(0, 1)
        assertEquals(listOf("(x)", "b", "a", "c"), list.texts())
    }

    @Test
    fun moveUpKeepsCheckedOffItemsInPlace() {
        // a, (x), b, c -> sleep c boven b
        val list = lijst("a", "x", "b", "c")
        list.checkOff(list.id("x"))
        list.moveVisible(2, 1)
        assertEquals(listOf("a", "(x)", "c", "b"), list.texts())
    }

    @Test
    fun newItemDraggedIntoPlaceAndCheckedOffComesBackThere() {
        val list = lijst("groente", "kaas", "melk")
        list.add("brood")                    // bovenaan
        list.moveVisible(0, 2)               // tussen kaas en melk
        assertEquals(listOf("groente", "kaas", "brood", "melk"), list.texts())
        list.checkOff(list.id("brood"))
        list.moveVisible(2, 0)               // melk naar boven
        list.add("brood")
        assertEquals(listOf("melk", "groente", "kaas", "brood"), list.texts())
    }

    @Test
    fun lastQuantityIsDefaultWhenRestored() {
        val list = lijst("brood", "melk")
        list.setQuantity(list.id("melk"), " 2 ")
        assertEquals("2", list.find("MELK")?.quantity)

        // Terughalen: de hoeveelheid van de vorige keer is de standaard.
        list.checkOff(list.id("melk"))
        assertEquals(ItemList.AddResult.RESTORED, list.add("melk"))
        assertEquals("2", list.find("melk")?.quantity)

        // Ook als hij tussendoor gewist was.
        list.setQuantity(list.id("melk"), null)
        list.checkOff(list.id("melk"))
        list.add("melk")
        assertEquals("2", list.find("melk")?.quantity)

        // Wissen laat de vorige hoeveelheid ook staan.
        list.setQuantity(list.id("brood"), "500 g")
        assertEquals("500 g", list.find("brood")?.quantity)
        list.setQuantity(list.id("brood"), "  ")
        assertEquals(null, list.find("brood")?.quantity)
        assertEquals("500 g", list.find("brood")?.lastQuantity)
    }

    @Test
    fun countsItemsCheckedOffSinceAMoment() {
        val list = lijst("brood", "kaas", "melk", "eieren")
        list.checkOff(list.id("brood"), now = 100)   // gisteren
        list.checkOff(list.id("kaas"), now = 1_000)  // vandaag
        list.checkOff(list.id("melk"), now = 2_000)  // vandaag
        assertEquals(2, list.checkedOffSince(1_000))

        // Ongedaan maken en terughalen tellen niet meer mee.
        list.undoCheckOff(list.id("kaas"))
        assertEquals(1, list.checkedOffSince(1_000))
        list.add("melk")
        assertEquals(0, list.checkedOffSince(1_000))
        assertEquals(null, list.find("melk")?.checkedOffAt)
    }

    @Test
    fun keepsLastThreeDistinctQuantitiesNewestFirst() {
        val list = lijst("kwark")
        val id = list.id("kwark")
        listOf("1", "2", "1", "3", "4").forEach { list.setQuantity(id, it) }
        assertEquals(listOf("4", "3", "1"), list.find("kwark")?.recentQuantities)
        list.setQuantity(id, null)
        assertEquals(listOf("4", "3", "1"), list.find("kwark")?.recentQuantities)
    }

    @Test
    fun orderIsIncreasingAndOnlyTheMovedItemChanges() {
        val list = lijst("a", "x", "b", "c")
        list.checkOff(list.id("x"))
        val before = list.all.associateBy { it.id }
        list.moveVisible(0, 2) // a onder c
        assertEquals(listOf("(x)", "b", "c", "a"), list.texts())
        val orders = list.all.map { it.order }
        assertEquals(orders.sorted(), orders)
        val changed = list.all.filter { before[it.id] != it }.map { it.text }
        assertEquals(listOf("a"), changed)
    }

    @Test
    fun addingAtTopOnlyAddsOneItemAndKeepsOrder() {
        val list = lijst("brood", "kaas")
        val before = list.all.associateBy { it.id }
        list.add("melk")
        val changed = list.all.filter { before[it.id] != it }.map { it.text }
        assertEquals(listOf("melk"), changed)
        assertEquals(listOf("melk", "brood", "kaas"), list.texts())
        assertEquals(list.all.map { it.order }.sorted(), list.all.map { it.order })
    }

    @Test
    fun replaceAllSortsByOrder() {
        val list = ItemList()
        list.replaceAll(listOf(Item("2", "kaas", order = 2.0), Item("1", "brood", order = 1.0)))
        assertEquals(listOf("brood", "kaas"), list.texts())
    }

    @Test
    fun manyInsertsAtSamePlaceStayOrdered() {
        val list = lijst("a", "b")
        repeat(100) { i ->
            list.add("n$i")
            list.moveVisible(0, 1) // telkens tussen de eerste twee in
        }
        val orders = list.all.map { it.order }
        assertEquals(orders.sorted(), orders)
        assertEquals(orders.size, orders.toSet().size)
    }

    @Test
    fun shareCodesAreNormalizedAndFormatted() {
        assertEquals("ABCDEFGH", ListSync.normalize(" abcd-efgh "))
        assertEquals(null, ListSync.normalize("ABC"))
        assertEquals(null, ListSync.normalize("ABCDEFG0")) // 0 komt niet voor in codes
        assertEquals("ABCD-EFGH", ListSync.format("ABCDEFGH"))
        val code = ListSync.newCode()
        assertEquals(code, ListSync.normalize(code))
    }

    @Test
    fun longTextIsClippedToMaximum() {
        val list = ItemList()
        list.add("a".repeat(Item.MAX_TEXT_LENGTH + 50))
        assertEquals(Item.MAX_TEXT_LENGTH, list.all.single().text.length)
        // Dezelfde lange tekst nog eens wordt herkend als hetzelfde item.
        assertEquals(ItemList.AddResult.ALREADY_ON_LIST, list.add("a".repeat(Item.MAX_TEXT_LENGTH + 50)))
    }

    @Test
    fun longQuantityIsClippedToMaximum() {
        val list = ItemList()
        list.add("Kwark")
        val id = list.all.single().id
        list.setQuantity(id, "1".repeat(Item.MAX_QUANTITY_LENGTH + 5))
        val item = list.all.single()
        assertEquals(Item.MAX_QUANTITY_LENGTH, item.quantity!!.length)
        assertEquals(item.quantity, item.recentQuantities.single())
    }

    @Test
    fun clippingDoesNotSplitEmojiOrLeaveTrailingSpace() {
        assertEquals("ab", clip("ab\uD83E\uDD55", 3)) // 🥕 is twee tekens; de helft valt weg
        assertEquals("ab", clip("  ab cd", 3))
        assertEquals("kaas", clip("  kaas  ", 20))
    }
}
