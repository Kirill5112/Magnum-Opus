package diploma.work.magnum_opus.ui.item

import diploma.work.magnum_opus.domain.model.Intervals

/**
 * Строка списка наборов интервалов для адаптера.
 */
data class IntervalsRow(val intervals: Intervals, val isSelected: Boolean = false)
