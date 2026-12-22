package diploma.work.magnum_opus.adapter

import android.graphics.Color
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Description
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.item.ItemOfRepetitionAdapter
import diploma.work.magnum_opus.item.RepetitionRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Адаптер экрана просмотра материала: текст, заголовок таблицы,
 * строки повторений и график.
 *
 * Тип строки задаётся моделью [RepetitionRow], поэтому адаптеру не нужно
 * вычислять его по позиции.
 */
class RepetitionAdapter : ListAdapter<RepetitionRow, RecyclerView.ViewHolder>(DIFF_CALLBACK) {

    class TextViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tv: TextView = itemView.findViewById(R.id.mv_item_text_MTV)
    }

    class TableTitleViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val container: LinearLayout = itemView.findViewById(R.id.mv_item_table_title_container)
    }

    class ChartViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val chart: LineChart = itemView.findViewById(R.id.lineChart)
    }

    class ItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val number: TextView = itemView.findViewById(R.id.mv_item_list_number)
        val valuation: TextView = itemView.findViewById(R.id.mv_item_list_valuation)
        val date: TextView = itemView.findViewById(R.id.mv_item_list_date)
        val time: TextView = itemView.findViewById(R.id.mv_item_list_time)
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is RepetitionRow.Text -> TYPE_TEXT
        is RepetitionRow.TableTitle -> TYPE_TABLE_TITLE
        is RepetitionRow.Chart -> TYPE_CHART
        is RepetitionRow.Item -> TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TYPE_TEXT -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.mv_item_text, parent, false)
                TextViewHolder(view)
            }

            TYPE_ITEM -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.mv_item_list, parent, false)
                ItemViewHolder(view)
            }

            TYPE_CHART -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.mv_item_chart, parent, false)
                ChartViewHolder(view)
            }

            TYPE_TABLE_TITLE -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.mv_item_table_title, parent, false)
                TableTitleViewHolder(view)
            }

            else -> throw IllegalArgumentException("Invalid view type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is RepetitionRow.Text -> bindText(holder as TextViewHolder, row)
            is RepetitionRow.TableTitle -> bindTableTitle(holder as TableTitleViewHolder)
            is RepetitionRow.Item -> bindItem(holder as ItemViewHolder, row)
            is RepetitionRow.Chart -> bindChart(holder as ChartViewHolder, row)
        }
    }

    private fun bindText(holder: TextViewHolder, row: RepetitionRow.Text) {
        holder.tv.apply {
            if (row.content.isNotBlank()) {
                setTextColor(ContextCompat.getColor(context, R.color.black))
                text = row.content
            } else {
                setTextColor(ContextCompat.getColor(context, R.color.secondText))
                text = context.getString(R.string.content_empty)
            }
            setBackgroundColor(Color.WHITE)
        }
    }

    private fun bindTableTitle(holder: TableTitleViewHolder) {
        holder.container.visibility = View.VISIBLE
    }

    private fun bindItem(holder: ItemViewHolder, row: RepetitionRow.Item) {
        holder.apply {
            number.text = String.format(Locale.getDefault(), "%d", row.number)
            valuation.text = String.format(Locale.getDefault(), "%d", row.data.valuation)
            date.text = convertMillisToDate(row.data.timestamp)
            time.text = convertMillisToTime(row.data.timestamp)
        }
    }

    private fun bindChart(holder: ChartViewHolder, row: RepetitionRow.Chart) {
        val chart = holder.chart
        if (row.repetitions.size < MIN_REPETITIONS_FOR_CHART) {
            chart.visibility = View.GONE
            return
        }
        chart.visibility = View.VISIBLE
        val entries = row.repetitions.map { repetition ->
            Entry(repetition.timestamp.toFloat(), repetition.valuation.toFloat())
        }
        val context = holder.itemView.context
        val dataSet = LineDataSet(
            entries.toMutableList(),
            context.getString(R.string.chart_series_name)
        )
        val desc = Description()
        desc.text = context.getString(R.string.chart_description)
        dataSet.color = Color.BLUE
        chart.apply {
            xAxis.valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String {
                    val date = Date(value.toLong())
                    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        android.icu.text.SimpleDateFormat(
                            "dd.MM",
                            Locale.getDefault()
                        )
                            .format(date)
                    } else {
                        "old"
                    }
                }
            }
            data = LineData(dataSet)
            description = desc
        }
    }

    private fun convertMillisToDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        val date = Date(millis)
        return sdf.format(date)
    }

    private fun convertMillisToTime(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val date = Date(millis)
        return sdf.format(date)
    }

    companion object {
        const val TYPE_TEXT = 0
        const val TYPE_ITEM = 1
        const val TYPE_CHART = 2
        const val TYPE_TABLE_TITLE = 3

        /** График скрывается, если повторений меньше этого числа. */
        const val MIN_REPETITIONS_FOR_CHART = 3

        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RepetitionRow>() {
            override fun areItemsTheSame(oldItem: RepetitionRow, newItem: RepetitionRow): Boolean {
                if (oldItem is RepetitionRow.Item && newItem is RepetitionRow.Item)
                    return oldItem.number == newItem.number
                return oldItem::class == newItem::class
            }

            override fun areContentsTheSame(oldItem: RepetitionRow, newItem: RepetitionRow): Boolean =
                oldItem == newItem
        }
    }
}