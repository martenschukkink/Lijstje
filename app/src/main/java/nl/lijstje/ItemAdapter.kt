package nl.lijstje

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import nl.lijstje.databinding.ItemRowBinding
import java.util.Collections

class ItemAdapter(
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
    private val onClick: (Item) -> Unit,
) : RecyclerView.Adapter<ItemAdapter.Holder>() {

    private val items = mutableListOf<Item>()

    init {
        setHasStableIds(true)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newItems: List<Item>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun itemAt(position: Int): Item = items[position]

    /** Alleen visueel verplaatsen tijdens het slepen; opslaan gebeurt bij loslaten. */
    fun moveVisual(from: Int, to: Int) {
        Collections.swap(items, from, to)
        notifyItemMoved(from, to)
    }

    override fun getItemCount() = items.size
    // Stabiele, numerieke id per item-id (nodig voor RecyclerView-animaties).
    override fun getItemId(position: Int) = stableIds.getOrPut(items[position].id) { stableIds.size.toLong() }
    private val stableIds = HashMap<String, Long>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context
        holder.binding.text.text = item.text
        holder.binding.quantity.visibility = if (item.quantity != null) View.VISIBLE else View.GONE
        holder.binding.quantity.text = item.quantity?.let { formatQuantity(it) }
        holder.binding.root.setOnClickListener { onClick(item) }
        val (bg, fg) = BADGE_COLORS[Math.floorMod(item.id.hashCode(), BADGE_COLORS.size)]
        holder.binding.badge.text = initial(item.text)
        holder.binding.badge.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
        holder.binding.badge.setTextColor(ContextCompat.getColor(context, fg))
        holder.binding.dragHandle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) onStartDrag(holder)
            false
        }
    }

    private fun initial(text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return ""
        return t.substring(0, Character.charCount(t.codePointAt(0))).uppercase()
    }

    class Holder(val binding: ItemRowBinding) : RecyclerView.ViewHolder(binding.root)

    companion object {
        /** Kleur per item (op id, zodat de kleur meeverhuist bij slepen). */
        private val BADGE_COLORS = listOf(
            R.color.badge1_bg to R.color.badge1_fg,
            R.color.badge2_bg to R.color.badge2_fg,
            R.color.badge3_bg to R.color.badge3_fg,
            R.color.badge4_bg to R.color.badge4_fg,
            R.color.badge5_bg to R.color.badge5_fg,
            R.color.badge6_bg to R.color.badge6_fg,
        )
    }
}
