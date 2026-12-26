# KODA.md — Magnum Opus

## Обзор

**Magnum Opus** — Android-приложение для интервального повторения учебных материалов (аналог Anki в упрощённом виде). Пользователь создаёт материалы, выбирает набор интервалов повторения, получает уведомления-напоминания, оценивает степень запоминания (0–10) и видит статистику/график повторений.

- Язык интерфейса и комментариев: **русский**.
- Пакет: `diploma.work.magnum_opus`.
- Название приложения: `Magnum Opus`.

## Стек и сборка

- **Kotlin** 2.5.0, **Android Gradle Plugin** 8.13.2
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 23`, Java/JVM target 17
- **ViewBinding** включён (`viewBinding = true`), XML-layouts + Activities (без Jetpack Compose, без Navigation)
- **Room** 2.8.5 (сущности, DAO, `Flow`-запросы), генерация реализаций через **KSP** 2.3.16 (`room-compiler`)
- **Kotlin Coroutines** (`kotlinx-coroutines-core/-android` 1.10.2), **Lifecycle** (`lifecycle-runtime-ktx`, `lifecycle-viewmodel-ktx`, `lifecycle-viewmodel-savedstate` 2.9.4)
- **RecyclerView** + кастомные адаптеры
- **Material Components**, **AppCompat**, **ConstraintLayout**, **Preference** (`androidx.preference`)
- **Retrofit 2.11** + **OkHttp 4.12** + **Gson 2.11** — сетевой слой ИИ-сервера оценки (`data/ai`)
- **Coil 3** (`coil3`) — в зависимостях (в коде пока не используется)
- **Собственный график** `RepetitionChartView` (`ui/common`) — отрисовка на Canvas, без сторонних библиотек
- **UIAutomator / Espresso / JUnit4 / Room Testing** — тесты
- Репозитории: `google()`, `mavenCentral()`
- Версии зависимостей — в `gradle/libs.versions.toml` (каталог), плагин KSP подключается через `alias(libs.plugins.ksp)`

### Команды

```bash
# Сборка debug APK (Windows)
gradlew.bat assembleDebug

# Юнит-тесты
gradlew.bat testDebugUnitTest

# Инструментальные тесты (нужен эмулятор/устройство)
gradlew.bat connectedDebugAndroidTest

# Сборка APK с инструментальными тестами (проверка компиляции тестов)
gradlew.bat assembleDebugAndroidTest
```

## Структура

```
app/src/main/java/diploma/work/magnum_opus/
├── data/
│   ├── ai/
│   │   ├── AiEvaluationApi.kt        # Retrofit-клиент ИИ-сервера (health, evaluate) + DTO
│   │   └── AiEvaluationRepository.kt # Настройка URL сервера, evaluate/health в Result, синглтон
│   ├── db/
│   │   ├── AppDatabase.kt           # RoomDatabase (версия 8, синглтон) + seed набора «Базовый»
│   │   ├── Migrations.kt            # MIGRATION_7_8: переход со схемы SQLiteOpenHelper на Room
│   │   ├── dao/                     # MaterialDao, IntervalsDao, RepetitionDao (@Query, suspend + Flow)
│   │   ├── entity/                  # MaterialEntity, IntervalsEntity, IntervalEntity, RepetitionEntity
│   │   └── mapper/EntityMappers.kt  # Entity <-> доменные модели
│   ├── repository/
│   │   ├── MaterialRepository.kt    # Материалы: suspend-операции + Flow списка с фильтром/сортировкой
│   │   ├── IntervalsRepository.kt   # Наборы интервалов и задержки: suspend + Flow
│   │   └── RepetitionRepository.kt  # Повторения: suspend + Flow
│   └── preferences/PreferencesRepository.kt  # SharedPreferences (completed_is_hide, sort_id, sort_direction) + StateFlow
├── domain/
│   ├── MultiSelection.kt       # Логика множественного выбора по id (общая для экранов)
│   └── model/                 # Доменные модели: StudyMaterial, Intervals, Repetition, MaterialSort, RepetitionPlanner, AiEvaluation
├── service/
│   ├── AlarmScheduler.kt      # Планирование/отмена будильников и уведомлений
│   └── receiver/              # NotificationReceiver (уведомление), BootReceiver (перепланирование после перезагрузки)
└── ui/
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
    ├── dialog/CreateIntervalsDialog.kt
    ├── viewmodel/                   # ViewModel экранов + общие UiState/UiEvent
    └── common/
        ├── BaseActivity.kt          # Базовый класс экранов: binding, enableEdgeToEdge, отступы (systemBars/IME)
        ├── RepetitionChartView.kt   # График повторений на Canvas (замена MPAndroidChart)
        ├── PluralText.kt            # Склонения числительных
        ├── ViewModelFactories.kt    # AppViewModelFactory / AppSavedStateViewModelFactory
        └── ViewExtensions.kt        # Extension `View.pressAnimation()` — анимация нажатия
