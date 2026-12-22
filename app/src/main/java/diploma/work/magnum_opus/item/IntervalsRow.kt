package diploma.work.magnum_opus.item

import diploma.work.magnum_opus.model.Intervals

/**
 * Строка списка наборов интервалов для адаптера.
 */
data class IntervalsRow(
    val intervals: Intervals,
    val isSelected: Boolean = false
)