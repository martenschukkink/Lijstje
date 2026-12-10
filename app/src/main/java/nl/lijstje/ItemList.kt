package nl.lijstje

import java.util.UUID

/**
 * Eén regel op de lijst. Afgevinkte items behouden hun plek in de volgorde.
 * [id] is uniek over alle toestellen (UUID), zodat gedeelde lijstjes niet botsen.
 * [order] bepaalt de volgorde (oplopend). Bij verplaatsen krijgt alleen het verplaatste item
 * een nieuw getal (tussen zijn buren in), zodat bij synchroniseren alleen dat item verandert.
 * [quantity] is vrije tekst ("2", "500 g") of null als er geen hoeveelheid is.
 * [recentQuantities] zijn de laatste (max. [MAX_RECENT]) verschillende hoeveelheden, nieuwste eerst.
 * Ze blijven bewaard als suggestie; de nieuwste is de standaard bij terughalen.
 * [checkedOffAt] is het moment van afvinken (epoch-millis), voor de voortgang van vandaag.
 */
data class Item(
    val id: String,
    val text: String,
    val order: Double = 0.0,
    val checkedOff: Boolean = false,
    val quantity: String? = null,
    val recentQuantities: List<String> = listOfNotNull(quantity),
    val checkedOffAt: Long? = null,
) {
    val lastQuantity: String? get() = recentQuantities.firstOrNull()

    companion object {
        const val MAX_RECENT = 3

        // Moeten gelijk blijven aan de maxima in firestore.rules: een te lang veld laat Firestore
        // de hele batch weigeren, waardoor ook andere wijzigingen niet meer synchroniseren.
        const val MAX_TEXT_LENGTH = 100
        const val MAX_QUANTITY_LENGTH = 20

        fun newId(): String = UUID.randomUUID().toString()
    }
}

/** Haalt witruimte weg en kapt af op [max] tekens, zonder een emoji (surrogaatpaar) te splitsen. */
fun clip(raw: String, max: Int): String {
    var s = raw.trim()
    if (s.length > max) {
        s = s.take(max)
        if (s.last().isHighSurrogate()) s = s.dropLast(1)
        s = s.trimEnd()
    }
    return s
}

/** Een kaal getal wordt "2×", andere tekst ("500 g") blijft zoals hij is. */
fun formatQuantity(q: String) = if (q.matches(Regex("""\d+([.,]\d+)?"""))) "$q×" else q

/**
 * De complete, geordende lijst (zichtbare én afgevinkte items).
 * Bevat geen Android-code, zodat de logica los te testen is.
 */
class ItemList(initial: List<Item> = emptyList()) {

    private val items = sorted(initial).toMutableList()

    val all: List<Item> get() = items.toList()

    /** De items die op het scherm staan, in volgorde. */
    val visible: List<Item> get() = items.filter { !it.checkedOff }

    /** Teksten van afgevinkte items, voor de autoaanvulling. */
    val checkedOffTexts: List<String> get() = items.filter { it.checkedOff }.map { it.text }

    /** Vervangt de hele inhoud, bijv. met de versie van de server. */
    fun replaceAll(newItems: List<Item>) {
        items.clear()
        items.addAll(sorted(newItems))
    }

    enum class AddResult { ADDED, RESTORED, ALREADY_ON_LIST, EMPTY }

    /**
     * Zet [rawText] op de lijst.
     * - Bestaat het als afgevinkt item: terug op de oorspronkelijke plek,
     *   met de hoeveelheid van de vorige keer ([Item.lastQuantity]) als standaard.
     * - Bestaat het niet: nieuw item bovenaan.
     */
    fun add(rawText: String): AddResult {
        val text = clip(rawText, Item.MAX_TEXT_LENGTH)
        if (text.isEmpty()) return AddResult.EMPTY
        val index = items.indexOfFirst { it.text.equals(text, ignoreCase = true) }
        if (index >= 0) {
            val existing = items[index]
            if (!existing.checkedOff) return AddResult.ALREADY_ON_LIST
            items[index] = existing.copy(checkedOff = false, checkedOffAt = null, quantity = existing.lastQuantity)
            return AddResult.RESTORED
        }
        items.add(0, Item(Item.newId(), text))
        placeAt(0)
        return AddResult.ADDED
    }

    /** Het item met deze tekst (hoofdletters maken niet uit), of null. */
    fun find(rawText: String): Item? {
        val text = clip(rawText, Item.MAX_TEXT_LENGTH)
        return items.firstOrNull { it.text.equals(text, ignoreCase = true) }
    }

    /** Zet of wist (bij lege tekst of null) de hoeveelheid van een item. */
    fun setQuantity(id: String, quantity: String?) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val q = quantity?.let { clip(it, Item.MAX_QUANTITY_LENGTH) }?.ifEmpty { null }
        val item = items[index]
        val recent = if (q == null) item.recentQuantities
        else (listOf(q) + item.recentQuantities.filterNot { it.equals(q, ignoreCase = true) }).take(Item.MAX_RECENT)
        items[index] = item.copy(quantity = q, recentQuantities = recent)
    }

    fun checkOff(id: String, now: Long = System.currentTimeMillis()) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(checkedOff = true, checkedOffAt = now)
    }

    /** Aantal items dat sinds [since] (epoch-millis) is afgevinkt en nog afgevinkt is. */
    fun checkedOffSince(since: Long): Int = items.count { it.checkedOff && (it.checkedOffAt ?: 0) >= since }

    fun undoCheckOff(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) items[index] = items[index].copy(checkedOff = false, checkedOffAt = null)
    }

    /** Verwijdert definitief; geeft positie en item terug zodat het ongedaan kan worden. */
    fun delete(id: String): Pair<Int, Item>? {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        return index to items.removeAt(index)
    }

    fun restoreDeleted(index: Int, item: Item) {
        val at = index.coerceIn(0, items.size)
        items.add(at, item)
        placeAt(at)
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
        val at = if (to > from) items.indexOf(reordered[to - 1]) + 1 else items.indexOf(reordered[to + 1])
        items.add(at, moving)
        placeAt(at)
    }

    /**
     * Geeft het item op [index] een [Item.order] tussen zijn buren in. Zit er geen ruimte meer
     * tussen (na heel vaak op dezelfde plek invoegen), dan wordt alles opnieuw genummerd.
     */
    private fun placeAt(index: Int) {
        val lo = items.getOrNull(index - 1)?.order
        val hi = items.getOrNull(index + 1)?.order
        val order = when {
            lo != null && hi != null -> (lo + hi) / 2
            lo != null -> lo + 1
            hi != null -> hi - 1
            else -> 0.0
        }
        if (lo != null && hi != null && !(order > lo && order < hi)) {
            items.indices.forEach { i -> items[i] = items[i].copy(order = i.toDouble()) }
        } else {
            items[index] = items[index].copy(order = order)
        }
    }

    private fun sorted(list: List<Item>) = list.sortedWith(compareBy<Item> { it.order }.thenBy { it.id })
}
