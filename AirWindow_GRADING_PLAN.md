# AirWindow — план под рубрику преподавателя (KBTU, Android Development, Fall 2026)

Этот файл строится по `Android_final_project.pdf` и по четырём правилам преподавателя (UX, логика кнопок, тест на друге, объяснение решений).
**Где этот файл спорит с `AirWindow_SPEC.md` — прав этот файл.** Список расхождений в разделе 2.

> В присланном тексте правила нумерованы 1, 2, 4, 5 — пункта 3 нет. Если препод его озвучивал отдельно, допиши сюда.

---

## 0. Как делится оценка (40 баллов)

| Часть | Баллы | Что это значит для нас |
|---|---|---|
| Architecture | 8 | Пакеты, чистый `domain`, Hilt, один StateFlow на экран, UDF |
| Functionality | 11 | 14 пунктов FN, почти все **Must** |
| UI/UX | 7 | Своя M3-тема, Lazy-списки, тёмная тема, landscape, a11y |
| Code quality | 2 | Идиоматичный Kotlin, **ни одного `!!`**, lint |
| Documentation | 2 | README, диаграмма, APK в Release, коммиты |
| **Questions (live)** | **10** | Объяснить *почему*, проследить один тап через все слои |

Часть B (10 баллов) — это четверть всего проекта. Раздел 12 целиком про неё.

**Порядок работы:** сначала все **Must**, потом **Should**, потом **Nice**. Красивую ленту окон делаем рано (это лицо проекта), но не за счёт Must.

---

## 1. Правила преподавателя → что они значат для AirWindow

| Правило | Как исполняем |
|---|---|
| 1. UX/UI чистый и единый | Одна дизайн-система: шкала отступов, общие компоненты, одна тема (раздел 8) |
| 2. Каждая кнопка имеет понятную цель, ведёт себя как ждёт пользователь; необратимое — через подтверждение | Таблица назначения кнопок (9.2) и матрица подтверждений (9.1). «Выйти» **не** выходит сразу |
| 4. Тест на живом человеке | Протокол теста с другом (9.3), делаем **до** защиты, чинить всё, где застрял |
| 5. Объяснить свои решения | Шпаргалка «почему так» (12.2): у каждого решения есть причина в одну фразу |

---

## 2. Исправления к первой спеке (`AirWindow_SPEC.md`)

| Было в первой спеке | Стало (по рубрике) | Пункт |
|---|---|---|
| Пакет `ui/` | **`presentation/`** (рубрика требует именно такое имя) | AR-1 |
| Пакеты `domain`, `data`, `di` | Оставляем, `di/` — верхнеуровневый пакет | AR-1 |
| В `domain` лежал `Clock`/Android-типы, repo возвращал Firebase-подобное | `domain` — чистый Kotlin + `java.time`. Никаких `android.*`, `androidx.room.*`, `retrofit2.*`, `com.google.firebase.*` | AR-2 |
| VM отдавал состояние + отдельные события через Channel | **Один** `StateFlow<UiState>`; одноразовые сообщения — поле внутри `UiState` | AR-5 |
| `value(it)!!` в алгоритме | Без `!!` вообще (код в 5.4) | CQ-2 |
| Display-шрифт задавался размером прямо в компоненте | Только `MaterialTheme.typography.*`, кастомные шрифты прописаны в `Typography` | UI-3 |
| FusedLocation вызывался из UI-слоя | Через интерфейс `LocationProvider` в `domain`, реализация в `data` | AR-6 |
| Экранов: 5, без аргумента | Есть `place/{placeId}` и `placeEdit?placeId=` | FN-3 |
| Уведомления «по желанию» | Разрешение на уведомления — **основная** фича для FN-12 (Deny → объяснение, Allow → работает) | FN-12 |
| Старт-экран решала Activity | Activity держит только `NavHost`; маршрутизацию делает `RootViewModel` | AR-9 |
| Не было Loading/Empty/Error на **каждом** data-экране | Есть на Today, Places, PlaceDetail, Compare | FN-5 |
| Не было Release/APK, skills-таблицы | Раздел 11 | DD-6, DD-7 |

---

## 3. Матрица «требование → реализация → файл → как показать»

Эта же таблица идёт в README (DD-7). Пути относительно `app/src/main/java/kz/airwindow/`.

### 3.1 Architecture (8)

| ID | Пр. | Как делаем | Файл | Показать на защите |
|---|---|---|---|---|
| AR-1 | Must | Пакеты `presentation/ domain/ data/ di/` | дерево проекта | Открыть дерево |
| AR-2 | Must | `domain` без запрещённых импортов | `domain/**` | Команда grep из 3.5 → пусто |
| AR-3 | Must | `domain/repository/PlaceRepository.kt` ↔ `data/repository/PlaceRepositoryImpl.kt` (так для всех 4 репозиториев) | пары файлов | Открыть пару |
| AR-4 | Should | UseCases: `ComputeWindowsUseCase`, `AddPlaceUseCase`, `DeletePlaceUseCase`, `SignInUseCase`, … VM вызывает их | `domain/usecase/**` | Проследить «Сохранить место» |
| AR-5 | Must | `private val _state` + `val state: StateFlow<XUiState>` в каждом VM | `presentation/*/…ViewModel.kt` | Открыть любой VM |
| AR-6 | Must | Composable получает `state` и `onEvent`; ни одного обращения к repo/DAO/API/Firebase из UI | `presentation/**` | Открыть 2 экрана |
| AR-7 | Must | Всё из Hilt: `NetworkModule`, `DatabaseModule`, `FirebaseModule`, `RepositoryModule`, `DispatcherModule`, `@HiltAndroidApp`, `@HiltViewModel`, `@HiltWorker` | `di/**`, `AirWindowApp.kt` | Открыть `di/` |
| AR-8 | Should | Мапперы `PlaceEntity↔Place`, `AirQualityDto→HourPoint`, `PlaceDoc↔Place` | `data/mapper/**` | Показать файл |
| AR-9 | Must | `MainActivity` = `setContent { AirWindowTheme { AppNavHost() } }` | `presentation/MainActivity.kt` | Открыть (10 строк) |
| AR-10 | Should | `AirAlertService : FirebaseMessagingService` в манифесте | `data/push/AirAlertService.kt`, `AndroidManifest.xml` | Открыть манифест |

### 3.2 Functionality (11)

