package diploma.work.magnum_opus.ui.item

/**
 * Строки экрана просмотра материала.
 *
 * Заменяют магические позиции адаптера: текст материала, заголовок таблицы,
 * строка таблицы повторений и график. Каждая строка содержит свои данные,
 * поэтому DiffUtil корректно обновляет экран.
 */
sealed interface RepetitionRow {

    /** Текст материала. */
    data class Text(val content: String) : RepetitionRow

    /** Заголовок таблицы повторений. */
    data object TableTitle : RepetitionRow

    /** Строка таблицы повторений. [number] — 1-based номер повторения. */
    data class Item(val number: Int, val data: ItemOfRepetitionAdapter) : RepetitionRow

    /** График степени запоминания по всем повторениям материала. */
    data class Chart(val repetitions: List<ItemOfRepetitionAdapter>) : RepetitionRow
}

/**
 * Собирает строки экрана просмотра материала из текста и повторений.
 */
fun List<ItemOfRepetitionAdapter>.toRepetitionRows(content: String): List<RepetitionRow> {
    val repetitions = this
    return buildList {
        add(RepetitionRow.Text(content))
        if (repetitions.isNotEmpty()) {
            add(RepetitionRow.TableTitle)
            repetitions.forEachIndexed { index, repetition ->
                add(RepetitionRow.Item(index + 1, repetition))
            }
        }
        add(RepetitionRow.Chart(repetitions))
    }
}