```

Ресурсы: `res/layout/*` (ViewBinding-классы), `res/drawable/*` (векторные иконки), `res/values/strings.xml` (русские строки).

## Слой данных

- **AppDatabase** (`data/db`) — `RoomDatabase` версии **8**, синглтон через `AppDatabase.getInstance(context)` (хранит `applicationContext`). Реализации DAO генерирует Room через KSP. `PRAGMA foreign_keys = ON` Room включает сам (есть внешние ключи в сущностях).
- **DAO** (`data/db/dao`) — `@Dao`-интерфейсы с `@Query`; запросы `suspend` или возвращают `Flow`, Room сам выполняет их на своих потоках, поэтому `Dispatchers.IO` в репозиториях больше не нужен.
- **Сущности** (`data/db/entity`) — `MaterialEntity`, `IntervalsEntity`, `IntervalEntity`, `RepetitionEntity`. Конвертация в доменные модели — `data/db/mapper/EntityMappers.kt`.
- **Репозитории** (`data/repository`) — единственная точка доступа к БД для UI:
  - операции — `suspend`, вызывают DAO напрямую (без `withContext(Dispatchers.IO)`);
  - для списков — `Flow` (`observeMaterialItems`, `observeIntervals`, `observeDelays`, `observeRepetitions`, `observeMaterial`), обновляется Room при изменении таблиц;
  - `MaterialRepository.observeMaterialItems()` объединяет `PreferencesRepository` (фильтр/сортировка) и выбирает нужный запрос списка через `flatMapLatest`;
  - у репозиториев больше нет `refresh()` и счётчиков изменений — они были нужны для `SQLiteOpenHelper` и заменены на `Flow` от Room.
- **PreferencesRepository** (`data/preferences`) — синглтон `PreferencesRepository.getInstance(context)`, типизированные сеттеры и `StateFlow` для `completedIsHide`, `sortId`, `sortIsIncreasing`. Старый `AppPreferences` с extension-свойствами на `Context` удалён.
- **ViewModel** (`ui/viewmodel`) — по одной на экран: `MainViewModel`, `AdditionViewModel`, `MaterialViewViewModel`, `RepetitionViewModel`, `IntervalsViewModel`, `IntervalsViewViewModel`. Состояние экрана — `StateFlow`, одноразовые события — `Channel`/`Flow<UiEvent>`. - id экрана передаётся через `SavedStateHandle` (ключи `EXTRA_ID_LONG`, `EXTRA_INTERVALS_ID_LONG` объявлены в самих ViewModel). Активность создаёт ViewModel через `AppViewModelFactory` (нужен `Application`) или `AppSavedStateViewModelFactory` (нужен `SavedStateHandle`) из `ui/common/ViewModelFactories.kt`.
- **AlarmScheduler** (`service`) — `setAlarm(id, time)` / `cancelAlarm(id)`; `AlarmManager` получается локально (статической `lateinit` больше нет). Request code и id уведомления — `(id % Int.MAX_VALUE).toInt()`.
- **NotificationReceiver** (`service/receiver`) — читает материал через `MaterialRepository` в `goAsync()` + корутине (`Dispatchers.IO`).
- **ViewModel** создаёт репозитории через `AppDatabase.getInstance`, `Context` внутрь ViewModel не передаётся.

## База данных (Room)

Файл БД: `storage`, текущая версия схемы — **8** (`AppDatabase.VERSION`).

Таблицы (описаны сущностями в `data/db/entity`):
- `intervals(id PK AUTOINCREMENT, title NOT NULL, desc)` — наборы интервалов. **Колонки `quantity` больше нет**: количество задержек считается запросом `COUNT(*)` в `IntervalsDao`.
- `interval(id, number, delay, PK(id, number), FK id → intervals ON DELETE CASCADE)` — задержки в **минутах**. `number` > 0.
- `material(id PK AUTOINCREMENT, intervals_id FK → intervals, title, content, created_at, is_completed, индекс по intervals_id)`. Все колонки `NOT NULL`.
- `repetition(material_id, number, timestamp, valuation, PK(material_id, number), FK material_id → material ON DELETE CASCADE)`. `timestamp` — время следующего/завершённого повторения (мс), `valuation = -1` означает «ещё не оценено».

Важные детали:
- `PRAGMA foreign_keys = ON` включает Room сам (у БД есть внешние ключи), `onConfigure` больше не нужен.
- При первом создании (`RoomDatabase.Callback.onCreate` в `AppDatabase`) создаётся набор «Базовый» (`id = 1`) с интервалами 1, 20, 480, 1440 минут. Набор с `id = 1` **нельзя удалить/выделить** (см. `IntervalsAdapter`).
- **Миграции**: `MIGRATION_7_8` (`data/db/Migrations.kt`) переводит данные со старой схемы `SQLiteOpenHelper` (версия 7) на Room (версия 8): удаляет триггеры `after_interval_insert/delete`, пересоздаёт таблицы без `quantity` и с `NOT NULL`, данные сохраняются. Экспортированная схема — `app/schemas/…/8.json`.
- При добавлении новой версии схемы: увеличьте `AppDatabase.VERSION`, добавьте `Migration` в `AppDatabase` и положите JSON схемы в репозиторий. Деструктивной миграции (`fallbackToDestructiveMigration`) намеренно нет — она стирала бы данные.
- `IntervalsRepository.saveInter` использует `@Upsert` (`upsertDelay`): вставляет или обновляет задержку по `(id, number)`.
- `IntervalsRepository.deleteIntervals` отказывает в удалении, если на набор ссылается хотя бы один материал (проверка `countMaterialsUsing`).
- Список материалов (`MaterialDao`) берёт последнее повторение каждого материала (`MAX(number)`); фильтр «скрыть завершённые» — параметр запроса, сортировка — отдельными `@Query` (по id, названию, времени), направление выбирается в `MaterialRepository`.
- `RepetitionDao.observeCompleted` возвращает только завершённые повторения (`valuation >= 0`), `ORDER BY number`.

## Логика повторений

- При создании материала (`AdditionActivity`) создаётся `repetition` номер 1 с `valuation = -1`, `timestamp = now + delay(1)`, и ставится будильник (`AlarmScheduler.setAlarm`).
- `NotificationReceiver` по срабатыванию будильника показывает уведомление с переходом в `RepetitionActivity` (канал `MagnumOpus`).
- В `RepetitionActivity` по нажатию «Завершить»: оценка из `SeekBar` (0–10) записывается в текущее повторение, затем либо материал помечается `isCompleted = true` (если это последнее повторение), либо создаётся следующее повторение и новый будильник.
- Будильники: `AlarmManager.setAndAllowWhileIdle` (API 23+) / `set` (ниже).
- Разрешение `POST_NOTIFICATIONS` запрашивается в `MainActivity` на Android 13+.
- Удаление материала (`MainActivity.deleteSelectedItems`, меню в `MaterialViewActivity`) удаляет материал через `MaterialRepository` и отменяет будильник/уведомление через `AlarmScheduler.cancelAlarm`.

## ИИ-оценка ответа (FRIDA-Decisions)

- **Сервер** — каталог `server/` (FastAPI, отдельный venv, не часть Android-сборки). Эндпоинты: `GET /health`, `POST /api/v1/evaluate`, `POST /api/v1/card-quality`, `GET /metrics`. Оценщик выбирается переменной `EVALUATOR` (`auto`/`frida`/`heuristic`): `auto` пробует FRIDA-Decisions V1 и при ошибке откатывается на эвристику TF-IDF. Подробности — `server/README.md`.
- **Клиент** — `data/ai`: `AiEvaluationApi` (Retrofit, snake_case-поля через Gson `LOWER_CASE_WITH_UNDERSCORES`), `AiEvaluationRepository` (синглтон `getInstance(context)`, адрес сервера в `SharedPreferences` `ai_preferences`, `evaluate()`/`health()` возвращают `Result`, клиент пересоздаётся при смене URL). Доменная модель — `domain/model/AiEvaluation.kt`.
- **Экран повторения**: ввод свободного ответа (`rep_answer_et`), кнопка «Оценить ИИ» (`rep_btn_ai`) в нижней панели `rep_bottom`; `RepetitionViewModel.evaluateWithAi()` отправляет ответ, при успехе подставляет `score` в шкалу (`SeekBar` 0–10), при ошибке показывает тост и оставляет ручную оценку. Состояния `userAnswer`/`isEvaluating` — в `RepetitionData`.
- **Настройка адреса**: меню «Ещё» в `MainActivity` → «Настройка ИИ-сервера» (`showAiServerDialog`): ввод URL, сохранение, проверка `/health`. По умолчанию `http://10.0.2.2:8000/` (эмулятор → хост-машина).
- **Манифест**: разрешение `INTERNET`, `android:networkSecurityConfig="@xml/network_security_config"` с `cleartextTrafficPermitted="true"` (локальный HTTP-сервер).
- `RepetitionActivity` переопределяет `imeAware = true` (поле ввода ответа).

## Соглашения и особенности кода

- Комментарии и пользовательские строки — на русском; новые строки интерфейса добавлять в `strings.xml` (часть текста пока захардкожена в Activity/адаптерах — допустимо следовать существующему стилю, но предпочтительно выносить в ресурсы).
- ViewBinding: все Activity наследуют `BaseActivity<B : ViewBinding>` (`ui/common/BaseActivity.kt`) и реализуют `createBinding(layoutInflater)`. Поле `binding` — `protected val` экземпляра (обращение после `onDestroy` бросает `IllegalStateException`), ссылка обнуляется в `onDestroy`.
- Все экраны получают `enableEdgeToEdge()` и обработку `WindowInsetsCompat` из `BaseActivity`. Для экранов с вводом текста (`AdditionActivity`, `IntervalsViewActivity`, `RepetitionActivity`) переопределяется `override val imeAware = true` — тогда к нижнему отступу прибавляется высота клавиатуры.
- Анимация нажатия — extension `View.pressAnimation()` из `ui/common/ViewExtensions.kt` (вызов: `it.pressAnimation()`).
- Возврат «назад» с вложенных экранов выполняется через `finish()`, а не через `startActivity(MainActivity)`.
- Передача id между экранами — через `Intent.putExtra("EXTRA_ID_LONG", id)` (материал/повторение) и `"EXTRA_INTERVALS_ID_LONG"` (набор интервалов). Activity читает extra один раз и кладёт его в `SavedStateHandle` под тем же ключом; ключи объявлены в ViewModel (`MainViewModel`/`MaterialViewViewModel`/`RepetitionViewModel` — `KEY_MATERIAL_ID`, `IntervalsViewModel` — `KEY_INTERVALS_ID`).
- Режим множественного выбора хранится в ViewModel и реализован общим классом `MultiSelection` (`domain/MultiSelection.kt`): набор id + `isSelectable` (базовый набор с `id = 1` не выделяется), при обновлении списка id, которых больше нет, сбрасываются. Флаг выбора входит в модель строки (`MaterialRow.isSelected`, `IntervalsRow.isSelected`).
- Все адаптеры — `ListAdapter` + `DiffUtil`, состояние приходит снаружи через `submit(...)`/`submitList(...)`, адаптеры не хранят выбор и сообщают о нажатиях колбэками (`onItemClick`, `onItemLongClick`, `onOpen`, `onRepeatClick`, `onDelete`, `onSave`). Интерфейсы `ListActionListener`/`InterActionListener` удалены. Фон выбранного элемента — `Color.LTGRAY`.
- `RepetitionAdapter` строит строки из `RepetitionRow` (Text/TableTitle/Item/Chart) через `List<ItemOfRepetitionAdapter>.toRepetitionRows(content)` — магических позиций и ручного пересчёта индексов нет. График — собственный `RepetitionChartView` (`ui/common`), данные передаются через `setData(points)`.
- `InterAdapter` получает `InterRow(number, delay)` — номер строки в колбэках берётся из модели, а не из `bindingAdapterPosition`.
- Склонения числительных на русском реализованы вручную (`InterAdapter.getDeclinationText`, `IntervalsViewActivity.getDeclinationText`).
- Подписка на состояние в Activity: `lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.state.collect { ... } } }`; одноразовые события — из `viewModel.events` (`UiEvent.Finish/Failure/OpenEdit/OpenIntervalsView`). Список на главном экране обновляется Room-`Flow` автоматически, `MainActivity.onResume()` больше не вызывает `refresh()`.
- Асинхронные операции выполняются во ViewModel через `viewModelScope.launch`; тяжёлую работу выполняет Room на своих потоках (репозитории не оборачивают запросы в `Dispatchers.IO`). Защита от повторного нажатия — флаги в состоянии ViewModel (`isSaving`, `isCompleting`, `isDeleting`).
- Константы сортировки — в `domain/model/MaterialSort.kt` (`ID_SORT_DATE = 3`, `ID_SORT_NAME = 4`, `ID_SORT_TIMESTAMP = 5`); используются и как id пунктов меню, и как значения настройки.
- Тесты: `app/src/test/.../ExampleUnitTest.kt`, `app/src/androidTest/.../ExampleInstrumentedTest.kt`, `MainActivityTest.kt` (UI Automator), `data/db/AppDatabaseMigrationTest.kt` (миграция 7→8), `data/db/dao/DaoTest.kt` (запросы DAO), `data/ai/AiEvaluationRepositoryTest.kt` (сетевой слой ИИ с фейковым API), `server/tests/` (pytest сервера).
- `ExampleUnitTest.timerTime_isCorrect` **не чинить**: тест завязан на системное время и падает, когда запуск выполняется вечером (переход через полночь). Это ожидаемое поведение, а не регрессия.

## Правила работы с git

- Добавлять через `git add` нужно только **новые** файлы, входящие в проект (исходники, ресурсы, конфиги, документация) — иначе они останутся untracked и могут быть пропущены в коммите. Уже отслеживаемые файлы не трогать: пользователь коммитит их сам. Временные файлы (логи, артефакты сборки) не добавлять.
- Коммиты, push и другие мутации git — только по явной команде пользователя.

## Подводные камни

- `AppDatabase` — синглтон: не закрывайте его (`close()` не вызывать), иначе последующие запросы в процессе упадут. В тестах используйте отдельные базы (`Room.inMemoryDatabaseBuilder` или свой файл), не `getInstance`.
- При изменении схемы увеличивайте `AppDatabase.VERSION` и добавляйте `Migration`. Деструктивной миграции нет — это осознанно, чтобы не стирать данные пользователя.
- `MaterialEntity.intervals_id` — внешний ключ с `NO ACTION`: набор интервалов, на который ссылается материал, удалить нельзя (проверяет `IntervalsRepository.deleteIntervals`).
- `quantity` набора интервалов не хранится в БД и вычисляется через `COUNT(*)`; не добавляйте колонку обратно и не пишите триггеры.
- `MaterialAdapter` хранит `CountDownTimer` в каждом ViewHolder и отменяет его в `onBindViewHolder`/`onViewRecycled`, но при переиспользовании ViewHolder таймеры всё равно требуют аккуратности при правках.
- `RepetitionAdapter` больше не завязан на позиции: строки описаны `RepetitionRow`, а `DiffUtil` сравнивает `Item` по номеру повторения. При добавлении нового типа строки правьте `getItemViewType`/`onBindViewHolder` и `toRepetitionRows`.
- `submitList` у `ListAdapter` асинхронный: не читайте `currentList` сразу после вызова, если нужены актуальные данные (в `MaterialViewActivity` позиция таблицы ищется по `currentList` при открытии меню — это осознанно, данные уже отрисованы).
- `minSdk 23`: учитывайте проверки версий (уведомления API 26+, `POST_NOTIFICATIONS` API 33+, `BlendMode` API 29+, `icu` API 24+).
- `AlarmScheduler` создаётся в Activity/репозиториях с `applicationContext`, статического состояния нет.
- `IntervalsViewViewModel` держит список задержек локально (`IntervalsViewData.delays`) и обновляет его оптимистично; `observeDelays` в репозитории есть, но экран его пока не использует.
- ИИ-оценка не блокирует повторение: `AiEvaluationRepository` возвращает `Result`, при любой сетевой ошибке `RepetitionViewModel` показывает тост и оставляет ручную оценку. При недоступном сервере серверный fallback (`EVALUATOR=auto`) отвечает эвристикой (`evaluator="heuristic"`).
- `frida-decisions 0.4.0` требует `tokenizers<1.0` (метод `no_truncation()` удалён в 1.0) — версия зафиксирована в `server/requirements-frida*.txt`. FRIDA ONNX на CPU Windows: загрузка ~3 с, инференс ~1–1.6 с на запрос.
- Сервер `server/` использует собственный venv (`.venv`) и не входит в Android-сборку; `requirements.txt` — без модели (эвристика), `requirements-frida*.txt` — с FRIDA.