| ID | Пр. | Как делаем | Как показать |
|---|---|---|---|
| FN-1 | Must | Чистая установка APK, весь основной путь без краша | Свежий эмулятор, установка из Release |
| FN-2 | Must | CRUD по «Местам»: create (форма), read (список/детали), update (редактирование), delete (с confirm) | Демо |
| FN-3 | Must | 7 экранов: Auth, Today, Places, PlaceDetail, PlaceEdit, Compare, Settings. Аргументы: `place/{placeId}`, `placeEdit?placeId={id}` | `NavHost` + демо |
| FN-4 | Must | Retrofit `AirQualityApi` (Open-Meteo) + kotlinx.serialization | Открыть интерфейс |
| FN-5 | Must | Loading / Empty / Error+Retry на Today, Places, PlaceDetail, Compare | Авиарежим → «Повторить» |
| FN-6 | Must | Room: `PlaceEntity`, `HourEntity`, DAO возвращают `Flow` | Убить и открыть приложение |
| FN-7 | Must | DataStore: лимит, метрика, тема, тихие часы | Сменить тему → перезапуск |
| FN-8 | Should | Кэш прогноза в Room, оффлайн показывает его | Авиарежим после первой загрузки |
| FN-9 | Must | Данные в VM; поля форм и раскрытые блоки — `rememberSaveable` | Повернуть при загрузке и на пол-заполненной форме |
| FN-10 | Must | Только `viewModelScope`; I/O через внедряемые `CoroutineDispatcher`; ни `GlobalScope`, ни `runBlocking` | Grep |
| FN-11 | Must | Flow из data → `stateIn(viewModelScope, WhileSubscribed(5_000), …)`; `.catch {}` в потоках, `try/catch` в suspend | Открыть VM и репозиторий |
| FN-12 | Must | **Уведомления** (`POST_NOTIFICATIONS`): Deny → экран-объяснение, Allow → уведомление приходит. Плюс геолокация как второй пример | Deny, затем Allow |
| FN-13 | Must | Firebase Auth: регистрация, вход, выход; сессия живёт после убийства процесса | Убить и открыть |
| FN-14 | Must | Firestore `users/{uid}/places/{id}`, rules «только владелец», **не** test mode | Консоль + Rules Playground |

### 3.3 UI/UX (7)

| ID | Пр. | Как делаем |
|---|---|---|
| UI-1 | Must | Только Compose: Column, Row, Box, Text, Button, Image, Modifier |
| UI-2 | Must | `LazyColumn` с `key = { it.id }` на списках; на каждом экране `Scaffold` + `TopAppBar` (на Auth можно `CenterAlignedTopAppBar` с названием) |
| UI-3 | Must | Своя `ColorScheme` (не фиолетовая), своя `Typography`, во всех `Text` — `MaterialTheme.typography.*` |
| UI-4 | Should | Объект `Spacing`, общие компоненты, имя и иконка приложения |
| UI-5 | Should | Тёмная схема проверена на всех экранах |
| UI-6 | Should | Landscape: Today и Compare в две колонки (`BoxWithConstraints`) |
| UI-7 | Should | `contentDescription`, зоны ≥ 48dp, контраст ≥ 4.5:1 |
| UI-8 | Should | Ошибки под полями, `KeyboardType`/`ImeAction`, `Snackbar`, empty-state с иконкой и текстом |
| UI-9 | Nice | `AnimatedVisibility`, `animateContentSize`, `animateColorAsState` на ленте, переходы между экранами |
| UI-10 | Must | `remember`/`mutableStateOf` только для локального UI (раскрыт ли блок), остальное — hoisting |

### 3.4 Code quality (2) и Docs (2)

| ID | Пр. | Как делаем |
|---|---|---|
| CQ-1 | Must | `data class`, `sealed interface` для UiState и результатов, `val` везде где можно, `map/filter/groupBy` |
| CQ-2 | Must | `!!` — ноль штук. Вместо: `?.`, `?:`, `orEmpty()`, `firstOrNull`, `requireNotNull` с сообщением только на программных инвариантах (не на данных сети/БД/Firebase) |
| CQ-3 | Should | Имена `PlacesViewModel`, `AddPlaceUseCase`; один класс — одна обязанность; общий код вынесен в компоненты |
| CQ-4 | Should | `./gradlew lint` без ошибок; нет закомментированного кода; **весь пользовательский текст в `strings.xml`** |
| DD-1 | Must | Осмысленные коммиты, по фичам (раздел 11.1) |
| DD-2 | Must | README: идея, фичи, setup (Firebase; ключ API не нужен), библиотеки |
| DD-3 | Must | Диаграмма слоёв + дерево пакетов в README |
| DD-4 | Should | 4–6 скриншотов, минимум один тёмный |
| DD-5 | Should | Видео 2 минуты, ссылка в README |
| DD-6 | Must | Debug APK в GitHub Release |
| DD-7 | Should | Таблица навыков (3.1–3.4) в README |

### 3.5 Команды самопроверки (прогонять перед каждым коммитом в main и за день до защиты)

```bash
cd app/src/main/java/kz/airwindow

# AR-2: должно быть пусто
grep -rnE "import (android\.|androidx\.|retrofit2|okhttp3|com\.google\.firebase|com\.google\.android)" domain/

# AR-6: UI не знает про data
grep -rnE "import kz\.airwindow\.data" presentation/

# CQ-2: должно быть пусто
grep -rn '!!' ../../../../../ --include=*.kt

# FN-10: должно быть пусто
grep -rnE "GlobalScope|runBlocking" ../../../../../ --include=*.kt

# UI-3: размеры шрифтов и цвета только в theme/
grep -rnE "fontSize\s*=|Color\(0x" presentation/ | grep -v "presentation/theme/"

# CQ-4: строки в Compose-коде (должны быть через stringResource)
grep -rnE 'Text\(\s*"' presentation/

cd - && ./gradlew lint
```

Эти же команды — готовый ответ, если препод скажет «докажите, что domain чистый».

---

## 4. Структура проекта

```
kz.airwindow
├─ AirWindowApp.kt                       // @HiltAndroidApp, канал уведомлений
├─ di/
│   ├─ NetworkModule.kt                  // OkHttp, Retrofit, AirQualityApi
│   ├─ DatabaseModule.kt                 // Room, DAO
│   ├─ FirebaseModule.kt                 // FirebaseAuth, FirebaseFirestore
│   ├─ RepositoryModule.kt               // @Binds интерфейс → реализация
│   ├─ DispatcherModule.kt               // @IoDispatcher, @DefaultDispatcher
│   └─ PlatformModule.kt                 // DataStore, LocationProvider, Notifier, Clock
├─ domain/                               // чистый Kotlin
│   ├─ model/        Place, HourPoint, VentWindow, WindowsResult, Metric, UserSettings, AuthUser, AppError
│   ├─ repository/   AirRepository, PlaceRepository, AuthRepository, SettingsRepository, LocationProvider, Notifier
│   └─ usecase/
│       ├─ air/      ObserveForecastUseCase, RefreshForecastUseCase, ComputeWindowsUseCase, CompareRegionsUseCase
│       ├─ place/    ObservePlacesUseCase, GetPlaceUseCase, AddPlaceUseCase, UpdatePlaceUseCase, DeletePlaceUseCase, ValidatePlaceUseCase
│       ├─ auth/     ObserveAuthUseCase, SignInUseCase, SignUpUseCase, SignOutUseCase
│       └─ settings/ ObserveSettingsUseCase, SetLimitUseCase, SetMetricUseCase, SetThemeUseCase
├─ data/
│   ├─ remote/       AirQualityApi, dto/AirQualityDto, firestore/PlaceRemoteSource, PlaceDoc
│   ├─ local/        AirDatabase, dao/PlaceDao, dao/HourDao, entity/*, prefs/SettingsDataStore
│   ├─ mapper/       PlaceMappers, HourMappers
│   ├─ repository/   AirRepositoryImpl, PlaceRepositoryImpl, AuthRepositoryImpl, SettingsRepositoryImpl
│   ├─ platform/     FusedLocationProvider, AndroidNotifier
│   ├─ work/         AirCheckWorker
│   └─ push/         AirAlertService                 // FirebaseMessagingService
└─ presentation/
    ├─ MainActivity.kt                   // только NavHost
    ├─ navigation/   AppNavHost, Routes
    ├─ theme/        Color, Type, Shape, Spacing, Theme
    ├─ components/   WindowStrip, NextWindowCard, LimitSlider, PlaceRow, ConfirmDialog,
    │                StatusBanner, EmptyState, ErrorState, LoadingState, PermissionRationale
    ├─ root/         RootViewModel
    ├─ auth/         AuthScreen, AuthViewModel, AuthUiState
    ├─ today/        TodayScreen, TodayViewModel, TodayUiState
    ├─ places/       PlacesScreen, PlacesViewModel, PlacesUiState
    ├─ placedetail/  PlaceDetailScreen, …ViewModel, …UiState        // аргумент placeId
    ├─ placeedit/    PlaceEditScreen, …ViewModel, …UiState          // аргумент placeId (необязательный)
    ├─ compare/      CompareScreen, …ViewModel, …UiState
    └─ settings/     SettingsScreen, …ViewModel, …UiState
```

