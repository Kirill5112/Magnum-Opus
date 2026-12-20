package diploma.work.magnum_opus.adapter

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.MaterialViewActivity
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.RepetitionActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import java.util.Calendar
import java.util.Locale


interface ListActionListener {
    fun isSelectionMode(isSelectionMode: Boolean)
    fun changeCounter(count: Int)
}

class MaterialAdapter(
    private val items: List<ItemOfMaterialAdapter>,
    private val listener: ListActionListener
) :
    RecyclerView.Adapter<MaterialAdapter.ViewHolder>() {

    private val selectedItems: MutableSet<Int> = mutableSetOf()
    private var isSelectionMode = false

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val textView: TextView = view.findViewById(R.id.itemTextView)
        val timerTV: TextView = view.findViewById(R.id.itemTimerTV)
        val btnRep: ImageButton = view.findViewById(R.id.item_btn)

        /**
         * Время повторения материала. Используется для перезапуска таймера
         * при повторном прикреплении ViewHolder к окну.
         */
        var timestamp: Long = 0L

        /**
         * Таймер конкретного ViewHolder. Отменяется перед повторной привязкой
         * и при возврате ViewHolder в пул, чтобы не обновлять чужие элементы.
         */
        var timer: CountDownTimer? = null

        fun cancelTimer() {
            timer?.cancel()
            timer = null
        }
    }

    override fun onCreateViewHolder(viewGroup: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(viewGroup.context)
            .inflate(R.layout.text_row_item, viewGroup, false)
        return ViewHolder(view)
    }

    private fun selectionMode(position: Int) {
        if (selectedItems.contains(position)) {
            selectedItems.remove(position)
            listener.changeCounter(selectedItems.size)
            if (selectedItems.isEmpty()) {
                isSelectionMode = false
                listener.isSelectionMode(false)
            }
        } else {
            selectedItems.add(position)
            listener.changeCounter(selectedItems.size)
            if (!isSelectionMode) {
                isSelectionMode = true
                listener.isSelectionMode(true)
            }
        }
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, position: Int) {
        viewHolder.cancelTimer()
        val item = items[position]
        viewHolder.timestamp = item.timestamp
        val trigger = item.timestamp - System.currentTimeMillis()
        toggleVisibilityBtn(trigger <= 0, viewHolder)
        viewHolder.apply {
            if (trigger > 0)
                startCountDownTimer(viewHolder, trigger)
            else if (item.isCompleted) {
                toggleVisibilityBtn(false, viewHolder)
                timerTV.text = itemView.context.getString(R.string.completed)
            }
            itemView.apply {
                isSelected = selectedItems.contains(position)
                setBackgroundColor(
                    if (selectedItems.contains(position)) Color.LTGRAY else Color.WHITE
                )
                if (item.title.isNotBlank())
                    textView.text = item.title
                else{
                    textView.setTextColor(ContextCompat.getColor(context, R.color.secondText))
                    textView.text = context.getString(R.string.no_title)
                }
                setOnClickListener {
                    if (isSelectionMode) {
                        selectionMode(position)
                        notifyItemChanged(position)
                    } else {
                        val intent = Intent(context, MaterialViewActivity::class.java)
                        intent.putExtra("EXTRA_ID_LONG", item.id)
                        context.startActivity(intent)
                    }
                }
                setOnLongClickListener {
                    selectionMode(position)
                    notifyItemChanged(position)
                    true
                }
                btnRep.setOnClickListener {
                    if (isSelectionMode) {
                        selectionMode(position)
                        notifyItemChanged(position)
                    } else {
                        it.pressAnimation()
                        val intent = Intent(context, RepetitionActivity::class.java)
                        intent.putExtra("EXTRA_ID_LONG", item.id)
                        context.startActivity(intent)
                    }
                }
                btnRep.setOnLongClickListener {
                    selectionMode(position)
                    notifyItemChanged(position)
                    true
                }
            }
        }
    }

    override fun getItemCount() = items.size

    override fun onViewRecycled(holder: ViewHolder) {
        super.onViewRecycled(holder)
        holder.cancelTimer()
    }

    override fun onViewAttachedToWindow(holder: ViewHolder) {
        super.onViewAttachedToWindow(holder)
        val trigger = holder.timestamp - System.currentTimeMillis()
        if (trigger > 0 && holder.timer == null)
            startCountDownTimer(holder, trigger)
    }

    fun getSelectedItems(): List<ItemOfMaterialAdapter> {
        return items.filterIndexed { index, _ -> selectedItems.contains(index) }
    }

    fun clearSelection() {
        selectedItems.clear()
        isSelectionMode = false
        notifyItemRangeChanged(0, itemCount)
    }

    private fun startCountDownTimer(viewHolder: ViewHolder, timeMillis: Long) {
        val context = viewHolder.itemView.context
        viewHolder.timerTV.text = getTimerTime(context, timeMillis)
        viewHolder.timer = object : CountDownTimer(timeMillis, 1000 * 60) {
            override fun onTick(timeM: Long) {
                viewHolder.timerTV.text = getTimerTime(viewHolder.itemView.context, timeM)
            }

            override fun onFinish() {
                toggleVisibilityBtn(true, viewHolder)
            }

        }.start()
    }

    private fun getTimerTime(context: Context, timeInMillis: Long): String {
        val now = System.currentTimeMillis()
        val currentCalendar = Calendar.getInstance().apply {
            this@apply.timeInMillis = now
        }
        val timerCalendar = Calendar.getInstance().apply {
            this@apply.timeInMillis = now + timeInMillis
        }
        return if (currentCalendar.get(Calendar.YEAR) == timerCalendar.get(Calendar.YEAR) &&
            currentCalendar.get(Calendar.DAY_OF_YEAR) == timerCalendar.get(Calendar.DAY_OF_YEAR)
        ) {
            val hours = (timeInMillis / ((1000 * 60 * 59))) % 24
            val minutes = ((timeInMillis / (1000 * 60)) + 1) % 60
            String.format(Locale.getDefault(), "%02d:%02d", hours, minutes)
        } else {
            val day = timerCalendar.get(Calendar.DAY_OF_MONTH)
            val months = context.resources.getStringArray(R.array.months_genitive)
            val month = months[timerCalendar.get(Calendar.MONTH)]
            context.getString(R.string.date_with_day_genitive, day, month)
        }
    }

    private fun toggleVisibilityBtn(btnIsVisible: Boolean, viewHolder: ViewHolder) {
        viewHolder.apply {
            if (btnIsVisible) {
                btnRep.visibility = View.VISIBLE
                timerTV.visibility = View.GONE
            } else {
                btnRep.visibility = View.GONE
                timerTV.visibility = View.VISIBLE
            }
        }
    }

}
