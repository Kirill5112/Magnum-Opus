package diploma.work.magnum_opus.item

/**
 * Строка задержки набора интервалов для адаптера.
 *
 * [number] — 1-based номер задержки. Хранится в модели строки, поэтому
 * адаптеру не нужно вычислять его по позиции.
 */
data class InterRow(
    val number: Int,
    val delay: Long
)