`AirCheckWorker` и `AirAlertService` лежат в `data/`, потому что это Android-инфраструктура. Они **не** содержат бизнес-логики: вызывают use case-ы.

Схема зависимостей (она же диаграмма для README, DD-3):

```
 presentation ──▶ domain ◀── data
      │             ▲          │
      └───────┬─────┘          │
              ▼                ▼
             di  (знает всех, собирает граф Hilt)

presentation → domain : ViewModel вызывает UseCase
data         → domain : Impl реализует интерфейс репозитория
domain       → ничего : чистый Kotlin
```

---

## 5. Шаблоны кода (по ним пишем весь проект)

### 5.1 UiState и ViewModel (AR-5, FN-9, FN-11, UI-10)

```kotlin
// presentation/places/PlacesUiState.kt
sealed interface PlacesContent {
    data object Loading : PlacesContent
    data object Empty : PlacesContent
    data class Data(val places: List<PlaceItem>) : PlacesContent
    data class Error(val message: UiText) : PlacesContent
}

data class PlacesUiState(
    val content: PlacesContent = PlacesContent.Loading,
    val placeToDelete: PlaceItem? = null,      // показывает confirm-диалог
    val snackbar: UiText? = null               // одноразовое сообщение внутри состояния
)

sealed interface PlacesEvent {
    data object Retry : PlacesEvent
    data class OpenPlace(val id: String) : PlacesEvent
    data class AskDelete(val place: PlaceItem) : PlacesEvent
    data object ConfirmDelete : PlacesEvent
    data object DismissDelete : PlacesEvent
    data object SnackbarShown : PlacesEvent
}
```

```kotlin
// presentation/places/PlacesViewModel.kt
@HiltViewModel
class PlacesViewModel @Inject constructor(
    observePlaces: ObservePlacesUseCase,
    private val deletePlace: DeletePlaceUseCase,
) : ViewModel() {

    private val retry = MutableStateFlow(0)
    private val local = MutableStateFlow(LocalUi())          // диалог и сообщение

    val state: StateFlow<PlacesUiState> =
        retry.flatMapLatest {
            observePlaces()
                .map<List<Place>, PlacesContent> { list ->
                    if (list.isEmpty()) PlacesContent.Empty
                    else PlacesContent.Data(list.map(Place::toItem))
                }
                .catch { emit(PlacesContent.Error(it.toUiText())) }
        }
            .combine(local) { content, l ->
                PlacesUiState(content, l.placeToDelete, l.snackbar)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlacesUiState())

    fun onEvent(e: PlacesEvent) { /* when (e) … */ }

    private data class LocalUi(val placeToDelete: PlaceItem? = null, val snackbar: UiText? = null)
}
```

Объяснение для защиты: `MutableStateFlow` приватные (`retry`, `local`), наружу — один `StateFlow<PlacesUiState>`. Ошибка внутри Flow ловится `catch` и превращается в состояние, а не в краш. `WhileSubscribed(5_000)` — поток не перезапускается при повороте (пауза < 5 с), но останавливается, когда приложение ушло в фон.

### 5.2 Экран — stateless (AR-6, UI-10)

```kotlin
@Composable
fun PlacesRoute(vm: PlacesViewModel = hiltViewModel(), onOpenPlace: (String) -> Unit, onAdd: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    PlacesScreen(state = state, onEvent = vm::onEvent, onAdd = onAdd, onOpenPlace = onOpenPlace)
}

@Composable
fun PlacesScreen(state: PlacesUiState, onEvent: (PlacesEvent) -> Unit, /* … */) {
    val snackbarHost = remember { SnackbarHostState() }
    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) { snackbarHost.showSnackbar(text); onEvent(PlacesEvent.SnackbarShown) }
    }
    Scaffold(topBar = { /* TopAppBar */ }, snackbarHost = { SnackbarHost(snackbarHost) }, floatingActionButton = { /* … */ }) { pad ->
        when (val c = state.content) {
            PlacesContent.Loading -> LoadingState(Modifier.padding(pad))
            PlacesContent.Empty   -> EmptyState(/* иконка + текст + кнопка «Добавить место» */)
            is PlacesContent.Error -> ErrorState(c.message, onRetry = { onEvent(PlacesEvent.Retry) })
            is PlacesContent.Data -> LazyColumn(contentPadding = pad) {
                items(c.places, key = { it.id }) { PlaceRow(it, /* … */) }
            }
        }
    }
    state.placeToDelete?.let { p -> ConfirmDialog(/* текст из 9.1 */) }
}
```

Правила: `Route`-обёртка знает VM, `Screen` знает только `state` и лямбды (его легко показать в Preview и тестировать). Ни один `Screen` не импортирует `data.*`.

### 5.3 Репозиторий: пара (AR-3, AR-8)

```kotlin
// domain/repository/PlaceRepository.kt  — без Room и Firebase
interface PlaceRepository {
    fun observeAll(): Flow<List<Place>>
    suspend fun get(id: String): Place?
    suspend fun upsert(place: Place)
    suspend fun delete(id: String)
    suspend fun startSync(uid: String)
}
```

```kotlin
// data/repository/PlaceRepositoryImpl.kt
class PlaceRepositoryImpl @Inject constructor(
    private val dao: PlaceDao,
    private val remote: PlaceRemoteSource,
    @IoDispatcher private val io: CoroutineDispatcher,
) : PlaceRepository {
    override fun observeAll() = dao.observeAll().map { rows -> rows.map(PlaceEntity::toDomain) }
    override suspend fun upsert(place: Place) = withContext(io) {
        dao.upsert(place.toEntity())
        runCatching { remote.set(place.toDoc()) }      // Firestore упал — Room уже сохранил
    }
    /* … */
}
```

