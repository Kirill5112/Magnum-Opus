package diploma.work.magnum_opus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.settings.AppPreferences.completedIsHide
import diploma.work.magnum_opus.MaterialViewActivity.Companion.deleteMaterial
import diploma.work.magnum_opus.adapter.MaterialAdapter
import diploma.work.magnum_opus.adapter.ListActionListener
import diploma.work.magnum_opus.databinding.ActivityMainBinding
import diploma.work.magnum_opus.db.DatabaseHelper
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.settings.AppPreferences.sortId
import diploma.work.magnum_opus.settings.AppPreferences.sortIsIncreasing
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import java.util.Locale

class MainActivity : BaseActivity<ActivityMainBinding>(), ListActionListener {
    private val db = DatabaseHelper(this@MainActivity)
    private lateinit var items: MutableList<ItemOfMaterialAdapter>
    private lateinit var materialAdapter: MaterialAdapter

    override fun createBinding(layoutInflater: LayoutInflater): ActivityMainBinding =
        ActivityMainBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission()
        }

        createNotificationChannel()

        items = db.getItemsOfMaterialAdapterList(this@MainActivity)
        with(binding) {
            btnNew.setOnClickListener {
                it.pressAnimation()
                val intent = Intent(this@MainActivity, AdditionActivity::class.java)
                startActivity(intent)
            }

            /**
             * меню только для btnMore кнопки
             */
            val more = createPopupMenuMore(btnMore)
            btnMore.setOnClickListener {
                it.pressAnimation()
                more.show()
            }
            materialAdapter = MaterialAdapter(items, this@MainActivity)
            recyclerView.apply {
                layoutManager = LinearLayoutManager(this@MainActivity)
                adapter = materialAdapter
            }
            val filter = createPopupMenuFilter(btnFilter)
            btnFilter.setOnClickListener { it.pressAnimation(); filter.show() }
            if (items.isEmpty()) {
                recyclerView.visibility = View.INVISIBLE
                noMaterialsTv.visibility = View.VISIBLE
                return
            }

            btnDel.setOnClickListener {
                val selectedItems = materialAdapter.getSelectedItems()
                for (item in selectedItems) {
                    val index = items.indexOf(item)
                    if (index != -1) {
                        items.removeAt(index)
                        materialAdapter.notifyItemRemoved(index)
                    }
                    deleteMaterial(this@MainActivity, item.id)
                }
                materialAdapter.clearSelection()
                isSelectionMode(false)
            }
            btnLeft.setOnClickListener {
                materialAdapter.clearSelection()
                isSelectionMode(false)
            }
        }
    }

    /**
     * Список перезагружается при каждом возврате на экран,
     * чтобы отражать изменения, выполненные на других экранах.
     */
    override fun onResume() {
        super.onResume()
        updateList()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_DENIED
        ) { // Android 13+
            val requestPermissionLauncher = registerForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted: Boolean ->
                if (isGranted) {
                    Toast.makeText(
                        this,
                        R.string.notification_permission_granted,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        R.string.notification_permission_denied,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name: CharSequence = getString(R.string.notification_channel_name)
            val description = getString(R.string.notification_channel_description)
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("MagnumOpus", name, importance)
            channel.description = description
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun isSelectionMode(isSelectionMode: Boolean) {
        with(binding) {
            if (isSelectionMode) {
                btnNew.visibility = View.GONE
                mainTitle.visibility = View.GONE
                btnFilter.visibility = View.GONE
                btnMore.visibility = View.GONE
                btnDel.visibility = View.VISIBLE
                btnLeft.visibility = View.VISIBLE
                mainCounter.visibility = View.VISIBLE
            } else {
                btnNew.visibility = View.VISIBLE
                mainTitle.visibility = View.VISIBLE
                btnFilter.visibility = View.VISIBLE
                btnMore.visibility = View.VISIBLE
                btnDel.visibility = View.GONE
                btnLeft.visibility = View.GONE
                mainCounter.visibility = View.GONE
            }
        }
    }

    override fun changeCounter(count: Int) {
        binding.mainCounter.text = String.format(Locale.getDefault(), "%d", count)
    }

    companion object {
        private const val ID_HIDE_COMPLETED = 1
        private const val ID_SORT = 2
        const val ID_SORT_DATE = 3
        const val ID_SORT_NAME = 4
        const val ID_SORT_TIMESTAMP = 5
        private const val ID_INTERVALS = 7
    }

    private fun createPopupMenuFilter(
        view: View
    ): PopupMenu {
        val popupMenu = PopupMenu(view.context, view)

        val hideCompletedItem =
            popupMenu.menu.add(1, ID_HIDE_COMPLETED, Menu.NONE, getString(R.string.hide_completed))
        hideCompletedItem.isCheckable = true
        hideCompletedItem.isChecked = completedIsHide
        val sortSubMenu =
            popupMenu.menu.addSubMenu(3, ID_SORT, Menu.NONE, getString(R.string.sort))
        sortSubMenu.add(3, ID_SORT_DATE, Menu.NONE, getString(R.string.sort_by_date))
        sortSubMenu.add(3, ID_SORT_NAME, Menu.NONE, getString(R.string.sort_by_name))
        sortSubMenu.add(3, ID_SORT_TIMESTAMP, Menu.NONE, getString(R.string.sort_by_timestamp))
        val sortUp = AppCompatResources.getDrawable(this, R.drawable.ic_sort_up)
        val sortDown = AppCompatResources.getDrawable(this, R.drawable.ic_sort_down)
        popupMenu.menu.findItem(sortId).icon = if (sortIsIncreasing) sortUp else sortDown
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_HIDE_COMPLETED -> {
                    completedIsHide = !it.isChecked
                    it.isChecked = completedIsHide
                }

                ID_SORT_NAME, ID_SORT_DATE, ID_SORT_TIMESTAMP -> {
                    setSortIconAndID(popupMenu, it)
                }
            }
            updateList()
            return@setOnMenuItemClickListener true
        }
        return popupMenu
    }

    /**
     * Этот метод устанавливает правильную иконку(возрастание/убывание), а также сохраняет настройки сортировки.
     * @param popupMenu меню
     * @param item нажатый элемент меню
     * @return возвращает true, если тип сортировки не изменился, иначе false
     */
    private fun setSortIconAndID(popupMenu: PopupMenu, item: MenuItem) {
        val sortUp = AppCompatResources.getDrawable(this, R.drawable.ic_sort_up)
        if (sortId == item.itemId) {
            val sortDown = AppCompatResources.getDrawable(this, R.drawable.ic_sort_down)
            item.icon = if (sortIsIncreasing) sortDown else sortUp
            sortIsIncreasing = !sortIsIncreasing
        } else {
            item.icon = sortUp
            sortIsIncreasing = true
            popupMenu.menu.findItem(sortId).icon = null
            sortId = item.itemId
        }
    }

    private fun updateList() {
        val size = items.size
        items.clear()
        items.addAll(db.getItemsOfMaterialAdapterList(this@MainActivity))
        val range = if (items.size > size) items.size else size
        materialAdapter.notifyItemRangeChanged(0, range)
        if (items.isEmpty()) {
            findViewById<RecyclerView>(R.id.recycler_view).visibility = View.INVISIBLE
            findViewById<TextView>(R.id.no_Materials_tv).visibility = View.VISIBLE
        }
        else{
            findViewById<RecyclerView>(R.id.recycler_view).visibility = View.VISIBLE
            findViewById<TextView>(R.id.no_Materials_tv).visibility = View.INVISIBLE
        }
    }

    private fun createPopupMenuMore(
        view: View
    ): PopupMenu {
        val popupMenu = PopupMenu(view.context, view)
        popupMenu.menu.add(2, ID_INTERVALS, Menu.NONE, getString(R.string.intervals_label))
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_INTERVALS -> {
                    val intent = Intent(this@MainActivity, IntervalsActivity::class.java)
                    startActivity(intent)
                }
            }
            return@setOnMenuItemClickListener true
        }
        return popupMenu
    }
}