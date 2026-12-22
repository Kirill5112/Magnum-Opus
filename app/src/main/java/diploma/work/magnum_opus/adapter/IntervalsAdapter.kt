package diploma.work.magnum_opus.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.item.IntervalsRow
import diploma.work.magnum_opus.model.Intervals
import diploma.work.magnum_opus.ui.common.pressAnimation

/**
 * Адаптер списка наборов интервалов.
 *
 * Список и выделенные id приходят снаружи из ViewModel, адаптер только
 * отображает их и сообщает о нажатиях через колбэки.
 */
class IntervalsAdapter(
    /** Нажатие на кнопку набора: всегда открыть набор. */
    private val onOpen: (Intervals) -> Unit = {},
    /** Нажатие на элемент: открыть набор либо переключить выбор. */
    private val onItemClick: (Intervals) -> Unit = {},
    /** Долгое нажатие: переключить выбор. */
    private val onItemLongClick: (Intervals) -> Unit = {}
) : ListAdapter<IntervalsRow, IntervalsAdapter.ViewHolder>(DIFF_CALLBACK) {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.intervalsTitle)
        val quantity: TextView = view.findViewById(R.id.intervalsQuantity)
        val btn: ImageButton = view.findViewById(R.id.intervalsBtn)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.intervals_item, parent, false)
        return ViewHolder(view)
    }

    /** Передаёт в адаптер списки наборов и выделенных id. */
    fun submit(items: List<Intervals>, selectedIds: Set<Long>) {
        submitList(items.map { IntervalsRow(it, it.id in selectedIds) })
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = getItem(position)
        val item = row.intervals
        holder.apply {
            title.text = item.title
            quantity.text = item.quantity.toString()
            itemView.apply {
                isSelected = row.isSelected
                setBackgroundColor(if (row.isSelected) Color.LTGRAY else Color.WHITE)
                btn.setOnClickListener {
                    it.pressAnimation()
                    onOpen(item)
                }
                setOnLongClickListener {
                    onItemLongClick(item)
                    true
                }
                setOnClickListener {
                    onItemClick(item)
                }
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<IntervalsRow>() {
            override fun areItemsTheSame(oldItem: IntervalsRow, newItem: IntervalsRow): Boolean =
                oldItem.intervals.id == newItem.intervals.id

            override fun areContentsTheSame(oldItem: IntervalsRow, newItem: IntervalsRow): Boolean =
                oldItem == newItem
        }
    }
}