Привязка в `RepositoryModule`: `@Binds abstract fun place(impl: PlaceRepositoryImpl): PlaceRepository`.

### 5.4 Алгоритм окон без `!!` (CQ-2)

```kotlin
class ComputeWindowsUseCase @Inject constructor() {
    operator fun invoke(hours: List<HourPoint>, metric: Metric, limit: Double, now: LocalDateTime): WindowsResult {
        val from = now.truncatedTo(ChronoUnit.HOURS)
        val slice = hours.filter { !it.time.isBefore(from) && it.time.isBefore(from.plusHours(24)) }

        fun HourPoint.valueOrNull(): Double? = when (metric) {
            Metric.PM25 -> pm25
            Metric.US_AQI -> usAqi?.toDouble()
        }

        val windows = mutableListOf<VentWindow>()
        var run = emptyList<Pair<HourPoint, Double>>()
        fun flush() {
            if (run.isNotEmpty()) {
                val values = run.map { it.second }
                windows += VentWindow(run.first().first.time, run.last().first.time.plusHours(1), values.average(), values.max())
            }
            run = emptyList()
        }
        for (h in slice) {
            val v = h.valueOrNull()
            val contiguous = run.lastOrNull()?.first?.time?.plusHours(1) == h.time
            if (run.isNotEmpty() && !contiguous) flush()
            if (v != null && v <= limit) run = run + (h to v) else flush()
        }
        flush()

        val cleanest = slice.mapNotNull { h -> h.valueOrNull()?.let { h to it } }.minByOrNull { it.second }
        return WindowsResult(
            windows = windows,
            next = windows.firstOrNull { it.endExclusive.isAfter(now) },
            longest = windows.maxByOrNull { it.hours },
            cleanestHour = cleanest?.first,
            cleanestValue = cleanest?.second,
            openHours = windows.sumOf { it.hours },
            gaps = slice.count { it.valueOrNull() == null },
        )
    }
}
```

Класс в `domain`, использует только `java.time` и `kotlin.*`.

### 5.5 Диспетчеры и корутины (FN-10)

```kotlin
@Qualifier annotation class IoDispatcher
@Qualifier annotation class DefaultDispatcher

@Module @InstallIn(SingletonComponent::class)
object DispatcherModule {
    @Provides @IoDispatcher fun io(): CoroutineDispatcher = Dispatchers.IO
    @Provides @DefaultDispatcher fun default(): CoroutineDispatcher = Dispatchers.Default
}
```

- Room и Retrofit suspend-функции уже main-safe, но обёртка `withContext(io)` вокруг записи в Room + Firestore делает намерение явным (и тестируется подменой диспетчера).
- Расчёт окон (CPU) — `flowOn(default)`.
- Воркер — `CoroutineWorker`, он сам в корутине; `GlobalScope` не нужен.

### 5.6 Навигация (FN-3, AR-9)

```kotlin
sealed class Route(val path: String) {
    data object Auth : Route("auth")
    data object Today : Route("today")
    data object Places : Route("places")
    data object Compare : Route("compare")
    data object Settings : Route("settings")
    data object PlaceDetail : Route("place/{placeId}") { fun of(id: String) = "place/$id" }
    data object PlaceEdit : Route("placeEdit?placeId={placeId}") { fun of(id: String? = null) = if (id == null) "placeEdit" else "placeEdit?placeId=$id" }
}
```

`navArgument("placeId") { type = NavType.StringType; nullable = true }` для `PlaceEdit`. VM достаёт аргумент из `SavedStateHandle["placeId"]`.

Куда ведёт `RootViewModel`: `AuthState.Unknown → splash`, `SignedOut → Auth`, `SignedIn → Today`. Благодаря этому после убийства процесса пользователь сразу попадает на Today (FN-13).

### 5.7 Hilt и Activity (AR-7, AR-9)

```kotlin
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AirWindowTheme { AppNavHost() } }
    }
}
```

Никакой логики, `new`-конструкторов репозиториев и `Firebase.*` в этом файле быть не должно.

---

## 6. Данные

(Формат запроса, DTO, Room-сущности, Firestore-структура — как в `AirWindow_SPEC.md`, раздел 6. Ниже только то, что нужно рубрике.)

| Хранилище | Что хранит | Рубрика |
|---|---|---|
| Open-Meteo через Retrofit | Почасовой прогноз `pm2_5, pm10, us_aqi` | FN-4 |
| Room `hours` | Кэш прогноза, показывается оффлайн, свежесть 30 мин | FN-6, FN-8 |
| Room `places` | Места пользователя | FN-2, FN-6 |
| DataStore | `limitPm25`, `limitUsAqi`, `metric`, `theme`, `quietFrom/To`, `selectedPlaceId` | FN-7 |
| Firestore `users/{uid}/places/{id}` | Места в облаке | FN-14 |
| Firebase Auth | Сессия | FN-13 |

Источник правды для UI — Room. Firestore синхронизируется фоном; его ошибка не ломает интерфейс.

**Rules (никакого test mode):**

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
    match /users/{uid}/places/{placeId} {
      allow create, update: if request.auth != null && request.auth.uid == uid
        && request.resource.data.name is string
        && request.resource.data.name.size() > 0 && request.resource.data.name.size() <= 40
        && request.resource.data.lat is number && request.resource.data.lat >= -90 && request.resource.data.lat <= 90
        && request.resource.data.lon is number && request.resource.data.lon >= -180 && request.resource.data.lon <= 180;
    }
  }
}
```

Проверка в Rules Playground, которую покажем: (1) чтение `/users/A/places/x` от пользователя A — разрешено; (2) от пользователя B — отказ; (3) без авторизации — отказ.

> Первая версия rules из старой спеки разрешала всё владельцу на уровне `users/{uid}` и отдельно валидировала места. Правило из 3-й строки выше общее, а более узкое для `places` описывает валидацию — в Firestore разрешение даёт **любое** совпавшее `allow`, поэтому валидация на `create/update` не сработает, если общее правило уже разрешило запись. **Перед защитой проверь это в Playground**: если невалидное место проходит, убери общее правило `{document=**}` и пропиши `allow read, delete` для каждой коллекции отдельно (как в первой спеке).

---

## 7. Состояния экранов (FN-5)

| Экран | Loading | Empty | Error + Retry |
|---|---|---|---|
| Today | Скелет: 24 серые створки с лёгкой пульсацией | Нет ни одного места → «Добавьте первое место» + кнопка | Нет сети и нет кэша → иконка, «Не удалось загрузить прогноз», кнопка **Повторить**. Есть кэш → данные + `StatusBanner` «Нет сети. Данные от 14:05» |
| Places | Скелет строк | «Мест пока нет» + кнопка | «Не удалось загрузить места» + Повторить |
| PlaceDetail | Скелет | Место не найдено (удалено с другого устройства) → «Это место удалено» + «К списку» | Ошибка + Повторить |
| Compare | Скелет двух лент | Меньше двух мест → «Для сравнения нужно минимум два места» + кнопка добавить | Ошибка + Повторить |

Проверка по рубрике: включаем авиарежим, открываем экран без кэша → видим Error, выключаем авиарежим, жмём «Повторить» → данные появились.

Общие компоненты `LoadingState`, `EmptyState(icon, title, text, actionLabel, onAction)`, `ErrorState(message, onRetry)` — один раз написаны и переиспользуются на всех четырёх экранах (это же UI-4).

---

## 8. Дизайн-система под рубрику

Концепция, палитра и компонент `WindowStrip` — как в первой спеке (раздел 3). Добавляем то, что требует рубрика.

### 8.1 Своя M3-схема (UI-3)

Собираем `lightColorScheme(...)` / `darkColorScheme(...)` из палитры первой спеки:

| M3-роль | Светлая | Тёмная |
|---|---|---|
| primary | `#1F5F4A` | `#6FCB9A` |
| onPrimary | `#FFFFFF` | `#00382A` |
| primaryContainer | `#D6EBDD` | `#1B4A3A` |
| background | `#F4F2ED` | `#0F1311` |
| surface | `#FBFAF7` | `#171C19` |
| surfaceVariant | `#E7E4DC` | `#232A26` |
| onSurface | `#16191C` | `#E8EAE5` |
| onSurfaceVariant | `#5E645F` | `#9AA19B` |
| outline | `#CFCBC0` | `#38403B` |
| error | `#B3261E` | `#E0735A` |

