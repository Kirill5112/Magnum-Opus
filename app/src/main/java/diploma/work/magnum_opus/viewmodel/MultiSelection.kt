package diploma.work.magnum_opus.viewmodel

/**
 * Логика множественного выбора элементов списка по id.
 *
 * Вынесена из адаптеров и экранов: режим выбора считается непустым набором
 * выделенных id, поэтому выбор не ломается при сортировке и удалении элементов.
 */
class MultiSelection(
    /** Можно ли выделять элемент с таким id. */
    private val isSelectable: (Long) -> Boolean = { true },
) {
    private val ids = mutableSetOf<Long>()

    val selectedIds: Set<Long> get() = ids.toSet()
    val count: Int get() = ids.size
    val isSelectionMode: Boolean get() = ids.isNotEmpty()

    /** Переключает элемент в режиме выбора. */
    fun toggle(id: Long) {
        if (!isSelectable(id)) return
        if (!ids.remove(id)) ids.add(id)
    }

    fun clear() {
        ids.clear()
    }

    /** Убирает из выбора id, которых больше нет в списке. */
    fun retainAll(existingIds: Set<Long>) {
        ids.retainAll(existingIds)
    }
}
