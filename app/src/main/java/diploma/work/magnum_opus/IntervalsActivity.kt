package diploma.work.magnum_opus

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.adapter.IntervalsAdapter
import diploma.work.magnum_opus.adapter.ListActionListener
import diploma.work.magnum_opus.databinding.ActivityIntervalsBinding
import diploma.work.magnum_opus.db.DatabaseHelper
import diploma.work.magnum_opus.dialog.CreateIntervalsDialog
import diploma.work.magnum_opus.model.Intervals
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import java.util.Locale

class IntervalsActivity : BaseActivity<ActivityIntervalsBinding>(), ListActionListener,
    CreateIntervalsDialog.OnIntervalsCreatedListener {
    private val db = DatabaseHelper(this@IntervalsActivity)
    private lateinit var items: MutableList<Intervals>

    override fun createBinding(layoutInflater: LayoutInflater): ActivityIntervalsBinding =
        ActivityIntervalsBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        items = db.getIntervalsList()
        val intervalsAdapter = IntervalsAdapter(items, this@IntervalsActivity)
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
                val selectedItems = intervalsAdapter.getSelectedItems()
                for (item in selectedItems) {
                    if (db.deleteIntervals(item.id)) {
                        val index = items.indexOf(item)
                        if (index != -1) {
                            items.removeAt(index)
                            intervalsAdapter.notifyItemRemoved(index)
                        }
                    } else
                        Toast.makeText(
                            this@IntervalsActivity,
                            R.string.intervals_in_use,
                            Toast.LENGTH_SHORT
                        ).show()
                }
                intervalsAdapter.clearSelection()
                isSelectionMode(false)
            }

            interBtnCancel.setOnClickListener {
                intervalsAdapter.clearSelection()
                isSelectionMode(false)
            }
        }
    }

    override fun onIntervalsCreated(title: String) {
        val id = db.saveIntervals(title, null)
        if (id == null)
            Toast.makeText(
                this,
                R.string.intervals_create_failed,
                Toast.LENGTH_SHORT
            ).show()
        else {
            db.saveInter(id, 1, 0L)
            items.add(
                Intervals(
                    id = id,
                    title = title,
                    quantity = 0,
                    desc = null
                )
            )
            val adapter = binding.intervalsList.adapter as IntervalsAdapter
            adapter.notifyItemInserted(items.size - 1)
            val intent = Intent(this, IntervalsViewActivity::class.java)
            intent.putExtra("EXTRA_INTERVALS_ID_LONG", id)
            startActivity(intent)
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