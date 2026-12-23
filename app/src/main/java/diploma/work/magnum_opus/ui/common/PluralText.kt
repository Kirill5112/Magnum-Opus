package diploma.work.magnum_opus.ui.common

/**
 * Склонение русских существительных по числительным.
 *
 * Единые правила для всех экранов: «1 минута / 2 минуты / 5 минут».
 */
object PluralText {

    private const val MINUTES_IN_WEEK = 10_080L
    private const val MINUTES_IN_DAY = 1_440L
    private const val MINUTES_IN_HOUR = 60L

    /**
     * Выбирает форму слова для числа [count]:
     * [one] — 1, 21, 31…; [few] — 2–4, 22–24…; [many] — 0, 5–20, 11–14, 25–30…
     */
    fun form(count: Long, one: String, few: String, many: String): String = when {
        count % 100 in 11..14 -> many
        count % 10 == 1L -> one
        count % 10 in 2..4 -> few
        else -> many
    }

    /** Текст задержки в минутах: «сразу», «5 минут», «2 часа», «1 день», «3 недели». */
    fun delayText(count: Long): String {
        if (count == 0L) return "сразу"
        val unit = when {
            count % MINUTES_IN_WEEK == 0L -> UnitForm("неделя", "недели", "недель", MINUTES_IN_WEEK)
            count % MINUTES_IN_DAY == 0L -> UnitForm("день", "дня", "дней", MINUTES_IN_DAY)
            count % MINUTES_IN_HOUR == 0L -> UnitForm("час", "часа", "часов", MINUTES_IN_HOUR)
            else -> UnitForm("минута", "минуты", "минут", 1L)
        }
        val value = count / unit.divider
        return "$value ${form(value, unit.one, unit.few, unit.many)}"
    }

    /** Текст количества интервалов: «1 интервал», «2 интервала», «5 интервалов». */
    fun intervalsText(count: Int): String = "$count ${form(count.toLong(), "интервал", "интервала", "интервалов")}"

    private data class UnitForm(val one: String, val few: String, val many: String, val divider: Long)
}
