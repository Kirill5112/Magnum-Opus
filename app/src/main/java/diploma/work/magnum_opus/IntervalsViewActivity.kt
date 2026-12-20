package diploma.work.magnum_opus

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.adapter.InterActionListener
import diploma.work.magnum_opus.adapter.InterAdapter
import diploma.work.magnum_opus.databinding.ActivityIntervalsViewBinding
import diploma.work.magnum_opus.db.DatabaseHelper
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlin.properties.Delegates

class IntervalsViewActivity : BaseActivity<ActivityIntervalsViewBinding>(), InterActionListener {
    private val db = DatabaseHelper(this@IntervalsViewActivity)
    private var id by Delegates.notNull<Long>()
    private lateinit var delays: MutableList<Long>
    private lateinit var interAdapter: InterAdapter
    private val text
        get() = binding.interViewCount

    /** На экране есть редактируемые поля — учитываем высоту клавиатуры. */
    override val imeAware: Boolean = true

    override fun createBinding(layoutInflater: LayoutInflater): ActivityIntervalsViewBinding =
        ActivityIntervalsViewBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        id = intent.getLongExtra("EXTRA_INTERVALS_ID_LONG", -1L)
        if (id == -1L) {
            Toast.makeText(this, R.string.error_no_id, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val intervals = db.getIntervalsObject(id)
        if (intervals == null) {
            Toast.makeText(this, R.string.intervals_not_found, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        delays = db.getDelayList(id)
        interAdapter = InterAdapter(delays, this@IntervalsViewActivity)
        with(binding) {
            intervalsViewTitle.text = intervals.title
            interViewCount.text = getDeclinationText(intervals.quantity)
            interList.apply {
                layoutManager = LinearLayoutManager(this@IntervalsViewActivity)
                adapter = interAdapter
            }
            intervalsViewBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
            interViewBtnNew.setOnClickListener {
                it.pressAnimation()
                delays.add(30L)
                interAdapter.apply {
                    notifyItemInserted(delays.size - 1)
                    notifyItemChanged(delays.size - 2)
                }
                db.saveInter(id, delays.size, 30L)
                intervals.quantity = delays.size
                interViewCount.text = getDeclinationText(delays.size)
            }
            interViewNew.setOnClickListener{
                delays.add(30L)
                interAdapter.apply {
                    notifyItemInserted(delays.size - 1)
                    notifyItemChanged(delays.size - 2)
                }
                db.saveInter(id, delays.size, 30L)
                intervals.quantity = delays.size
                interViewCount.text = getDeclinationText(delays.size)
            }
            intervalsViewInfo.setOnClickListener{
                it.pressAnimation()
            }
        }
    }

    private fun getDeclinationText(count: Int): String {
        return when {
            count == 1 -> "1 интервал"
            count == 0 -> "0 интервалов"
            count in 2..4 -> "$count интервала"
            count in 5..20 -> "$count интервалов"
            count > 20 && count % 10 == 1 -> "$count интервал"
            count > 20 && count % 10 in 2..4 -> "$count интервала"
            (count > 20 && count % 10 in 5..9) || count % 10 == 0 -> "$count интервалов"
            else -> "ошибка"
        }
    }

    override fun deleteInter(number: Int) {
        delays.removeAt(number - 1)
        interAdapter.notifyItemRemoved(number - 1)
        interAdapter.notifyItemChanged(number - 2)
        db.deleteIntervalDelay(id, number)
        text.text =  getDeclinationText(delays.size)
    }

    override fun saveInter(number: Int, delay: Long) {
        delays[number - 1] = delay
        interAdapter.notifyItemChanged(number - 1)
        db.saveInter(id, number, delay)
    }
}