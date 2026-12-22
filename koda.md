# KODA.md — Magnum Opus

## Обзор

**Magnum Opus** — Android-приложение для интервального повторения учебных материалов (аналог Anki в упрощённом виде). Пользователь создаёт материалы, выбирает набор интервалов повторения, получает уведомления-напоминания, оценивает степень запоминания (0–10) и видит статистику/график повторений.

- Язык интерфейса и комментариев: **русский**.
- Пакет: `diploma.work.magnum_opus`.
- Название приложения: `Magnum Opus`.

## Стек и сборка

- **Kotlin** 2.5.0, **Android Gradle Plugin** 8.13.2
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 23`, Java/JVM target 17
- **ViewBinding** включён (`viewBinding = true`), XML-layouts + Activities (без Jetpack Compose, без Navigation, без ViewModel)
- **SQLite** через `SQLiteOpenHelper` (без Room)
- **Kotlin Coroutines** (`kotlinx-coroutines-core/-android` 1.10.2), **Lifecycle** (`lifecycle-runtime-ktx`, `lifecycle-viewmodel-ktx`, `lifecycle-viewmodel-savedstate` 2.9.4)
- **RecyclerView** + кастомные адаптеры
- **Material Components**, **AppCompat**, **ConstraintLayout**, **Preference** (`androidx.preference`)
- **Coil 3** (`coil3`) — в зависимостях (в коде пока не используется)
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
├── MainActivity.kt              # Главный экран: список материалов (Flow), фильтр/сортировка, выбор и удаление
├── AdditionActivity.kt          # Создание/редактирование материала (выбор набора интервалов)
├── MaterialViewActivity.kt      # Просмотр материала: контент, таблица повторений, график, меню (удалить/редактировать)
├── RepetitionActivity.kt        # Экран повторения: скрыть/показать контент, оценка 0–10, планирование следующего
├── IntervalsActivity.kt         # Список наборов интервалов (Flow), создание/удаление
├── IntervalsViewActivity.kt     # Редактирование задержек конкретного набора интервалов
├── adapter/                     # Все адаптеры — ListAdapter + DiffUtil, состояние приходит снаружи
│   ├── MaterialAdapter.kt       # Список материалов (MaterialRow), таймер до повторения
│   ├── IntervalsAdapter.kt      # Список наборов интервалов (IntervalsRow)
│   ├── InterAdapter.kt          # Строки интервалов (InterRow): отображение/редактирование задержки (мин/час/день/неделя)
│   └── RepetitionAdapter.kt     # Разнотипные строки (RepetitionRow): текст, заголовок таблицы, строки, график
├── item/                        # Модели строк адаптеров: ItemOfMaterialAdapter, ItemOfRepetitionAdapter, MaterialRow, IntervalsRow, InterRow, RepetitionRow
├── model/                       # Доменные модели: StudyMaterial, Intervals, Repetition, MaterialSort
├── data/
│   ├── db/DatabaseHelper.kt     # Вся работа с SQLite (синглтон, application context)
│   ├── repository/
│   │   ├── MaterialRepository.kt    # Материалы: suspend-операции + Flow списка с фильтром/сортировкой
│   │   ├── IntervalsRepository.kt   # Наборы интервалов и задержки: suspend + Flow
│   │   └── RepetitionRepository.kt  # Повторения: suspend + Flow
│   └── preferences/PreferencesRepository.kt  # SharedPreferences (completed_is_hide, sort_id, sort_direction) + StateFlow
├── viewmodel/                   # ViewModel экранов + общие UiState/UiEvent
├── service/AlarmScheduler.kt    # Планирование/отмена будильников и уведомлений
├── dialog/CreateIntervalsDialog.kt
├── receiver/NotificationReceiver.kt  # BroadcastReceiver: показывает уведомление о повторении
└── ui/common/
    ├── BaseActivity.kt          # Базовый класс экранов: binding, enableEdgeToEdge, отступы (systemBars/IME)
    └── ViewExtensions.kt        # Extension `View.pressAnimation()` — анимация нажатия
```

Ресурсы: `res/layout/*` (ViewBinding-классы), `res/drawable/*` (векторные иконки), `res/values/strings.xml` (русские строки).

## Слой данных

- **DatabaseHelper** (`data/db`) — синглтон через `DatabaseHelper.getInstance(context)` (хранит `applicationContext`). Методы синхронные, **вызывать только из репозиториев на `Dispatchers.IO`**.
- **Репозитории** (`data/repository`) — единственная точка доступа к БД для UI:
  - все операции — `suspend` с `withContext(Dispatchers.IO)`;
  - для списков есть `Flow` (`observeMaterialItems`, `observeIntervals`, `observeDelays`, `observeRepetitions`), пересчитываемый после мутаций через внутренний счётчик изменений; `refresh()` просит Flow перечитать данные;
  - `MaterialRepository.observeMaterialItems()` объединяет `PreferencesRepository` (фильтр/сортировка) и счётчик изменений.
