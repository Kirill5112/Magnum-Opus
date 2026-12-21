package diploma.work.magnum_opus

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.adapter.InterActionListener
import diploma.work.magnum_opus.adapter.InterAdapter
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.databinding.ActivityIntervalsViewBinding
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlinx.coroutines.launch
import kotlin.properties.Delegates

class IntervalsViewActivity : BaseActivity<ActivityIntervalsViewBinding>(), InterActionListener {
    private val intervalsRepository by lazy { IntervalsRepository(this@IntervalsViewActivity) }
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

        val intervalsId = intent.getLongExtra("EXTRA_INTERVALS_ID_LONG", -1L)
        if (intervalsId == -1L) {
            Toast.makeText(this, R.string.error_no_id, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        id = intervalsId
        lifecycleScope.launch {
            val intervals = intervalsRepository.getIntervalsObject(id)
            if (intervals == null) {
                Toast.makeText(this@IntervalsViewActivity, R.string.intervals_not_found, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            delays = intervalsRepository.getDelayList(id)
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
                    addDelay()
                }
                interViewNew.setOnClickListener {
                    addDelay()
                }
                intervalsViewInfo.setOnClickListener {
                    it.pressAnimation()
                }
            }
        }
    }

    private fun addDelay() {
        delays.add(30L)
        interAdapter.apply {
            notifyItemInserted(delays.size - 1)
            notifyItemChanged(delays.size - 2)
        }
        text.text = getDeclinationText(delays.size)
        val number = delays.size
        lifecycleScope.launch {
            intervalsRepository.saveInter(id, number, 30L)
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
        interAdapter.apply {
            notifyItemRemoved(number - 1)
            notifyItemChanged(number - 2)
        }
        text.text = getDeclinationText(delays.size)
        lifecycleScope.launch {
            intervalsRepository.deleteIntervalDelay(id, number)
        }
    }

    override fun saveInter(number: Int, delay: Long) {
        delays[number - 1] = delay
        interAdapter.notifyItemChanged(number - 1)
        lifecycleScope.launch {
            intervalsRepository.saveInter(id, number, delay)
        }
    }
}
