package diploma.work.magnum_opus.item

/**
 * Строка списка материалов для адаптера.
 *
 * Флаг [isSelected] часть состояния строки, поэтому DiffUtil корректно
 * обновляет элемент при смене режима множественного выбора.
 */
data class MaterialRow(
    val item: ItemOfMaterialAdapter,
    val isSelected: Boolean = false
)