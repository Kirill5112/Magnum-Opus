package diploma.work.magnum_opus

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.adapter.IntervalsAdapter
import diploma.work.magnum_opus.adapter.ListActionListener
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.databinding.ActivityIntervalsBinding
import diploma.work.magnum_opus.dialog.CreateIntervalsDialog
import diploma.work.magnum_opus.model.Intervals
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlinx.coroutines.launch
import java.util.Locale

class IntervalsActivity : BaseActivity<ActivityIntervalsBinding>(), ListActionListener,
    CreateIntervalsDialog.OnIntervalsCreatedListener {
    private val intervalsRepository by lazy { IntervalsRepository(this@IntervalsActivity) }
    private val items = mutableListOf<Intervals>()
    private lateinit var intervalsAdapter: IntervalsAdapter

    override fun createBinding(layoutInflater: LayoutInflater): ActivityIntervalsBinding =
        ActivityIntervalsBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intervalsAdapter = IntervalsAdapter(items, this@IntervalsActivity)
        with(binding) {
            intervalsList.apply {
                layoutManager = LinearLayoutManager(this@IntervalsActivity)
                adapter = intervalsAdapter
            }
            interBtnLeft.setOnClickListener {
                finish()
            }
            interBtnNew.setOnClickListener {
                it.pressAnimation()
                val dialog = CreateIntervalsDialog()
                dialog.show(supportFragmentManager, "createIntervalsDialog")
            }
            intervalsBtnDel.setOnClickListener {
                deleteSelectedIntervals()
            }
            interBtnCancel.setOnClickListener {
                intervalsAdapter.clearSelection()
                isSelectionMode(false)
            }
        }
        observeIntervals()
    }

    /**
     * Подписывается на Flow наборов интервалов: список обновляется
     * после создания или удаления набора.
     */
    private fun observeIntervals() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                intervalsRepository.observeIntervals().collect { newItems ->
                    items.clear()
                    items.addAll(newItems)
                    intervalsAdapter.notifyDataSetChanged()
                }
            }
        }
    }

    private fun deleteSelectedIntervals() {
        val selectedItems = intervalsAdapter.getSelectedItems()
        if (selectedItems.isEmpty()) return
        lifecycleScope.launch {
            for (item in selectedItems) {
                if (!intervalsRepository.deleteIntervals(item.id))
                    Toast.makeText(
                        this@IntervalsActivity,
                        R.string.intervals_in_use,
                        Toast.LENGTH_SHORT
                    ).show()
            }
            intervalsAdapter.clearSelection()
            isSelectionMode(false)
        }
    }

    override fun onIntervalsCreated(title: String) {
        lifecycleScope.launch {
            val id = intervalsRepository.saveIntervals(title, null)
            if (id == null)
                Toast.makeText(
                    this@IntervalsActivity,
                    R.string.intervals_create_failed,
                    Toast.LENGTH_SHORT
                ).show()
            else {
                intervalsRepository.saveInter(id, 1, 0L)
                val intent = Intent(this@IntervalsActivity, IntervalsViewActivity::class.java)
                intent.putExtra("EXTRA_INTERVALS_ID_LONG", id)
                startActivity(intent)
            }
        }
    }

    override fun isSelectionMode(isSelectionMode: Boolean) {
        with(binding) {
            if (isSelectionMode) {
                intervalsContainer.visibility = View.INVISIBLE
                interContainerAlt.visibility = View.VISIBLE
            } else {
                intervalsContainer.visibility = View.VISIBLE
                interContainerAlt.visibility = View.GONE
            }
        }
    }

    override fun changeCounter(count: Int) {
        binding.intervalsCounter.text = String.format(Locale.getDefault(), "%d", count)
    }
}
