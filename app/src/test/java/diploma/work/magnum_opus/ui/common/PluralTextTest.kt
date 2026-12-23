package diploma.work.magnum_opus.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты склонения русских числительных ([PluralText]).
 *
 * Проверяются границы: 0, 1, 2–4, 5–20, 21+ и единицы измерения задержки
 * (минута, час, день, неделя).
 */
class PluralTextTest {

    @Test
    fun form_picksFormByCount() {
        // 0 — «мною»
        assertEquals("минут", PluralText.form(0, "минута", "минуты", "минут"))
        // 1 — «одна»
        assertEquals("минута", PluralText.form(1, "минута", "минуты", "минут"))
        // 2–4 — «две/три/четыре»
        assertEquals("минуты", PluralText.form(2, "минута", "минуты", "минут"))
        assertEquals("минуты", PluralText.form(3, "минута", "минуты", "минут"))
        assertEquals("минуты", PluralText.form(4, "минута", "минуты", "минут"))
        // 5–20 — «пять»
        assertEquals("минут", PluralText.form(5, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(11, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(14, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(20, "минута", "минуты", "минут"))
        // 21+ — по последней цифре, но 11–14 всегда «мною»
        assertEquals("минута", PluralText.form(21, "минута", "минуты", "минут"))
        assertEquals("минуты", PluralText.form(22, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(25, "минута", "минуты", "минут"))
        assertEquals("минута", PluralText.form(31, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(100, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(111, "минута", "минуты", "минут"))
        assertEquals("минут", PluralText.form(114, "минута", "минуты", "минут"))
    }

    @Test
    fun delayText_zeroMeansImmediately() {
        assertEquals("сразу", PluralText.delayText(0))
    }

    @Test
    fun delayText_minutes() {
        assertEquals("1 минута", PluralText.delayText(1))
        assertEquals("2 минуты", PluralText.delayText(2))
        assertEquals("5 минут", PluralText.delayText(5))
        assertEquals("21 минута", PluralText.delayText(21))
        assertEquals("90 минут", PluralText.delayText(90))
        assertEquals("121 минута", PluralText.delayText(121))
    }

    @Test
    fun delayText_hours() {
        assertEquals("1 час", PluralText.delayText(60))
        assertEquals("2 часа", PluralText.delayText(120))
        assertEquals("5 часов", PluralText.delayText(300))
        assertEquals("21 час", PluralText.delayText(1260))
    }

    @Test
    fun delayText_days() {
        assertEquals("1 день", PluralText.delayText(1440))
        assertEquals("2 дня", PluralText.delayText(2880))
        assertEquals("5 дней", PluralText.delayText(7200))
        // 11 дней не делится на неделю, поэтому остаётся единицей «день»
        assertEquals("11 дней", PluralText.delayText(15840))
    }

    @Test
    fun delayText_weeks() {
        assertEquals("1 неделя", PluralText.delayText(10_080))
        assertEquals("2 недели", PluralText.delayText(20_160))
        assertEquals("5 недель", PluralText.delayText(50_400))
        assertEquals("21 неделя", PluralText.delayText(211_680))
    }

    @Test
    fun intervalsText_picksFormByCount() {
        assertEquals("0 интервалов", PluralText.intervalsText(0))
        assertEquals("1 интервал", PluralText.intervalsText(1))
        assertEquals("2 интервала", PluralText.intervalsText(2))
        assertEquals("5 интервалов", PluralText.intervalsText(5))
        assertEquals("11 интервалов", PluralText.intervalsText(11))
        assertEquals("21 интервал", PluralText.intervalsText(21))
        assertEquals("22 интервала", PluralText.intervalsText(22))
        assertEquals("25 интервалов", PluralText.intervalsText(25))
    }
}
