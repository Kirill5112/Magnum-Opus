# KODA.md — Magnum Opus

## Обзор

**Magnum Opus** — Android-приложение для интервального повторения учебных материалов (аналог Anki в упрощённом виде). Пользователь создаёт материалы, выбирает набор интервалов повторения, получает уведомления-напоминания, оценивает степень запоминания (0–10) и видит статистику/график повторений.

- Язык интерфейса и комментариев: **русский**.
- Пакет: `diploma.work.magnum_opus`.
- Название приложения: `Magnum Opus`.

## Стек и сборка

- **Kotlin** 2.2.20, **Android Gradle Plugin** 8.13.2
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 21`, Java/JVM target 11
- **ViewBinding** включён (`viewBinding = true`), XML-layouts + Activities (без Jetpack Compose, без Navigation, без ViewModel)
- **SQLite** через `SQLiteOpenHelper` (без Room)
- **RecyclerView** + кастомные адаптеры
- **Material Components**, **AppCompat**, **ConstraintLayout**, **Preference** (`androidx.preference`)
- **Coil 3** (`coil3`) — загрузка изображений
- **MPAndroidChart** (`com.github.PhilJay:MPAndroidChart`) — график повторений
- **UIAutomator / Espresso / JUnit4** — тесты
- Репозитории: `google()`, `mavenCentral()`, `jitpack.io`

### Команды

```bash
# Сборка debug APK (Windows)
gradlew.bat assembleDebug

# Юнит-тесты
gradlew.bat testDebugUnitTest

# Инструментальные тесты (нужен эмулятор/устройство)
gradlew.bat connectedDebugAndroidTest
```

## Структура

```
app/src/main/java/diploma/work/magnum_opus/
├── MainActivity.kt              # Главный экран: список материалов, фильтр/сортировка, выбор и удаление
├── AdditionActivity.kt          # Создание/редактирование материала (выбор набора интервалов, картинка)
├── MaterialViewActivity.kt      # Просмотр материала: контент, таблица повторений, график, меню (удалить/редактировать)
├── RepetitionActivity.kt        # Экран повторения: скрыть/показать контент, оценка 0–10, планирование следующего
├── IntervalsActivity.kt         # Список наборов интервалов, создание/удаление
├── IntervalsViewActivity.kt     # Редактирование задержек конкретного набора интервалов
├── SettingsActivity.kt          # (не подключён в меню) экран настроек на PreferenceFragmentCompat
├── adapter/
│   ├── MaterialAdapter.kt       # Список материалов, режим множественного выбора, таймер до повторения
│   ├── IntervalsAdapter.kt      # Список наборов интервалов, выбор/удаление
│   ├── InterAdapter.kt          # Строки интервалов: отображение/редактирование задержки (мин/час/день/неделя)
│   └── RepetitionAdapter.kt     # Разнотипные элементы: текст, заголовок таблицы, строки, график
├── item/                        # Лёгкие модели для адаптеров (ItemOfMaterialAdapter, ItemOfRepetitionAdapter)
├── model/                       # Доменные модели: StudyMaterial, Intervals, Repetition
├── db/DatabaseHelper.kt         # Вся работа с SQLite
├── dialog/CreateIntervalsDialog.kt
├── receiver/NotificationReceiver.kt  # BroadcastReceiver: показывает уведомление о повторении
├── settings/
│   ├── AppPreferences.kt        # SharedPreferences-обёртка (completed_is_hide, sort_id, sort_direction)
│   └── SettingsFragment.kt
└── ui/common/
    ├── BaseActivity.kt          # Базовый класс экранов: binding, enableEdgeToEdge, отступы (systemBars/IME)
    └── ViewExtensions.kt        # Extension `View.pressAnimation()` — анимация нажатия