Доменные цвета (`open`, `closed`, `warn`, `bad`) кладём в `ExtendedColors` через `CompositionLocal` в `theme/`, чтобы их тоже брали из темы, а не писали hex в экранах.

### 8.2 Типографика только из темы

Кастомные шрифты подключаем один раз в `Type.kt`. Экраны используют **только** `MaterialTheme.typography.<slot>`:

| Где в UI | Слот |
|---|---|
| Большое число PM2.5 на Today | `displayLarge` (JetBrains Mono) |
| Заголовок экрана / карточки | `titleLarge` / `titleMedium` |
| Обычный текст | `bodyLarge` / `bodyMedium` |
| Подписи, чипы, часы под лентой | `labelMedium` / `labelSmall` |
| Числа в списках | `bodyMedium` + моно-шрифт, заданный в слоте `labelLarge` |

Если нужно число особой формы — добавляем слот-расширение в `Type.kt`, а не `fontSize =` в экране. Проверка — grep из 3.5.

### 8.3 Шкала отступов (UI-4)

```kotlin
object Spacing { val xs = 4.dp; val s = 8.dp; val m = 16.dp; val l = 24.dp; val xl = 32.dp }
```

Отступы экрана — `Spacing.m`. Других «магических» dp в экранах нет (кроме размеров самой ленты). Радиусы: `Shapes` в теме (small 10, medium 14, large 20).

### 8.4 Landscape (UI-6)

На Today и Compare:

```kotlin
BoxWithConstraints {
    if (maxWidth >= 600.dp) Row { Column(Modifier.weight(1f)) { /* число, карточка окна */ }
                                  Column(Modifier.weight(1f)) { /* лента, слайдер */ } }
    else Column { /* всё друг под другом, прокрутка */ }
}
```

Все экраны с формами и списками — в `verticalScroll` / `LazyColumn`, чтобы ничего не обрезалось при повороте.

### 8.5 Доступность (UI-7)

- Иконки-кнопки: `contentDescription` из `strings.xml` («Удалить место», «Назад»). Декоративные — `null`.
- `WindowStrip`: `semantics { contentDescription = "Окна проветривания: открыто 6 часов, ближайшее окно с 03 до 07" }`; тап по створке — через `semantics` с `onClick`.
- Минимум 48dp: `IconButton`, `Switch`, чипы; у `Slider` дорожка достаточно высокая.
- Информация не только цветом: закрытые часы со штриховкой, плюс числа.

### 8.6 Анимации (UI-9)

| Где | Что |
|---|---|
| Лента | `animateColorAsState` для створки при смене лимита |
| Карточка окна | `animateContentSize` при смене «есть окно/нет окна» |
| Баннер оффлайна | `AnimatedVisibility` (slideIn + fadeIn) |
| Между экранами | `fadeIn/fadeOut` для вкладок, `slideInHorizontally` для вхождения в детали |
| Раскрытие «подробнее» на PlaceDetail | `AnimatedVisibility` |

Анимации короткие (150–250 мс) и всегда что-то объясняют; декоративных нет.

---

## 9. UX по правилам преподавателя

### 9.1 Матрица подтверждений: что необратимо → спрашиваем

| Действие | Необратимо? | Поведение |
|---|---|---|
| Выйти из аккаунта | Да, теряется сессия | **Диалог** «Выйти из аккаунта?» / «Вы уверены, что хотите выйти?» — «Выйти» / «Остаться». Только после «Выйти» вызывается `SignOutUseCase` |
| Удалить место | Да | Диалог «Удалить «Школа»?» / «Настройки уведомлений будут потеряны.» — «Удалить» / «Отмена» |
| Уйти с формы с правками (кнопка «назад», стрелка в TopAppBar, системный жест) | Да, правки пропадут | Диалог «Отменить изменения?» — «Отменить» / «Продолжить». Если правок нет — уходим молча |
| Выключить уведомления у места | Нет | Без диалога, мгновенно, Snackbar «Уведомления выключены» |
| Сменить лимит, метрику, тему | Нет | Без диалога |
| Сохранить место | Нет | Без диалога; Snackbar «Место сохранено» |

Правила реализации:
- Диалог — один компонент `ConfirmDialog`, текст из `strings.xml`, у деструктивной кнопки цвет `error`.
- Свайп на удаление не удаляет сам: показывает диалог, при «Отмена» строка возвращается.
- Сравнение «есть ли несохранённое»: `form != initialForm` в VM (поле `isDirty` в `UiState`), обработка `BackHandler(enabled = state.isDirty)`.
- После подтверждённого удаления — Snackbar «Место удалено».

### 9.2 Назначение каждого экрана и кнопки

Для каждой кнопки: что делает, что ожидает пользователь. Если на защите спросят «зачем эта кнопка» — ответ в этой таблице.

