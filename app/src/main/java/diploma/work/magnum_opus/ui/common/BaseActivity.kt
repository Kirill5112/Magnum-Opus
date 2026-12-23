package diploma.work.magnum_opus.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.annotation.CallSuper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.viewbinding.ViewBinding

/**
 * Базовый класс экранов приложения.
 *
 * Берёт на себя то, что раньше дублировалось в каждой Activity:
 * - создание и хранение [binding] как поля экземпляра (без статического `null_binding`);
 * - `enableEdgeToEdge()` и обработку отступов системных баров;
 * - разрыв ссылки на binding в [onDestroy].
 *
 * Дочерние классы реализуют [createBinding] и при необходимости включают [imeAware].
 */
abstract class BaseActivity<B : ViewBinding> : AppCompatActivity() {

    private var internalBinding: B? = null

    /**
     * ViewBinding текущего экрана.
     * @throws IllegalStateException если обращение произошло после [onDestroy].
     */
    protected val binding: B
        get() = internalBinding
            ?: throw IllegalStateException("Binding is not available after onDestroy")

    /**
     * Учитывать ли высоту программной клавиатуры при вычислении нижнего отступа.
     * Для экранов с вводом текста должно возвращать `true`.
     */
    protected open val imeAware: Boolean = false

    /** Создаёт ViewBinding для экрана. Вызывается один раз из [onCreate]. */
    protected abstract fun createBinding(layoutInflater: LayoutInflater): B

    @CallSuper
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val viewBinding = createBinding(layoutInflater)
        internalBinding = viewBinding
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        setContentView(viewBinding.root)
        applyWindowInsets(viewBinding.root)
    }

    /**
     * Устанавливает отступы корневого вида: системные бары, а при [imeAware] — ещё и клавиатуру.
     */
    private fun applyWindowInsets(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val bottom = if (imeAware) {
                val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                if (imeBottom < systemBars.bottom) systemBars.bottom + imeBottom else imeBottom
            } else {
                systemBars.bottom
            }
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottom)
            insets
        }
    }

    @CallSuper
    override fun onDestroy() {
        internalBinding = null
        super.onDestroy()
    }
}
