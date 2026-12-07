package nl.lijstje

/**
 * Eén regel op de lijst. Afgevinkte items behouden hun plek in de volgorde.
 * [quantity] is vrije tekst ("2", "500 g") of null als er geen hoeveelheid is.
 * [recentQuantities] zijn de laatste (max. [MAX_RECENT]) verschillende hoeveelheden, nieuwste eerst.
 * Ze blijven bewaard als suggestie; de nieuwste is de standaard bij terughalen.
 * [checkedOffAt] is het moment van afvinken (epoch-millis), voor de voortgang van vandaag.
 */
data class Item(
    val id: Long,
    val text: String,
    val checkedOff: Boolean = false,
    val quantity: String? = null,
    val recentQuantities: List<String> = listOfNotNull(quantity),
    val checkedOffAt: Long? = null,
) {
    val lastQuantity: String? get() = recentQuantities.firstOrNull()

    companion object {
        const val MAX_RECENT = 3
    }
}

/** Een kaal getal wordt "2×", andere tekst ("500 g") blijft zoals hij is. */
fun formatQuantity(q: String) = if (q.matches(Regex("""\d+([.,]\d+)?"""))) "$q×" else q

/**
 * De complete, geordende lijst (zichtbare én afgevinkte items).
 * Bevat geen Android-code, zodat de logica los te testen is.
 */
class ItemList(initial: List<Item> = emptyList()) {

    private val items = initial.toMutableList()

    val all: List<Item> get() = items.toList()

    /** De items die op het scherm staan, in volgorde. */
    val visible: List<Item> get() = items.filter { !it.checkedOff }

    /** Teksten van afgevinkte items, voor de autoaanvulling. */
    val checkedOffTexts: List<String> get() = items.filter { it.checkedOff }.map { it.text }

    enum class AddResult { ADDED, RESTORED, ALREADY_ON_LIST, EMPTY }

    /**
     * Zet [rawText] op de lijst.
     * - Bestaat het als afgevinkt item: terug op de oorspronkelijke plek,
     *   met de hoeveelheid van de vorige keer ([Item.lastQuantity]) als standaard.
     * - Bestaat het niet: nieuw item bovenaan.
     */
    fun add(rawText: String): AddResult {
        val text = rawText.trim()
        if (text.isEmpty()) return AddResult.EMPTY
        val index = items.indexOfFirst { it.text.equals(text, ignoreCase = true) }
        if (index >= 0) {
            val existing = items[index]
            if (!existing.checkedOff) return AddResult.ALREADY_ON_LIST
            items[index] = existing.copy(checkedOff = false, checkedOffAt = null, quantity = existing.lastQuantity)
            return AddResult.RESTORED
        }
        items.add(0, Item(nextId(), text))
        return AddResult.ADDED
    }

    /** Het item met deze tekst (hoofdletters maken niet uit), of null. */
    fun find(rawText: String): Item? = items.firstOrNull { it.text.equals(rawText.trim(), ignoreCase = true) }

    /** Zet of wist (bij lege tekst of null) de hoeveelheid van een item. */
    fun setQuantity(id: Long, quantity: String?) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val q = quantity?.trim()?.ifEmpty { null }
        val item = items[index]
        val recent = if (q == null) item.recentQuantities
        else (listOf(q) + item.recentQuantities.filterNot { it.equals(q, ignoreCase = true) }).take(Item.MAX_RECENT)
        items[index] = item.copy(quantity = q, recentQuantities = recent)
    }

    fun checkOff(id: Long, now: Long = System.currentTimeMillis()) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(checkedOff = true, checkedOffAt = now)
    }

    /** Aantal items dat sinds [since] (epoch-millis) is afgevinkt en nog afgevinkt is. */
    fun checkedOffSince(since: Long): Int = items.count { it.checkedOff && (it.checkedOffAt ?: 0) >= since }

    fun undoCheckOff(id: Long) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(checkedOff = false, checkedOffAt = null)
    }

    /** Verwijdert definitief; geeft positie en item terug zodat het ongedaan kan worden. */
    fun delete(id: Long): Pair<Int, Item>? {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        return index to items.removeAt(index)
    }

    fun restoreDeleted(index: Int, item: Item) {
        items.add(index.coerceIn(0, items.size), item)
    }

    /**
     * Verplaatst een zichtbaar item van zichtbare positie [from] naar [to].
     * Afgevinkte items blijven op hun plek ten opzichte van de rest:
     * - naar beneden gesleept: direct ná het zichtbare item erboven;
     * - naar boven gesleept: direct vóór het zichtbare item eronder.
     */
    fun moveVisible(from: Int, to: Int) {
        val visibleNow = visible
        if (from == to || from !in visibleNow.indices || to !in visibleNow.indices) return
        val moving = visibleNow[from]
        val reordered = visibleNow.toMutableList().apply { removeAt(from); add(to, moving) }

        items.remove(moving)
        if (to > from) {
            val anchor = reordered[to - 1]
            items.add(items.indexOf(anchor) + 1, moving)
        } else {
            val anchor = reordered[to + 1]
            items.add(items.indexOf(anchor), moving)
        }
    }

    private fun nextId(): Long = (items.maxOfOrNull { it.id } ?: 0L) + 1
}
