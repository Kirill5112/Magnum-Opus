package diploma.work.magnum_opus.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.ai.AiEvaluationRepository
import diploma.work.magnum_opus.data.preferences.PreferencesRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.databinding.ActivityMainBinding
import diploma.work.magnum_opus.domain.model.MaterialSort
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.adapter.MaterialAdapter
import diploma.work.magnum_opus.ui.common.AppViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.ui.viewmodel.MainViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : BaseActivity<ActivityMainBinding>() {

    private val viewModel: MainViewModel by lazy {
        ViewModelProvider(
            this,
            AppViewModelFactory { application ->
                MainViewModel(
                    materialRepository = MaterialRepository.getInstance(application),
                    alarmScheduler = AlarmScheduler(application),
                    preferences = PreferencesRepository.getInstance(application),
                )
            },
        )[MainViewModel::class.java]
    }
    private lateinit var materialAdapter: MaterialAdapter

    override fun createBinding(layoutInflater: LayoutInflater): ActivityMainBinding = ActivityMainBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission()
        }

        createNotificationChannel()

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
            materialAdapter = MaterialAdapter(
                onItemClick = ::onMaterialClick,
                onRepeatClick = ::onMaterialRepeatClick,
                onItemLongClick = { item -> viewModel.toggleSelection(item.id) },
            )
            recyclerView.apply {
                layoutManager = LinearLayoutManager(this@MainActivity)
                adapter = materialAdapter
            }
            val filter = createPopupMenuFilter(btnFilter)
            btnFilter.setOnClickListener {
                it.pressAnimation()
                filter.show()
            }
            btnDel.setOnClickListener { viewModel.deleteSelected() }
            btnLeft.setOnClickListener {
                it.pressAnimation()
                viewModel.clearSelection()
            }
        }

        observeState()
        observeEvents()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_DENIED
        ) { // Android 13+
            val requestPermissionLauncher = registerForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { isGranted: Boolean ->
                if (isGranted) {
                    Toast.makeText(
                        this,
                        R.string.notification_permission_granted,
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        R.string.notification_permission_denied,
                        Toast.LENGTH_SHORT,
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

    /** Одиночное нажатие: в режиме выбора — выделяем элемент, иначе открываем материал. */
    private fun onMaterialClick(item: ItemOfMaterialAdapter) {
        if (viewModel.state.value.isSelectionMode) {
            viewModel.toggleSelection(item.id)
            return
        }
        val intent = Intent(this, MaterialViewActivity::class.java)
        intent.putExtra("EXTRA_ID_LONG", item.id)
        startActivity(intent)
    }

    /** Нажатие на кнопку повторения: в режиме выбора — выделяем, иначе открываем повторение. */
    private fun onMaterialRepeatClick(item: ItemOfMaterialAdapter) {
        if (viewModel.state.value.isSelectionMode) {
            viewModel.toggleSelection(item.id)
            return
        }
        val intent = Intent(this, RepetitionActivity::class.java)
        intent.putExtra("EXTRA_ID_LONG", item.id)
        startActivity(intent)
    }

    private fun renderSelectionMode(isSelectionMode: Boolean) {
        with(binding) {
            btnNew.isVisible = !isSelectionMode
            mainTitle.isVisible = !isSelectionMode
            btnFilter.isVisible = !isSelectionMode
            btnMore.isVisible = !isSelectionMode
            btnDel.isVisible = isSelectionMode
            btnLeft.isVisible = isSelectionMode
            mainCounter.isVisible = isSelectionMode
        }
    }

    private fun renderCounter(count: Int) {
        binding.mainCounter.text = String.format(Locale.getDefault(), "%d", count)
    }

    private fun renderEmptyState(isEmpty: Boolean) {
        binding.recyclerView.isVisible = !isEmpty
        binding.noMaterialsTv.isVisible = isEmpty
    }

    /** Отображает состояние списка и режима выбора. */
    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    materialAdapter.submit(state.items, state.selectedIds)
                    renderSelectionMode(state.isSelectionMode)
                    renderCounter(state.selectedCount)
                    renderEmptyState(state.isEmpty)
                }
            }
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.Failure -> Toast.makeText(
                            this@MainActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        else -> Unit
                    }
                }
            }
        }
    }

    companion object {
        private const val ID_HIDE_COMPLETED = 1
        private const val ID_SORT = 2
        private const val ID_INTERVALS = 7
        private const val ID_AI_SETTINGS = 8
    }

    private fun createPopupMenuFilter(view: View): PopupMenu {
        val popupMenu = PopupMenu(view.context, view)

        val hideCompletedItem =
            popupMenu.menu.add(1, ID_HIDE_COMPLETED, Menu.NONE, getString(R.string.hide_completed))
        hideCompletedItem.isCheckable = true
        hideCompletedItem.isChecked = viewModel.state.value.completedIsHide
        val sortSubMenu =
            popupMenu.menu.addSubMenu(3, ID_SORT, Menu.NONE, getString(R.string.sort))
        sortSubMenu.add(3, MaterialSort.ID_SORT_DATE, Menu.NONE, getString(R.string.sort_by_date))
        sortSubMenu.add(3, MaterialSort.ID_SORT_NAME, Menu.NONE, getString(R.string.sort_by_name))
        sortSubMenu.add(3, MaterialSort.ID_SORT_TIMESTAMP, Menu.NONE, getString(R.string.sort_by_timestamp))
        popupMenu.menu.findItem(viewModel.state.value.sortId).icon =
            if (viewModel.state.value.sortIsIncreasing) {
                sortIcon(R.drawable.ic_sort_up)
            } else {
                sortIcon(
                    R.drawable.ic_sort_down,
                )
            }
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_HIDE_COMPLETED -> {
                    viewModel.setCompletedIsHide(!it.isChecked)
                    it.isChecked = viewModel.state.value.completedIsHide
                }

                MaterialSort.ID_SORT_NAME, MaterialSort.ID_SORT_DATE, MaterialSort.ID_SORT_TIMESTAMP -> {
                    setSortIconAndID(popupMenu, it)
                }
            }
            return@setOnMenuItemClickListener true
        }
        return popupMenu
    }

    private fun sortIcon(drawable: Int) = AppCompatResources.getDrawable(this, drawable)

    /**
     * Этот метод устанавливает правильную иконку(возрастание/убывание), а также сохраняет настройки сортировки.
     * @param popupMenu меню
     * @param item нажатый элемент меню
     */
    private fun setSortIconAndID(popupMenu: PopupMenu, item: MenuItem) {
        val currentSortId = viewModel.state.value.sortId
        if (currentSortId == item.itemId) {
            item.icon = if (viewModel.state.value.sortIsIncreasing) {
                sortIcon(R.drawable.ic_sort_down)
            } else {
                sortIcon(R.drawable.ic_sort_up)
            }
        } else {
            item.icon = sortIcon(R.drawable.ic_sort_up)
            popupMenu.menu.findItem(currentSortId).icon = null
        }
        viewModel.onSortSelected(item.itemId)
    }

    private fun createPopupMenuMore(view: View): PopupMenu {
        val popupMenu = PopupMenu(view.context, view)
        popupMenu.menu.add(2, ID_INTERVALS, Menu.NONE, getString(R.string.intervals_label))
        popupMenu.menu.add(2, ID_AI_SETTINGS, Menu.NONE, getString(R.string.ai_settings))
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_INTERVALS -> {
                    val intent = Intent(this@MainActivity, IntervalsActivity::class.java)
                    startActivity(intent)
                }

                ID_AI_SETTINGS -> showAiServerDialog()
            }
            return@setOnMenuItemClickListener true
        }
        return popupMenu
    }

    /**
     * Диалог настройки адреса ИИ-сервера оценки (FRIDA-Decisions).
     * Позволяет проверить соединение (эндпоинт `/health`) и сохранить новый адрес.
     */
    private fun showAiServerDialog() {
        val repository = AiEvaluationRepository.getInstance(application)
        val input = EditText(this).apply {
            setText(repository.serverUrl.value)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            hint = getString(R.string.ai_server_url_hint)
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.ai_server_url)
            .setView(input)
            .setPositiveButton(R.string.ok) { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    repository.setServerUrl(url)
                    Toast.makeText(this, R.string.ai_server_url_set, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, R.string.ai_server_url_invalid, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.ai_server_check) { _, _ ->
                lifecycleScope.launch {
                    Toast.makeText(this@MainActivity, R.string.ai_server_checking, Toast.LENGTH_SHORT).show()
                    repository.health().onSuccess { info ->
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.ai_server_ok, info.evaluator, info.model),
                            Toast.LENGTH_LONG,
                        ).show()
                    }.onFailure {
                        Toast.makeText(this@MainActivity, R.string.ai_server_unavailable, Toast.LENGTH_LONG).show()
                    }
                }
            }
            .create()
        dialog.show()
    }
}