```

Ресурсы: `res/layout/*` (ViewBinding-классы), `res/drawable/*` (векторные иконки), `res/values/strings.xml` (русские строки), `res/xml/root_preferences.xml`.

## База данных (`DatabaseHelper`)

Файл БД: `storage`, текущая версия схемы — **7**.

Таблицы:
- `intervals(id PK AUTOINCREMENT, title, desc, quantity)` — наборы интервалов. `quantity` обновляется триггерами `after_interval_insert` / `after_interval_delete`.
- `interval(id, number, delay, PK(number, id), FK id → intervals ON DELETE CASCADE)` — задержки в **минутах**. `number` > 0.
- `material(id PK, intervals_id FK → intervals, title, content, created_at, is_completed 0/1)`.
- `repetition(material_id, number, timestamp, valuation, PK(number, material_id), FK material_id → material ON DELETE CASCADE)`. `timestamp` — время следующего/завершённого повторения (мс), `valuation = -1` означает «ещё не оценено».

Важные детали:
- `onConfigure` включает `PRAGMA foreign_keys = ON`.
- При `onCreate` создаётся набор «Базовый» (`id = 1`) с интервалами 1, 20, 480, 1440 минут. Набор с `id = 1` **нельзя удалить/выделить** (см. `IntervalsAdapter`).
- `onUpgrade` **удаляет все таблицы** и создаёт заново (данные теряются) — при изменении схемы увеличивайте версию осознанно.
- Триггеры поддерживают `intervals.quantity`; `saveInter` вставляет/обновляет задержку по `(id, number)`.
- `deleteIntervals` отказывает в удалении, если на набор ссылается хотя бы один материал.
- `getItemsOfMaterialAdapterList` берёт последнее повторение каждого материала (`max(number)`), применяет фильтр `completedIsHide` и сортировку из `AppPreferences`.
- `getRepetitionsList` возвращает только завершённые повторения (`valuation >= 0`).
- Методы синхронные, `DatabaseHelper` создаётся локально в Activity (не DI-контейнер).

## Логика повторений

- При создании материала (`AdditionActivity`) создаётся `repetition` номер 1 с `valuation = -1`, `timestamp = now + delay(1)`, и ставится будильник (`RepetitionActivity.setAlarm`).
- `NotificationReceiver` по срабатыванию будильника показывает уведомление с переходом в `RepetitionActivity` (канал `MagnumOpus`).
- В `RepetitionActivity` по нажатию «Завершить»: оценка из `SeekBar` (0–10) записывается в текущее повторение, затем либо материал помечается `isCompleted = true` (если это последнее повторение), либо создаётся следующее повторение и новый будильник.
- Будильники: `AlarmManager.setAndAllowWhileIdle` (API 23+) / `set` (ниже), request code и id уведомления — `(materialId % Int.MAX_VALUE).toInt()`.
- Разрешение `POST_NOTIFICATIONS` запрашивается в `MainActivity` на Android 13+.
- Удаление материала (`MaterialViewActivity.deleteMaterial`) отменяет будильник и уведомление.

## Соглашения и особенности кода

- Комментарии и пользовательские строки — на русском; новые строки интерфейса добавлять в `strings.xml` (часть текста пока захардкожена в Activity/адаптерах — допустимо следовать существующему стилю, но предпочтительно выносить в ресурсы).
- ViewBinding: все Activity наследуют `BaseActivity<B : ViewBinding>` (`ui/common/BaseActivity.kt`) и реализуют `createBinding(layoutInflater)`. Поле `binding` — `protected val` экземпляра (обращение после `onDestroy` бросает `IllegalStateException`), ссылка обнуляется в `onDestroy`. Файловый паттерн `null_binding` + `@SuppressLint("StaticFieldLeak")` больше не используется.
- Все экраны получают `enableEdgeToEdge()` и обработку `WindowInsetsCompat` из `BaseActivity`. Для экранов с вводом текста (`AdditionActivity`, `IntervalsViewActivity`) переопределяется `override val imeAware = true` — тогда к нижнему отступу прибавляется высота клавиатуры.
- Анимация нажатия — extension `View.pressAnimation()` из `ui/common/ViewExtensions.kt` (вызов: `it.pressAnimation()`).
- Возврат «назад» с вложенных экранов выполняется через `finish()`, а не через `startActivity(MainActivity)`. `MainActivity` перезагружает список в `onResume()`, поэтому изменения с других экранов видны сразу.
- Передача id между экранами — через `Intent.putExtra("EXTRA_ID_LONG", id)` (материал/повторение) и `"EXTRA_INTERVALS_ID_LONG"` (набор интервалов).
- Режим множественного выбора в списках реализован внутри адаптеров через `ListActionListener` (`isSelectionMode`, `changeCounter`); фон выбранного элемента — `Color.LTGRAY`.
- Склонения числительных на русском реализованы вручную (`InterAdapter.getDeclinationText`, `IntervalsViewActivity.getDeclinationText`).
- Адаптеры принимают `List` и меняют его через notify*; списки в Activity обычно `MutableList`.
- Настройки фильтра/сортировки хранятся в `AppPreferences` (extension-свойства на `Context`: `completedIsHide`, `sortId`, `sortIsIncreasing`). Константы сортировки — в `MainActivity.Companion` (`ID_SORT_DATE = 3`, `ID_SORT_NAME = 4`, `ID_SORT_TIMESTAMP = 5`).
- `SettingsActivity`/`SettingsFragment` присутствуют, но пункт настроек в меню `MainActivity` закомментирован.
- Тесты: `app/src/test/.../ExampleUnitTest.kt`, `app/src/androidTest/.../ExampleInstrumentedTest.kt`, `MainActivityTest.kt` (UI Automator).

## Подводные камни

- `RepetitionActivity.cancelAlarm` использует статическую `lateinit var alarmManager`, которая инициализируется только в `setAlarm`. Если вызвать `cancelAlarm` до любого `setAlarm` в процессе — `UninitializedPropertyAccessException`. При правках лучше инициализировать локально.
- `DatabaseHelper.onUpgrade` теряет данные; миграции не написаны.
- Во многих местах используются `!!` (например, `getMaterialById(id)!!`, `getIntervalDelay(...)!!`) — при некорректных id возможен NPE.
- `MaterialAdapter` хранит один `CountDownTimer` на адаптер и не отменяет его при переиспользовании ViewHolder — таймеры могут «протекать»/обновлять чужой ViewHolder.
- `RepetitionAdapter` завязан на фиксированные позиции: 0 — текст, 1 — заголовок таблицы, последний — график, `itemCount = items.size + 3`.
- `getRepetitionsList` использует `GROUP BY number` без `ORDER BY` — порядок строк не гарантирован; при необходимости сортировать явно.
- `minSdk 21`: учитывайте проверки версий (уведомления API 26+, `POST_NOTIFICATIONS` API 33+, `BlendMode` API 29+, `icu` API 24+).
- В `AdditionActivity` выбранное изображение только отображается через Coil и **не сохраняется** в БД/файл.
- Строка `SettingsFragment`/`root_preferences.xml` содержит демо-заглушки.