| Экран | Элемент | Цель | Ожидание пользователя |
|---|---|---|---|
| Auth | «Войти» / «Создать аккаунт» | Вход / регистрация | Попадаю на «Сегодня»; при ошибке — текст под полем или Snackbar |
| Auth | Переключатель Вход↔Регистрация | Выбор режима | Меняется заголовок и кнопка, введённый email сохраняется |
| Auth | Иконка «глаз» | Показать пароль | Пароль виден/скрыт |
| Today | Название места в шапке | Сменить место | Открывается список мест выбора |
| Today | Слайдер лимита | Задать, что для меня «чисто» | Лента перекрашивается сразу |
| Today | Чипы 10/15/25/35 | Быстрый выбор лимита | Слайдер прыгает на значение |
| Today | «Сравнить» | Перейти на Compare | Открывается сравнение с текущим местом |
| Today | Pull-to-refresh | Обновить | Спиннер, затем «Обновлено 14:05» |
| Places | FAB «+» | Добавить место | Форма создания |
| Places | Тап по строке | Открыть детали | PlaceDetail по id |
| Places | Иконка корзины / свайп | Удалить | Диалог подтверждения |
| PlaceDetail | «Редактировать» | Изменить место | PlaceEdit с этим id |
| PlaceDetail | Переключатель «Уведомлять об окнах» | Включить/выключить пуши | При первом включении — запрос разрешения |
| PlaceDetail | «Показать на Today» | Сделать место текущим | Переход на Today с этим местом |
| PlaceEdit | Пресеты районов | Быстро задать координаты | Поля широты/долготы заполняются |
| PlaceEdit | «Моё местоположение» | Взять координаты с телефона | Запрос разрешения → поля заполнены |
| PlaceEdit | «Сохранить» | Создать/обновить | Недоступна, пока есть ошибки; после — возврат на список |
| PlaceEdit | «Назад» | Выйти без сохранения | Диалог, если есть правки |
| Compare | Два выпадающих списка | Выбрать два места | Обе ленты обновляются |
| Settings | Метрика, лимит, тема, тихие часы | Настроить приложение | Применяется сразу, переживает перезапуск |
| Settings | «Выйти» | Завершить сессию | Диалог → экран входа |

Правило: **нет кнопок «на будущее»**. Если функции нет — кнопки нет.

### 9.3 Тест на живом человеке (правило 4)

Когда: за 1–2 дня до защиты, когда сборка уже стабильна. Кто: человек, который не видел приложение и не знает про проект.

Протокол:
1. Дай телефон с **чистой установкой** (APK из Release). Скажи только: «Это приложение про воздух в Алматы. Сделай, что получится».
2. **Ничего не объясняй и не подсказывай.** Молчи, смотри, записывай, где завис больше 5 секунд, куда тыкнул не туда, что сказал вслух.
3. Дай шесть задач (по одной, не показывая как):
   1. «Создай аккаунт.»
   2. «Узнай, когда сегодня можно открыть окно.»
   3. «Добавь место — например, твой район.»
   4. «Сделай так, чтобы приложение предупреждало об окне.»
   5. «Удали это место.»
   6. «Выйди из аккаунта.»
4. После — три вопроса: «Что было непонятно?», «Что бы ты убрал?», «Что понравилось?».

Таблица для записи:

| Задача | Прошёл сам? | Время | Где застрял / что сказал | Что чиню |
|---|---|---|---|---|
| 1 |  |  |  |  |
| … |  |  |  |  |

Типичные места, где застревают (закладываем заранее):
- Не понятно, что значат зелёное и серое → под лентой **легенда** «Открыто / Закрыто (выше лимита)».
- Не понятно, что слайдер — это «мой порог» → подпись «Что для вас чистый воздух: до 15 µg/m³» над слайдером.
- Не нашёл, как добавить место → у пустого списка кнопка, FAB подписан.
- Не понял, зачем разрешение → объяснение до системного запроса, одно предложение «зачем».
- Не нашёл «Выйти» → в Настройках отдельная секция «Аккаунт».
- Ничего не произошло после нажатия → любое действие даёт видимую реакцию (индикатор, Snackbar, переход).

Повторить тест после правок с **другим** человеком, если время есть.

---

## 10. Разрешения (FN-12)

**Основная фича: уведомления.** Дополнительная: локация.

Сценарий «Deny, затем Allow» для уведомлений (API 33+):

1. На PlaceDetail пользователь включает «Уведомлять об окнах».
2. Если разрешение уже есть → включаем.
3. Если нет → сначала **наш экран/диалог-объяснение** («Мы отправим уведомление, когда у вас откроется окно. Без разрешения этого не получится»), кнопки «Разрешить» / «Не сейчас».
4. «Разрешить» → системный запрос (`rememberLauncherForActivityResult(RequestPermission())`).
5. **Allow** → переключатель включён, запускается воркер, при проверке приходит уведомление.
6. **Deny** → переключатель остаётся выключенным, под ним текст «Без разрешения уведомления не придут» и кнопка **«Открыть настройки»** (`Settings.ACTION_APP_NOTIFICATION_SETTINGS`). Приложение продолжает работать.
7. «Больше не спрашивать» → системный запрос не показывается, остаётся только кнопка настроек.

На API ниже 33 разрешение не требуется — переключатель включается сразу (проверяем `Build.VERSION.SDK_INT`).

Где что живёт (AR-6): состояние «разрешение есть/нет» приходит в VM как `Boolean` из UI-обёртки через событие `PermissionResult(granted)`. VM решает, что показывать. Composable только запускает системный launcher; в `Notifier` (интерфейс в `domain`) разрешение не лезет.

Локация («Моё местоположение»): та же схема с `ACCESS_COARSE_LOCATION`, отказ → пресеты и ручной ввод остаются.

---

## 11. Документация и поставка

### 11.1 Коммиты (DD-1)

Один смысл — один коммит, глагол в начале. Примеры порядка:

```
chore: init project, hilt, compose, version catalog
feat(theme): custom M3 color scheme and typography
feat(domain): models and ComputeWindowsUseCase with tests
feat(data): Open-Meteo api, dto and mappers
feat(data): room entities, daos and forecast cache
feat(data): datastore settings
feat(ui): WindowStrip component
feat(today): today screen with limit slider
feat(auth): firebase auth sign up/in/out and session gate
feat(places): places list, detail, edit with CRUD
feat(sync): firestore sync and security rules
feat(ux): confirm dialogs for sign out, delete and unsaved changes
feat(notify): notification permission flow, worker, FCM service
feat(compare): compare two places
fix(ui): landscape layout for today
docs: README with architecture diagram and skills table
```

Не коммитить «fix», «update», «final», «aaa». Не сжимать всё в один коммит перед сдачей.

### 11.2 README (DD-2…DD-7) — каркас

```markdown
# AirWindow
Одна фраза: «Когда сегодня в Алматы можно открыть окно».

## Фичи
- 24-часовая лента окон проветривания, лимит PM2.5 регулируется ползунком
- Несколько мест, сравнение (Центр vs Медеу)
- Уведомления о начале окна
- Оффлайн-кэш, тёмная тема, русский интерфейс

## Скриншоты      (4–6 шт., минимум один тёмный)
## Демо-видео     (ссылка, 2 минуты)
## Скачать        (ссылка на GitHub Release с debug APK)

## Архитектура
(диаграмма из раздела 4 + дерево пакетов)
Правило зависимостей: presentation → domain ← data; domain без Android/Room/Retrofit/Firebase.

## Настройка
1. Создайте проект Firebase, добавьте Android-приложение `kz.airwindow`.
2. Положите `google-services.json` в `app/`.
3. Включите Authentication → Email/Password и Firestore.
4. Опубликуйте rules из `firestore.rules`.
5. Ключ API для Open-Meteo не нужен.
6. `./gradlew assembleDebug`

## Библиотеки
Compose, Material 3, Hilt, Room, DataStore, Retrofit, kotlinx.serialization, Coroutines/Flow, WorkManager, Firebase Auth/Firestore/Messaging, Navigation Compose, Play Services Location.

## Таблица навыков   (раздел 3.1–3.4 этого плана)
## Данные            Open-Meteo, CC BY 4.0
```

