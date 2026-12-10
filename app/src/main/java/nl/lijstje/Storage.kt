package nl.lijstje

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Bewaart de lijst als JSON-bestand in de app-opslag (ook als lokale kopie van een gedeeld lijstje),
 * en de deelcode van het gedeelde lijstje.
 */
class Storage(context: Context) {

    private val file = File(context.filesDir, "lijst.json")
    private val prefs = context.getSharedPreferences("lijstje", Context.MODE_PRIVATE)

    /** De code van het gedeelde lijstje, of null als dit lijstje niet gedeeld wordt. */
    var listCode: String?
        get() = prefs.getString("listCode", null)
        set(value) = prefs.edit().putString("listCode", value).apply()

    fun load(): ItemList {
        if (!file.exists()) return ItemList()
        return try {
            val array = JSONArray(file.readText())
            val items = (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Item(
                    o.getString("id"),
                    o.getString("text"),
                    o.getDouble("order"),
                    o.optBoolean("checkedOff", false),
                    o.stringOrNull("quantity"),
                    o.optJSONArray("recentQuantities")?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty(),
                    if (o.has("checkedOffAt")) o.getLong("checkedOffAt") else null,
                )
            }
            ItemList(items)
        } catch (e: Exception) {
            ItemList()
        }
    }

    fun save(list: ItemList) {
        val array = JSONArray()
        list.all.forEach {
            val o = JSONObject().put("id", it.id).put("text", it.text).put("order", it.order)
                .put("checkedOff", it.checkedOff)
            it.quantity?.let { q -> o.put("quantity", q) }
            it.checkedOffAt?.let { t -> o.put("checkedOffAt", t) }
            if (it.recentQuantities.isNotEmpty()) o.put("recentQuantities", JSONArray(it.recentQuantities))
            array.put(o)
        }
        val tmp = File(file.parentFile, "lijst.json.tmp")
        tmp.writeText(array.toString())
        tmp.renameTo(file)
    }
}

private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).ifEmpty { null }
