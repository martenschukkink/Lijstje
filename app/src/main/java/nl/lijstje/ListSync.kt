package nl.lijstje

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.security.SecureRandom

/**
 * Synchroniseert het lijstje via Firebase Firestore.
 *
 * Opbouw in Firestore: `lists/{code}` met daaronder `items/{itemId}`, één document per item.
 * Zo raken gelijktijdige wijzigingen aan verschillende items elkaar niet.
 * Toegang gaat via de deelcode: iedereen die de code kent (en anoniem is ingelogd) kan het lijstje
 * lezen en bewerken. Firestore houdt een offline kopie bij en synct zodra er weer verbinding is.
 *
 * [onRemoteChange] krijgt de complete lijst van de server bij elke wijziging (ook eigen wijzigingen).
 */
class ListSync(private val onRemoteChange: (List<Item>) -> Unit) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var registration: ListenerRegistration? = null

    /** De code van het lijstje waarmee nu gesynchroniseerd wordt. */
    var code: String? = null
        private set

    /** Begint met synchroniseren van het lijstje met deze code. */
    fun connect(code: String) {
        disconnect()
        this.code = code
        whenSignedIn {
            if (this.code != code) return@whenSignedIn
            registration = items(code).addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || this.code != code) return@addSnapshotListener
                onRemoteChange(snapshot.documents.mapNotNull(::toItem))
            }
        }
    }

    fun disconnect() {
        registration?.remove()
        registration = null
        code = null
    }

    /** Maakt een nieuw gedeeld lijstje met [all] als inhoud en geeft de code terug via [done]. */
    fun create(all: List<Item>, done: (String?) -> Unit) {
        val code = newCode()
        whenSignedIn(onFailure = { done(null) }) {
            val batch = db.batch()
            batch.set(db.collection(LISTS).document(code), mapOf("createdAt" to FieldValue.serverTimestamp()))
            all.forEach { batch.set(items(code).document(it.id), toMap(it)) }
            batch.commit()
                .addOnSuccessListener { done(code) }
                .addOnFailureListener { done(null) }
        }
    }

    /** Controleert of er een lijstje met deze code bestaat. */
    fun exists(code: String, done: (Boolean?) -> Unit) {
        whenSignedIn(onFailure = { done(null) }) {
            db.collection(LISTS).document(code).get()
                .addOnSuccessListener { done(it.exists()) }
                .addOnFailureListener { done(null) }
        }
    }

    /** Stuurt de verschillen tussen [before] en [after] (op id) naar de server. */
    fun push(before: Map<String, Item>, after: Map<String, Item>) {
        val code = code ?: return
        val changed = after.values.filter { before[it.id] != it }
        val removed = before.keys.filter { it !in after }
        if (changed.isEmpty() && removed.isEmpty()) return
        whenSignedIn {
            val batch = db.batch()
            changed.forEach { batch.set(items(code).document(it.id), toMap(it)) }
            removed.forEach { batch.delete(items(code).document(it)) }
            batch.commit()
        }
    }

    private fun items(code: String) = db.collection(LISTS).document(code).collection(ITEMS)

    /** Anoniem inloggen (eenmalig; Firebase onthoudt het). Nodig voor de beveiligingsregels. */
    private fun whenSignedIn(onFailure: () -> Unit = {}, block: () -> Unit) {
        if (auth.currentUser != null) block()
        else auth.signInAnonymously()
            .addOnSuccessListener { block() }
            .addOnFailureListener { onFailure() }
    }

    private fun toMap(item: Item) = mapOf(
        "text" to item.text,
        "order" to item.order,
        "checkedOff" to item.checkedOff,
        "quantity" to item.quantity,
        "recentQuantities" to item.recentQuantities,
        "checkedOffAt" to item.checkedOffAt,
    )

    private fun toItem(doc: DocumentSnapshot): Item? {
        val text = doc.getString("text") ?: return null
        @Suppress("UNCHECKED_CAST")
        return Item(
            id = doc.id,
            text = text,
            order = doc.getDouble("order") ?: 0.0,
            checkedOff = doc.getBoolean("checkedOff") ?: false,
            quantity = doc.getString("quantity"),
            recentQuantities = (doc.get("recentQuantities") as? List<String>).orEmpty(),
            checkedOffAt = doc.getLong("checkedOffAt"),
        )
    }

    companion object {
        private const val LISTS = "lists"
        private const val ITEMS = "items"

        /** Zonder google-services.json is Firebase niet ingesteld; de app werkt dan alleen lokaal. */
        fun isAvailable(context: Context) = FirebaseApp.getApps(context).isNotEmpty()

        // Zonder tekens die op elkaar lijken (0/O, 1/I/L); 31^8 ≈ 850 miljard mogelijkheden.
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        private val random = SecureRandom()

        fun newCode(): String = (1..8).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

        /** Maakt van ingetypte invoer ("abcd-efgh ") een code ("ABCDEFGH"), of null als het geen code is. */
        fun normalize(input: String): String? =
            input.uppercase().filter { it.isLetterOrDigit() }.takeIf { it.length == 8 && it.all { c -> c in ALPHABET } }

        /** "ABCDEFGH" → "ABCD-EFGH", makkelijker voor te lezen en over te typen. */
        fun format(code: String) = code.chunked(4).joinToString("-")
    }
}