- **PreferencesRepository** (`data/preferences`) — синглтон `PreferencesRepository.getInstance(context)`, типизированные сеттеры и `StateFlow` для `completedIsHide`, `sortId`, `sortIsIncreasing`. Старый `AppPreferences` с extension-свойствами на `Context` удалён.
- **ViewModel** (`viewmodel`) — по одной на экран: `MainViewModel`, `AdditionViewModel`, `MaterialViewViewModel`, `RepetitionViewModel`, `IntervalsViewModel`, `IntervalsViewViewModel`. Состояние экрана — `StateFlow`, одноразовые события — `Channel`/`Flow<UiEvent>`. id экрана передаётся через `SavedStateHandle` (ключи `EXTRA_ID_LONG`, `EXTRA_INTERVALS_ID_LONG` объявлены в самих ViewModel). Активность создаёт ViewModel через `AppViewModelFactory` (нужен `Application`) или `AppSavedStateViewModelFactory` (нужен `SavedStateHandle`) из `ui/common/ViewModelFactories.kt` — `Context` внутрь ViewModel не передаётся.
- **AlarmScheduler** (`service`) — `setAlarm(id, time)` / `cancelAlarm(id)`; `AlarmManager` получается локально (статической `lateinit` больше нет). Request code и id уведомления — `(id % Int.MAX_VALUE).toInt()`.
- **NotificationReceiver** — читает материал через `MaterialRepository` в `goAsync()` + корутине (`Dispatchers.IO`).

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
- `getItemsOfMaterialAdapterList(completedIsHide, sortId, sortIsIncreasing)` берёт последнее повторение каждого материала (`max(number)`), применяет фильтр и сортировку; параметры передаёт `MaterialRepository` из `PreferencesRepository`.
- `getRepetitionsList` возвращает только завершённые повторения (`valuation >= 0`), `ORDER BY number`.

## Логика повторений

- При создании материала (`AdditionActivity`) создаётся `repetition` номер 1 с `valuation = -1`, `timestamp = now + delay(1)`, и ставится будильник (`AlarmScheduler.setAlarm`).
- `NotificationReceiver` по срабатыванию будильника показывает уведомление с переходом в `RepetitionActivity` (канал `MagnumOpus`).
- В `RepetitionActivity` по нажатию «Завершить»: оценка из `SeekBar` (0–10) записывается в текущее повторение, затем либо материал помечается `isCompleted = true` (если это последнее повторение), либо создаётся следующее повторение и новый будильник.
- Будильники: `AlarmManager.setAndAllowWhileIdle` (API 23+) / `set` (ниже).
- Разрешение `POST_NOTIFICATIONS` запрашивается в `MainActivity` на Android 13+.
- Удаление материала (`MainActivity.deleteSelectedItems`, меню в `MaterialViewActivity`) удаляет материал через `MaterialRepository` и отменяет будильник/уведомление через `AlarmScheduler.cancelAlarm`.

## Соглашения и особенности кода

