package nl.lijstje

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import java.time.LocalDate
import java.time.ZoneId
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import nl.lijstje.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var storage: Storage
    private lateinit var list: ItemList
    private lateinit var adapter: ItemAdapter
    private lateinit var touchHelper: ItemTouchHelper
    private lateinit var suggestions: ArrayAdapter<String>
    private var quantityFor: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            // Hier afgehandeld; niet doorgeven, anders telt bijv. de melding de toetsenbordhoogte nóg een keer mee.
            WindowInsetsCompat.CONSUMED
        }

        storage = Storage(this)
        list = storage.load()

        adapter = ItemAdapter(onStartDrag = { touchHelper.startDrag(it) }, onClick = ::askQuantity)
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter
        touchHelper = ItemTouchHelper(TouchCallback())
        touchHelper.attachToRecyclerView(binding.recycler)

        suggestions = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        binding.input.setAdapter(suggestions)
        binding.input.threshold = 1
        binding.input.setOnItemClickListener { parent, _, position, _ ->
            addText(parent.getItemAtPosition(position) as String)
        }
        binding.input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addText(binding.input.text.toString()); true
            } else false
        }
        binding.inputLayout.setEndIconOnClickListener { addText(binding.input.text.toString()) }
        binding.quantityClose.setOnClickListener { hideQuantityBar() }
        binding.quantityClear.setOnClickListener { applyQuantity(null) }
        binding.quantityBarInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                applyQuantity(binding.quantityBarInput.text?.toString()); true
            } else false
        }
        binding.quantityInputLayout.setEndIconOnClickListener {
            applyQuantity(binding.quantityBarInput.text?.toString())
        }

        refresh()
    }

    private fun addText(text: String) {
        val result = list.add(text)
        if (result == ItemList.AddResult.EMPTY) return
        if (result == ItemList.AddResult.ALREADY_ON_LIST) {
            Toast.makeText(this, getString(R.string.already_on_list, text.trim()), Toast.LENGTH_SHORT).show()
        } else {
            changed()
        }
        val item = list.find(text)
        if (item != null) {
            val pos = list.visible.indexOfFirst { it.id == item.id }
            if (pos >= 0) binding.recycler.scrollToPosition(pos)
            askQuantity(item)
        }
        binding.input.setText("")
    }

    /**
     * Toont het balkje: de laatste 3 hoeveelheden (één tik) en een veld voor een andere.
     * Negeren mag: de focus blijft in het hoofdinvoerveld, dus doortypen = overslaan.
     */
    private fun askQuantity(item: Item) {
        quantityFor = item.id
        binding.quantityLabel.text = getString(R.string.quantity_ask, item.text)
        val chips = binding.quantityRecent
        chips.removeAllViews()
        item.recentQuantities.forEach { value ->
            val chip = layoutInflater.inflate(R.layout.chip_quantity, chips, false) as Chip
            chip.text = formatQuantity(value)
            chip.isChecked = value == item.quantity
            chip.setOnClickListener { applyQuantity(value) }
            chips.addView(chip)
        }
        chips.visibility = if (item.recentQuantities.isEmpty()) View.GONE else View.VISIBLE
        binding.quantityClear.visibility = if (item.quantity != null) View.VISIBLE else View.GONE
        binding.quantityBarInput.setText("") // leeg: typ alleen als je iets anders wilt
        binding.quantityBar.visibility = View.VISIBLE
    }

    private fun applyQuantity(value: String?) {
        val id = quantityFor ?: return
        hideQuantityBar()
        list.setQuantity(id, value)
        changed()
    }

    private fun hideQuantityBar() {
        quantityFor = null
        if (binding.quantityBarInput.hasFocus()) binding.input.requestFocus()
        binding.quantityBarInput.setText("")
        binding.quantityBar.visibility = View.GONE
    }

    /** Melding met een duidelijke, vetgedrukte "Ongedaan maken" die 6 seconden blijft staan. */
    private fun showUndo(message: String, undo: () -> Unit) {
        // Onderaan het lijstgedeelte, dus altijd direct boven de invoer (schuift mee met het toetsenbord).
        val snackbar = Snackbar.make(binding.coordinator, message, UNDO_DURATION_MS)
            .setAction(R.string.undo) { undo() }
        snackbar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_action)
            ?.setTypeface(null, Typeface.BOLD)
        snackbar.show()
    }

    private fun changed() {
        storage.save(list)
        refresh()
    }

    /** "9 items", of tijdens het boodschappen doen: "6 te gaan · 3 afgevinkt" met een balkje. */
    private fun updateProgress(toGo: Int) {
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val doneToday = list.checkedOffSince(startOfToday)
        binding.count.text = when {
            doneToday == 0 -> resources.getQuantityString(R.plurals.count_items, toGo, toGo)
            toGo == 0 -> getString(R.string.progress_done, doneToday)
            else -> getString(R.string.progress_today, toGo, doneToday)
        }
        if (doneToday == 0) {
            binding.progress.visibility = View.GONE
        } else {
            val value = 1000 * doneToday / (doneToday + toGo)
            val wasVisible = binding.progress.visibility == View.VISIBLE
            binding.progress.visibility = View.VISIBLE
            binding.progress.setProgressCompat(value, wasVisible)
        }
    }

    // Bij terugkeren naar de app (bijv. de volgende dag) de voortgang opnieuw berekenen.
    override fun onResume() {
        super.onResume()
        updateProgress(list.visible.size)
    }

    private fun refresh() {
        val visible = list.visible
        adapter.submit(visible)
        binding.empty.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
        if (quantityFor != null && visible.none { it.id == quantityFor }) hideQuantityBar()
        updateProgress(visible.size)
        suggestions.clear()
        suggestions.addAll(list.checkedOffTexts.sortedBy { it.lowercase() })
        suggestions.notifyDataSetChanged()
    }

    private inner class TouchCallback : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN,
        ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
    ) {
        private var dragFrom = -1
        private var dragTo = -1

        private val checkOffColor = ContextCompat.getColor(this@MainActivity, R.color.check_off_bg)
        private val deleteColor = ContextCompat.getColor(this@MainActivity, R.color.delete_bg)
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bgRect = RectF()
        private val density = resources.displayMetrics.density
        private val cornerRadius = 18 * density
        private val liftZ = 8 * density
        private val checkOffIcon = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_check_off)!!
        private val deleteIcon = ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_delete)!!

        override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val from = vh.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from < 0 || to < 0) return false
            if (dragFrom == -1) dragFrom = from
            dragTo = to
            adapter.moveVisual(from, to)
            return true
        }

        // Standaard moet je een item half over het scherm vegen; een kwart is genoeg.
        override fun getSwipeThreshold(vh: RecyclerView.ViewHolder) = 0.25f

        // Een snelle veeg (flick) telt al bij een lagere snelheid.
        override fun getSwipeEscapeVelocity(defaultValue: Float) = defaultValue * 0.5f

        override fun onSelectedChanged(vh: RecyclerView.ViewHolder?, actionState: Int) {
            super.onSelectedChanged(vh, actionState)
            if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                vh.itemView.animate().scaleX(1.03f).scaleY(1.03f).translationZ(liftZ).setDuration(150).start()
            }
        }

        override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
            super.clearView(rv, vh)
            vh.itemView.animate().scaleX(1f).scaleY(1f).translationZ(0f).setDuration(150).start()
            if (dragFrom != -1 && dragTo != -1 && dragFrom != dragTo) {
                list.moveVisible(dragFrom, dragTo)
                storage.save(list)
            }
            dragFrom = -1
            dragTo = -1
        }

        override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
            val item = adapter.itemAt(vh.bindingAdapterPosition)
            if (direction == ItemTouchHelper.RIGHT) { // rechts = afvinken, links = verwijderen
                list.checkOff(item.id)
                changed()
                showUndo(getString(R.string.checked_off, item.text)) { list.undoCheckOff(item.id); changed() }
            } else {
                val removed = list.delete(item.id)
                changed()
                showUndo(getString(R.string.deleted, item.text)) {
                    removed?.let { (index, it) -> list.restoreDeleted(index, it); changed() }
                }
            }
        }

        override fun onChildDraw(
            c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder,
            dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean,
        ) {
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX != 0f) {
                val v = vh.itemView
                val icon = if (dX > 0) checkOffIcon else deleteIcon
                bgPaint.color = if (dX > 0) checkOffColor else deleteColor
                val margin = (v.height - icon.intrinsicHeight) / 2
                val inset = (8 * density).toInt()
                val top = v.top + margin
                if (dX < 0) {
                    icon.setBounds(v.right - margin - icon.intrinsicWidth, top, v.right - margin, top + icon.intrinsicHeight)
                } else {
                    icon.setBounds(v.left + margin, top, v.left + margin + icon.intrinsicWidth, top + icon.intrinsicHeight)
                }
                // Afgeronde achtergrond ter grootte van de kaart, alleen zichtbaar aan de veegkant.
                bgRect.set(v.left.toFloat(), v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat())
                c.save()
                if (dX < 0) c.clipRect(v.right + dX - cornerRadius, v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat())
                else c.clipRect(v.left.toFloat(), v.top.toFloat(), v.left + dX + cornerRadius, v.bottom.toFloat())
                c.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)
                c.restore()
                c.save()
                if (dX < 0) c.clipRect(v.right + dX.toInt() + inset, v.top, v.right, v.bottom)
                else c.clipRect(v.left, v.top, v.left + dX.toInt() - inset, v.bottom)
                icon.draw(c)
                c.restore()
            }
            super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive)
        }
    }

    companion object {
        private const val UNDO_DURATION_MS = 6000
    }
}
