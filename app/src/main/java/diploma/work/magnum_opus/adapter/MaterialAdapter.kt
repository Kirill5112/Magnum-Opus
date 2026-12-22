package diploma.work.magnum_opus.adapter

import android.content.Context
import android.graphics.Color
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.item.MaterialRow
import diploma.work.magnum_opus.ui.common.pressAnimation
import java.util.Calendar
import java.util.Locale

/**
 * Адаптер списка материалов.
 *
 * Состояние (список и выделенные id) приходит снаружи из ViewModel,
 * адаптер только отображает его и сообщает о нажатиях через колбэки.
 */
class MaterialAdapter(
    /** Нажатие на элемент: открыть материал либо переключить выбор. */
    private val onItemClick: (ItemOfMaterialAdapter) -> Unit = {},
    /** Нажатие на кнопку повторения: открыть повторение либо переключить выбор. */
    private val onRepeatClick: (ItemOfMaterialAdapter) -> Unit = {},
    /** Долгое нажатие: переключить выбор. */
    private val onItemLongClick: (ItemOfMaterialAdapter) -> Unit = {}
) : ListAdapter<MaterialRow, MaterialAdapter.ViewHolder>(DIFF_CALLBACK) {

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

    /** Передаёт в адаптер список материалов и набор выделенных id. */
    fun submit(items: List<ItemOfMaterialAdapter>, selectedIds: Set<Long>) {
        submitList(items.map { MaterialRow(it, it.id in selectedIds) })
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, position: Int) {
        viewHolder.cancelTimer()
        val row = getItem(position)
        val item = row.item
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
                isSelected = row.isSelected
                setBackgroundColor(if (row.isSelected) Color.LTGRAY else Color.WHITE)
                if (item.title.isNotBlank()) {
                    // Цвет сбрасывается: ViewHolder переиспользуется строками без заголовка.
                    textView.setTextColor(ContextCompat.getColor(context, R.color.black))
                    textView.text = item.title
                } else {
                    textView.setTextColor(ContextCompat.getColor(context, R.color.secondText))
                    textView.text = context.getString(R.string.no_title)
                }
                setOnClickListener { onItemClick(item) }
                setOnLongClickListener {
                    onItemLongClick(item)
                    true
                }
                btnRep.setOnClickListener {
                    it.pressAnimation()
                    onRepeatClick(item)
                }
                btnRep.setOnLongClickListener {
                    onItemLongClick(item)
                    true
                }
            }
        }
    }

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

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<MaterialRow>() {
            override fun areItemsTheSame(oldItem: MaterialRow, newItem: MaterialRow): Boolean =
                oldItem.item.id == newItem.item.id

            override fun areContentsTheSame(oldItem: MaterialRow, newItem: MaterialRow): Boolean =
                oldItem == newItem
        }
    }
}