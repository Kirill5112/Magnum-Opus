package diploma.work.magnum_opus.ui.common

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras

/**
 * Фабрика ViewModel, создающая ViewModel в лямбде.
 *
 * Нужна, чтобы не тащить `Context` внутрь ViewModel: [create] получает
 * [Application] из [CreationExtras] и сам собирает зависимости.
 */
class AppViewModelFactory<VM : ViewModel>(
    private val create: (Application) -> VM
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val application = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
            ?: throw IllegalStateException("Фабрика ViewModel вызвана без Application")
        return create(application) as T
    }
}

/**
 * Фабрика ViewModel с доступом к [SavedStateHandle] — для экранов,
 * которым нужен id, переданный через Intent или сохранённое состояние.
 */
class AppSavedStateViewModelFactory<VM : ViewModel>(
    private val create: (SavedStateHandle) -> VM
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
        create(extras.createSavedStateHandle()) as T
}