- Комментарии и пользовательские строки — на русском; новые строки интерфейса добавлять в `strings.xml` (часть текста пока захардкожена в Activity/адаптерах — допустимо следовать существующему стилю, но предпочтительно выносить в ресурсы).
- ViewBinding: все Activity наследуют `BaseActivity<B : ViewBinding>` (`ui/common/BaseActivity.kt`) и реализуют `createBinding(layoutInflater)`. Поле `binding` — `protected val` экземпляра (обращение после `onDestroy` бросает `IllegalStateException`), ссылка обнуляется в `onDestroy`.
- Все экраны получают `enableEdgeToEdge()` и обработку `WindowInsetsCompat` из `BaseActivity`. Для экранов с вводом текста (`AdditionActivity`, `IntervalsViewActivity`) переопределяется `override val imeAware = true` — тогда к нижнему отступу прибавляется высота клавиатуры.
- Анимация нажатия — extension `View.pressAnimation()` из `ui/common/ViewExtensions.kt` (вызов: `it.pressAnimation()`).
- Возврат «назад» с вложенных экранов выполняется через `finish()`, а не через `startActivity(MainActivity)`.
- Передача id между экранами — через `Intent.putExtra("EXTRA_ID_LONG", id)` (материал/повторение) и `"EXTRA_INTERVALS_ID_LONG"` (набор интервалов). Activity читает extra один раз и кладёт его в `SavedStateHandle` под тем же ключом; ключи объявлены в ViewModel (`MainViewModel`/`MaterialViewViewModel`/`RepetitionViewModel` — `KEY_MATERIAL_ID`, `IntervalsViewModel` — `KEY_INTERVALS_ID`).
- Режим множественного выбора хранится в ViewModel и реализован общим классом `MultiSelection` (`viewmodel/MultiSelection.kt`): набор id + `isSelectable` (базовый набор с `id = 1` не выделяется), при обновлении списка id, которых больше нет, сбрасываются. Флаг выбора входит в модель строки (`MaterialRow.isSelected`, `IntervalsRow.isSelected`).
- Все адаптеры — `ListAdapter` + `DiffUtil`, состояние приходит снаружи через `submit(...)`/`submitList(...)`, адаптеры не хранят выбор и сообщают о нажатиях колбэками (`onItemClick`, `onItemLongClick`, `onOpen`, `onRepeatClick`, `onDelete`, `onSave`). Интерфейсы `ListActionListener`/`InterActionListener` удалены. Фон выбранного элемента — `Color.LTGRAY`.
- `RepetitionAdapter` строит строки из `RepetitionRow` (Text/TableTitle/Item/Chart) через `List<ItemOfRepetitionAdapter>.toRepetitionRows(content)` — магических позиций и ручного пересчёта индексов нет.
- `InterAdapter` получает `InterRow(number, delay)` — номер строки в колбэках берётся из модели, а не из `bindingAdapterPosition`.
- Склонения числительных на русском реализованы вручную (`InterAdapter.getDeclinationText`, `IntervalsViewActivity.getDeclinationText`).
- Подписка на состояние в Activity: `lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.state.collect { ... } } }`; одноразовые события — из `viewModel.events` (`UiEvent.Finish/Failure/OpenEdit/OpenIntervalsView`). `MainActivity.onResume()` вызывает `viewModel.refresh()`, чтобы подтянуть изменения с других экранов.
- Асинхронные операции выполняются во ViewModel через `viewModelScope.launch`; тяжёлая работа — в репозиториях на `Dispatchers.IO`. Защита от повторного нажатия — флаги в состоянии ViewModel (`isSaving`, `isCompleting`, `isDeleting`).
- Константы сортировки — в `model/MaterialSort.kt` (`ID_SORT_DATE = 3`, `ID_SORT_NAME = 4`, `ID_SORT_TIMESTAMP = 5`); используются и как id пунктов меню, и как значения настройки.
- Тесты: `app/src/test/.../ExampleUnitTest.kt`, `app/src/androidTest/.../ExampleInstrumentedTest.kt`, `MainActivityTest.kt` (UI Automator).
- `ExampleUnitTest.timerTime_isCorrect` **не чинить**: тест завязан на системное время и падает, когда запуск выполняется вечером (переход через полночь). Это ожидаемое поведение, а не регрессия.

## Правила работы с git

- Добавлять через `git add` нужно только **новые** файлы, входящие в проект (исходники, ресурсы, конфиги, документация) — иначе они останутся untracked и могут быть пропущены в коммите. Уже отслеживаемые файлы не трогать: пользователь коммитит их сам. Временные файлы (логи, артефакты сборки) не добавлять.
- Коммиты, push и другие мутации git — только по явной команде пользователя.

## Подводные камни

- `DatabaseHelper.onUpgrade` теряет данные; миграции не написаны.
- `DatabaseHelper` — синглтон: не закрывайте его (`close()` не вызывать), иначе последующие запросы в процессе упадут.
- `MaterialAdapter` хранит `CountDownTimer` в каждом ViewHolder и отменяет его в `onBindViewHolder`/`onViewRecycled`, но при переиспользовании ViewHolder таймеры всё равно требуют аккуратности при правках.
- `RepetitionAdapter` больше не завязан на позиции: строки описаны `RepetitionRow`, а `DiffUtil` сравнивает `Item` по номеру повторения. При добавлении нового типа строки правьте `getItemViewType`/`onBindViewHolder` и `toRepetitionRows`.
- `submitList` у `ListAdapter` асинхронный: не читайте `currentList` сразу после вызова, если нужены актуальные данные (в `MaterialViewActivity` позиция таблицы ищется по `currentList` при открытии меню — это осознанно, данные уже отрисованы).
- `minSdk 23`: учитывайте проверки версий (уведомления API 26+, `POST_NOTIFICATIONS` API 33+, `BlendMode` API 29+, `icu` API 24+).
- `AlarmScheduler` создаётся в Activity/репозиториях с `applicationContext`, статического состояния нет.
- `IntervalsViewViewModel` держит список задержек локально (`IntervalsViewData.delays`) и обновляет его оптимистично; `observeDelays` в репозитории есть, но экран его пока не использует.