Положи `firestore.rules` в корень репозитория, чтобы README ссылался на реальный файл.

### 11.3 APK в GitHub Release (DD-6)

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
git tag v1.0.0 && git push origin v1.0.0
gh release create v1.0.0 app/build/outputs/apk/debug/app-debug.apk \
  --title "AirWindow 1.0" --notes "Debug APK for grading"
```

Обязательно поставь этот APK на **чистый** эмулятор (без Android Studio-сборки) и пройди основной путь (FN-1). Для чистого эмулятора нужен свой `google-services.json` в сборке — APK его уже содержит.

### 11.4 Видео (DD-5) и скриншоты (DD-4)

- Видео ≤ 2 минуты: вход → лента и ползунок → добавить место → уведомление → сравнение → выход с диалогом. Запись с эмулятора встроенной кнопкой записи.
- Скриншоты: Today (светлая), Today (тёмная), Places, PlaceEdit с ошибкой валидации, Compare, диалог выхода.

---

## 12. Часть B — устные вопросы (10 баллов)

### 12.1 «Проследи один тап через все слои»

Готовь **два** маршрута, проговори вслух.

**Маршрут 1: «Сохранить место»**

1. `PlaceEditScreen`: тап по кнопке → `onEvent(PlaceEditEvent.Save)`. Composable ничего не знает о БД.
2. `PlaceEditViewModel.onEvent` → валидирует через `ValidatePlaceUseCase`; ошибки кладёт в `UiState`.
3. Если ок → `viewModelScope.launch { addPlace(place) }` (`AddPlaceUseCase` из `domain`).
4. `AddPlaceUseCase` → `PlaceRepository.upsert(place)` (интерфейс из `domain`).
5. `PlaceRepositoryImpl` (в `data`) → `place.toEntity()` → `PlaceDao.upsert` (Room, поток `observeAll` сам перерисует список).
6. Там же → `PlaceRemoteSource.set(place.toDoc())` → Firestore `users/{uid}/places/{id}`.
7. `PlacesViewModel` получает новый список из Flow Room → `UiState` обновился → `PlacesScreen` перерисовался.

**Маршрут 2: «Двигаю ползунок лимита»**

1. `Slider.onValueChange` → `TodayEvent.LimitChanged(v)`.
2. `TodayViewModel` кладёт значение в локальный `MutableStateFlow` (мгновенный отклик) и пишет в DataStore через `SetLimitUseCase` с debounce.
3. `combine(forecast, limit)` → `ComputeWindowsUseCase` (на `Dispatchers.Default`) → новый `TodayUiState`.
4. `WindowStrip` получает новый `limit` и список часов → `animateColorAsState` перекрашивает створки.

### 12.2 «Почему так» — готовые ответы

| Вопрос | Ответ (суть) |
|---|---|
| Почему окна, а не просто цифра качества воздуха? | Решение «открыть форточку» принимается на день вперёд. Одна цифра «сейчас» не отвечает, а интервалы — отвечают |
| Почему порог задаёт пользователь? | «Чисто» у астматика и у здорового разное. Приложение не решает за человека |
| Почему PM2.5 по умолчанию, а не AQI? | У PM2.5 суточный разброс в разы, на нём ползунок виден. AQI — переключатель для тех, кто привык |
| Почему лента из створок, а не график-линия? | Нужен ответ «да/нет по часу». Створка открыта или закрыта; линия заставляет читать ось |
| Почему штриховка у закрытых часов? | Чтобы не зависеть только от цвета (дальтонизм) |
| Почему Room — источник правды, а не Firestore? | Работает оффлайн, быстрый отклик; Firestore — синхронизация между устройствами |
| Почему кэш 30 минут? | Open-Meteo обновляет прогноз часами; чаще ходить в сеть смысла нет, экономим батарею и трафик |
| Почему use case-ы, а не логика во ViewModel? | VM остаётся про состояние экрана; алгоритм окон тестируется без Android |
| Почему `domain` без Android-импортов? | Правило зависимостей: бизнес-логика не зависит от фреймворка, её можно тестировать как обычный Kotlin |
| Почему один `StateFlow<UiState>`, а не много? | Один снимок экрана — нет рассинхрона между полями, проще тестировать и восстанавливать после поворота |
| Почему sealed interface для состояния? | Компилятор заставляет обработать Loading, Empty, Data и Error: нельзя забыть состояние |
| Почему `WhileSubscribed(5_000)`? | При повороте поток не перезапускается (пауза короче 5 с), в фоне — останавливается |
| Почему Hilt, а не Koin? | Проверка графа при компиляции, интеграция с `@HiltViewModel` и `@HiltWorker` |
| Почему WorkManager, а не Service с таймером? | Гарантированный периодический запуск при ограничениях ОС (Doze), переживает перезагрузку; свой Service система убила бы |
| Зачем тогда FirebaseMessagingService? | Приём push-сообщений с сервера — задача именно сервиса; не заменяется воркером |
| Почему разрешение просим не на старте? | Пользователь понимает, зачем, в момент включения функции; доверие и больше согласий |
| Почему подтверждения только у необратимых действий? | Подтверждение — трение. Ставим его только там, где ошибка стоит данных |
| Почему тёмная тема — отдельная схема, а не инверсия? | Тёмные цвета подбираются по контрасту отдельно, иначе зелёный «выжигает» глаза |
| Почему Single-Activity? | Навигацию, состояние и тему держит Compose; нет дублирования жизненного цикла |
| Почему не храним пароль? | Это работа Firebase Auth; приложение хранит только сессию SDK |

### 12.3 Повторить по лекциям 1–13 (быстрые вопросы к своему коду)

Подготовь ответ в 1–2 фразы на каждый:

- **L1 Kotlin:** `val` vs `var`, `data class`, null safety (`?.`, `?:`), `sealed`, лямбды и коллекции (`map/filter/groupBy`).
- **L2 Lifecycle/Gradle:** `onCreate/onStart/onResume`, что происходит при повороте, `AndroidManifest`, `build.gradle` модуль vs проект.
- **L3 Activities/Services:** что такое Intent, зачем Service, чем Foreground отличается от Background.
- **L4 Compose basics/State:** `remember` vs `rememberSaveable`, recomposition, state hoisting, `Modifier`.
- **L5 Layout/Navigation:** `LazyColumn` и `key`, `Scaffold`, `NavHost`, как передать аргумент.
- **L6 MVVM/UDF:** что такое ViewModel и почему переживает поворот, `StateFlow` vs `LiveData`, UDF.
- **L7 Room/DataStore:** `@Entity`, `@Dao`, `Flow` из DAO, миграции, DataStore vs SharedPreferences.
- **L8 Networking:** Retrofit, JSON-парсинг, обработка ошибок, корутины для сети.
- **L9 Clean Architecture/DI:** слои, repository, use case, зачем DI, `@Inject/@Module/@Provides/@Binds`.
- **L10 Flow/Coroutines:** `Dispatchers`, `viewModelScope`, `flowOn`, `stateIn`, `catch`, cold vs hot flow.
- **L11 Device features:** runtime permissions, `shouldShowRequestPermissionRationale`.
- **L12 Firebase:** Auth, Firestore, security rules.
- **L13:** (сверься с конспектом курса — тема в присланной рубрике не раскрыта).

---

## 13. План работ (Must → Should → Nice)

Срок не задан; ниже порядок и ориентир по длительности. Если времени мало, режем снизу вверх, но **не** трогаем Must.

| Этап | Что | Закрывает | ~Время |
|---|---|---|---|
| 1 | Проект, Hilt, тема M3 (цвета, шрифты, `Spacing`), пакеты, `MainActivity` + `AppNavHost` | AR-1, AR-7, AR-9, UI-3 | 30 мин |
| 2 | `domain`: модели, интерфейсы, `ComputeWindowsUseCase` + unit-тесты | AR-2, AR-3, AR-4, CQ-1/2 | 40 мин |
| 3 | `data`: Retrofit + DTO + мапперы, Room, DataStore, `*RepositoryImpl` | FN-4, FN-6, FN-7, FN-8, AR-8 | 50 мин |
| 4 | Today + `WindowStrip` + слайдер, состояния Loading/Empty/Error | FN-5, FN-9, FN-11, UI-2 | 50 мин |
| 5 | Auth + `RootViewModel` + Firestore sync + rules | FN-13, FN-14 | 40 мин |
| 6 | Places, PlaceDetail, PlaceEdit (CRUD, валидация, аргументы) | FN-2, FN-3, UI-8 | 50 мин |
| 7 | Confirm-диалоги, `BackHandler`, Snackbar | Правило 2 препода | 25 мин |
| 8 | Разрешения, воркер, `AirAlertService` | FN-12, AR-10 | 40 мин |
| 9 | Compare, Settings | — | 30 мин |
| 10 | Dark, landscape, a11y, анимации | UI-5…UI-9 | 40 мин |
| 11 | Тест на друге → правки | Правило 4 | 30 мин |
| 12 | Lint, grep-проверки, README, APK в Release, видео, скриншоты | CQ-4, DD-* | 60 мин |
| 13 | Репетиция защиты (разделы 12.1–12.2 вслух) | Часть B | 30 мин |

Итого ~8 часов чистой работы. Если у тебя меньше — вырезай в таком порядке: Compare → анимации (UI-9) → landscape-раскладка в две колонки → FCM-тест. Но `AirAlertService` в манифесте оставь (он нужен AR-10 и пишется за 10 минут).

---

## 14. Тесты (поддерживают CQ и защиту)

- `ComputeWindowsUseCaseTest`: всё чисто → одно окно на 24 часа; всё грязно → окон нет, `cleanestHour` верный; чередование → границы; `null` разрывает окно; пропущенный час разрывает окно; значение ровно на лимите считается открытым; «сейчас» внутри окна.
- `ValidatePlaceUseCaseTest`: пустое имя, запятая в числе, выход за диапазон.
- `PlacesViewModelTest` (turbine + `StandardTestDispatcher`): Loading → Data; пустой список → Empty; исключение из потока → Error; `AskDelete` → в состоянии `placeToDelete`; `ConfirmDelete` → вызов `DeletePlaceUseCase`.
- `AirRepositoryImplTest` (mockk): свежий кэш → сеть не вызывается; `IOException` → `AppError.NoNetwork`.
- Compose UI-тест: нажатие «Выйти» показывает диалог; «Остаться» его закрывает и не вызывает `SignOut`.

Время в логике — всегда через внедряемый `Clock` (`Clock.fixed` в тестах).

---

## 15. Итоговый чек-лист (копия чек-листа преподавателя + наше)

**Architecture (8)**
- [ ] AR-1 пакеты `presentation/ domain/ data/ di/`
- [ ] AR-2 grep по `domain/` пуст
- [ ] AR-3 интерфейсы в `domain`, реализации в `data`
- [ ] AR-5 `StateFlow<UiState>` наружу, `MutableStateFlow` приватный
- [ ] AR-6 ни один composable не обращается к repo/DAO/API/Firebase
- [ ] AR-7 всё из Hilt, нет ручных `new` в UI
- [ ] AR-9 `MainActivity` — только NavHost
- [ ] Should: AR-4 use cases · AR-8 мапперы · AR-10 Service в манифесте

**Functionality (11)**
- [ ] FN-1 чистая установка APK, основной путь без краша
- [ ] FN-2 CRUD · FN-3 7 экранов + аргумент · FN-4 Retrofit
- [ ] FN-5 Loading/Empty/Error+Retry на всех data-экранах (проверено авиарежимом)
- [ ] FN-6 Room + `Flow` · FN-7 DataStore (смена темы переживает перезапуск)
- [ ] FN-9 поворот не теряет данные и ввод формы
- [ ] FN-10 нет `GlobalScope`/`runBlocking` · FN-11 `stateIn` + `catch`
- [ ] FN-12 Deny → объяснение, Allow → работает
- [ ] FN-13 сессия после убийства процесса · FN-14 rules проверены в Playground
- [ ] Should: FN-8 кэш оффлайн

**UI/UX (7)**
- [ ] UI-1 Compose · UI-2 Lazy + `key` + Scaffold/TopAppBar · UI-3 своя тема, шрифты из `typography`
- [ ] UI-10 hoisting · Should: UI-4 дизайн-система · UI-5 тёмная · UI-6 landscape · UI-7 a11y · UI-8 polish
- [ ] Nice: UI-9 анимации

**Code quality (2)**
- [ ] CQ-1 идиоматичный Kotlin · CQ-2 ноль `!!`
- [ ] Should: CQ-3 имена/SOLID · CQ-4 lint чист, строки в `strings.xml`, нет мёртвого кода

**Docs & delivery (2)**
- [ ] DD-1 коммиты · DD-2 README · DD-3 диаграмма · DD-6 APK в Release
- [ ] Should: DD-4 скриншоты · DD-5 видео · DD-7 таблица навыков

**Правила преподавателя**
- [ ] «Выйти» не выходит сразу (диалог)
- [ ] Удаление места требует подтверждения
- [ ] Уход с формы с правками требует подтверждения
- [ ] Каждая кнопка имеет цель (таблица 9.2), лишних нет
- [ ] Тест на друге проведён, правки внесены
- [ ] Могу проследить тап через все слои (12.1) и объяснить «почему» (12.2)

**Questions (10)**
- [ ] Два маршрута проговорены вслух
- [ ] Лекции 1–13 повторены по списку 12.3
