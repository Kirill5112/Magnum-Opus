package diploma.work.magnum_opus.ui.common

import android.view.View
import android.view.animation.ScaleAnimation

/**
 * Короткая анимация нажатия: элемент чуть увеличивается до обычных размеров.
 * Используется для кнопок во всех экранах и адаптерах.
 */
fun View.pressAnimation() {
    val scaleAnimation = ScaleAnimation(
        0.85f,
        1.0f,
        0.85f,
        1.0f,
        ScaleAnimation.RELATIVE_TO_SELF,
        0.5f,
        ScaleAnimation.RELATIVE_TO_SELF,
        0.5f,
    )
    scaleAnimation.duration = 100
    startAnimation(scaleAnimation)
}
