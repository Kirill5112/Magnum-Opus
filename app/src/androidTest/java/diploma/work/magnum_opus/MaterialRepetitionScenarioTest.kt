package diploma.work.magnum_opus

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import diploma.work.magnum_opus.data.db.AppDatabase
import diploma.work.magnum_opus.ui.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Сквозной сценарий: «создание материала → повторение → завершение».
 *
 * Материал создаётся через UI набора интервалов по умолчанию. Чтобы не ждать
 * реальные задержки (минуты/часы/дни), время последнего повторения в БД
 * сдвигается в прошлое — после этого кнопка повторения появляется в списке,
 * а экран повторения открывается штатным путём.
 */
@RunWith(AndroidJUnit4::class)
class MaterialRepetitionScenarioTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext: Context = instrumentation.targetContext
    private val packageName: String = targetContext.packageName
    private val db: AppDatabase by lazy { AppDatabase.getInstance(targetContext) }

    private lateinit var device: UiDevice

    private val title = "Сценарий ${System.currentTimeMillis()}"
    private val content = "Содержимое для проверки повторения"

    @Before
    fun setUp() {
        device = UiDevice.getInstance(instrumentation)
        grantNotificationPermission()
        clearMaterials()
    }

    @After
    fun tearDown() {
        clearMaterials()
    }

    @Test
    fun createMaterialThenCompleteAllRepetitions() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            // 1. Открываем экран добавления материала.
            onView(withId(R.id.btn_new)).perform(click())
            assertTrue(
                "Экран добавления не открылся",
                device.wait(Until.hasObject(By.res(packageName, "addition_title")), WAIT_MS),
            )

            // 2. Заполняем заголовок и содержимое.
            onView(withId(R.id.addition_title)).perform(replaceText(title))
            onView(withId(R.id.multiLineEditText)).perform(replaceText(content))
            closeSoftKeyboard()

            // 3. Сохраняем — экран добавления закрывается, снова главный.
            onView(withId(R.id.btn_add)).perform(click())
            assertTrue(
                "Главный экран не открылся после сохранения",
                device.wait(Until.hasObject(By.res(packageName, "btn_new")), WAIT_MS),
            )

            // 4. Находим созданный материал и число повторений в его наборе.
            val materialId = awaitMaterialId()
            val material = runBlocking { db.materialDao().getById(materialId) }
                ?: error("Материал $materialId не найден в БД")
            val quantity = runBlocking { db.intervalsDao().getQuantity(material.intervalsId) }
            assertTrue("В наборе должен быть хотя бы один интервал", quantity >= 1)

            // 5. Проходим все повторения до завершения материала.
            repeat(quantity) { index ->
                makeRepetitionDue(materialId)
                openRepetition()
                completeRepetition()
                assertTrue(
                    "Главный экран не открылся после повторения",
                    device.wait(Until.hasObject(By.res(packageName, "btn_new")), WAIT_MS),
                )
                if (index < quantity - 1) {
                    // Следующее повторение ещё не наступило — кнопка скрыта.
                    device.wait(Until.gone(By.res(packageName, "item_btn")), WAIT_MS)
                }
            }

            // 6. Материал завершён: флаг в БД и подпись в списке.
            val completed = runBlocking { db.materialDao().getById(materialId) }
            assertTrue("Материал должен быть завершён", completed?.isCompleted == true)
            assertTrue(
                "В списке должна отображаться подпись о завершении",
                device.wait(
                    Until.hasObject(By.text(targetContext.getString(R.string.completed))),
                    WAIT_MS,
                ),
            )
        } finally {
            scenario.close()
        }
    }

    /** Выдаёт разрешение на уведомления, чтобы не появлялся системный диалог. */
    private fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                instrumentation.uiAutomation.grantRuntimePermission(
                    packageName,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            }
        }
    }

    /** Удаляет все материалы (повторения удаляются каскадно). */
    private fun clearMaterials() {
        runBlocking {
            db.openHelper.writableDatabase.execSQL("DELETE FROM material")
        }
    }

    /** Ждёт появления созданного материала в списке и возвращает его id. */
    private fun awaitMaterialId(): Long {
        val deadline = System.currentTimeMillis() + WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            val items = runBlocking { db.materialDao().observeItemsByDateDesc(false).first() }
            items.firstOrNull { it.title == title }?.let { return it.id }
            Thread.sleep(100)
        }
        fail("Материал «$title» не появился в БД")
        error("Недостижимо")
    }

    /** Сдвигает время последнего повторения в прошлое, чтобы оно наступило. */
    private fun makeRepetitionDue(materialId: Long) {
        runBlocking {
            val last = db.repetitionDao().getLast(materialId) ?: error("У материала нет повторений")
            db.repetitionDao().update(last.copy(timestamp = System.currentTimeMillis() - 1_000))
        }
    }

    /** Нажимает кнопку повторения в строке материала и ждёт экран повторения. */
    private fun openRepetition() {
        assertTrue(
            "Кнопка повторения не появилась",
            device.wait(Until.hasObject(By.res(packageName, "item_btn")), WAIT_MS),
        )
        onView(withId(R.id.item_btn)).perform(click())
        assertTrue(
            "Экран повторения не открылся",
            device.wait(Until.hasObject(By.res(packageName, "repShowHide")), WAIT_MS),
        )
    }

    /** Показывает контент и завершает повторение с оценкой по умолчанию (0). */
    private fun completeRepetition() {
        // Контент изначально скрыт: сначала показываем его, затем завершаем повторение.
        onView(withId(R.id.repShowHide)).perform(click())
        assertTrue(
            "Кнопка завершения повторения не появилась",
            device.wait(Until.hasObject(By.res(packageName, "repBtnEnd")), WAIT_MS),
        )
        onView(withId(R.id.repBtnEnd)).perform(click())
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
