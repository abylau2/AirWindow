# AirWindow

**Когда сегодня в Алматы можно открыть окно.**

В зимний смог приложения качества воздуха показывают одну цифру «прямо сейчас», но не отвечают на вопрос, *когда* лучше проветрить квартиру. **AirWindow** берёт почасовой прогноз Open-Meteo, находит непрерывные интервалы ниже вашего личного порога PM2.5 / US AQI и показывает готовые «окна проветривания» для каждого сохранённого места (дом, офис, школа, Медеу).

## Основные возможности

- **24-часовая лента `DayRibbon`**: 24 столбика PM2.5 / AQI, перетаскиваемый порог-лимит, окна проветривания (открыто — цвет, закрыто — со штриховкой для доступности), отметка «сейчас», тап по часу.
- **Живой ползунок лимита PM2.5 / US AQI**: мгновенный пересчёт окон с анимацией и сохранением в DataStore (с debounce 300 мс).
- **Полный CRUD по местам**: создание, просмотр деталей, редактирование и удаление (пресеты районов Алматы, геолокация, **выбор точки на карте OpenStreetMap** и **вставка ссылки из 2ГИС / Google / Яндекс Карт**).
- **Сравнение точек (например, Центр vs Медеу)**: наглядно показывает разницу в часах чистого воздуха между городом и горами.
- **Оффлайн-кэш в Room**: прогноз кэшируется на 30 минут; без сети отображаются последние данные с баннером «Нет сети. Данные от HH:mm».
- **Уведомления и FCM**: `AirCheckWorker` (WorkManager, каждые 6 ч, с учётом тихих часов) и `AirAlertService` (`FirebaseMessagingService`). Запрос `POST_NOTIFICATIONS` с экраном-объяснением и fallback-кнопкой «Открыть настройки».
- **Безопасный UX**: подтверждения для всех необратимых действий (выход из аккаунта, удаление места, уход с несохранённой формы).
- **Светлая и тёмная темы**, адаптация под landscape (`Today` и `Compare` в 2 колонки), русский интерфейс (`strings.xml`).

## Дизайн «Вид из окна»

Полное описание — в [DESIGN.md](./DESIGN.md). Кратко:

- **Палитра «Небо и смог»**: `primary` `#2F6FDB` (небо, чистый воздух), `tertiary` смог `#8C6B45`; красный используется только для удаления и ошибок.
- **Шрифт Onest** (SIL OFL 1.1), лицензия — [`licenses/Onest-OFL.txt`](./licenses/Onest-OFL.txt), файлы в `res/font/`.
- **Живая сцена `WindowScene`**: горы, город, смог-инверсия над городом; форточка открывается в «чистые» часы (состояние считает `SkyModel`).
- **`DayRibbon`** — лента из 24 столбиков с перетаскиваемым порогом; **`CompareStrip`** — сравнение двух точек; **`HourTimeline`** — почасовая шкала на экране места.
- **Плавающая стеклянная навигация** `FloatingNavBar`: Вид / Окна / Сравнить / Настройки.
- **Тёмная тема** (ночное небо, тёплый смог) и **альбомная раскладка** (Today и Compare в 2 колонки).

## Скриншоты

| | |
|---|---|
| ![Вход](docs/screenshots/01_auth.png) 01 — вход | ![Вид](docs/screenshots/02_today.png) 02 — «Вид»: можно проветривать весь день |
| ![Окна](docs/screenshots/03_places.png) 03 — «Окна» (места) | ![Детали](docs/screenshots/04_detail.png) 04 — детали места, выбран час 14:00 |
| ![Сравнить](docs/screenshots/05_compare.png) 05 — «Сравнить» | ![Тёмная тема](docs/screenshots/06_dark.png) 06 — тёмная тема |
| ![Карта](docs/screenshots/07_map.png) 07 — выбор точки на карте (OpenStreetMap) | ![Ссылка](docs/screenshots/08_edit_link.png) 08 — вставка ссылки 2ГИС / Google / Яндекс |

## Демо-видео

Демо основного сценария (2:35), смотреть в браузере: https://drive.google.com/file/d/18y_woXoOiUyEk4-nSup2XyQQ4gWlAhqe/view?usp=share_link

Тот же файл в релизе GitHub (скачать): https://github.com/abylau2/AirWindow/releases/download/v1.0/airwindow-demo.mov

Все файлы релиза (видео и APK): https://github.com/abylau2/AirWindow/releases/tag/v1.0

## Скачать APK

Debug APK: https://github.com/abylau2/AirWindow/releases/download/v1.0/AirWindow-debug.apk

Сборка локально:

```bash
./gradlew assembleDebug
```

Результат: `app/build/outputs/apk/debug/app-debug.apk`. Требуется Android 8.0+ (**minSdk 26**).

## Архитектура

```text
 presentation ──▶ domain ◀── data
      │             ▲          │
      └───────┬─────┘          │
              ▼                ▼
             di  (собирает граф Hilt)

presentation → domain : ViewModel вызывает UseCase
data         → domain : Impl реализует интерфейс репозитория
domain       → ничего : чистый Kotlin (+ java.time, coroutines-core)
```

### Одно нажатие через все слои: «Сохранить» новое место

1. `PlaceEditScreen` по нажатию «Сохранить» отправляет событие `PlaceEditEvent.Save` в `PlaceEditViewModel.onEvent()` (UDF: экран не знает про данные).
2. `PlaceEditViewModel.save()` проверяет форму через `ValidatePlaceUseCase` (пустое имя, длина, широта/долгота). Ошибки уходят в `PlaceEditUiState` и показываются под полями.
3. Если всё верно, ViewModel собирает доменную модель `Place` и в `viewModelScope` вызывает `AddPlaceUseCase` (или `UpdatePlaceUseCase` при редактировании).
4. Use case обращается к интерфейсу `PlaceRepository` из `domain/repository/`, а Hilt подставляет реализацию `PlaceRepositoryImpl` из `data/`.
5. `PlaceRepositoryImpl.upsert()` на `Dispatchers.IO` пишет `PlaceEntity` в Room (`PlaceDao.upsert`) и, если пользователь вошёл, документ в Firestore `users/{uid}/places/{id}` через `PlaceRemoteSource`.
6. `PlaceDao.observeAll()` — это `Flow`: Room сам выдаёт новый список. `PlacesViewModel` получает его через `ObservePlacesUseCase`, превращает в `StateFlow<PlacesUiState>` (`stateIn` + `catch`), и сетка «Окна» перерисовывается с новой плиткой.

### Офлайн-кэш прогноза

Экраны читают прогноз только из Room (`ObserveForecastUseCase` → `HourDao.observeByPlace`). `RefreshForecastUseCase` обновляет его: `AirRepositoryImpl.refreshForecast()` на `Dispatchers.IO` берёт свежие данные из Room, если им меньше 30 минут, иначе запрашивает Open-Meteo через Retrofit и заменяет часы места в Room. Без сети на экране остаются последние данные с баннером «нет сети / данные устарели»; если кэша нет совсем — Error + «Повторить».

### Дерево пакетов (`app/src/main/java/kz/airwindow/`)

```text
kz.airwindow
├─ AirWindowApp.kt                    // @HiltAndroidApp, канал уведомлений, WorkManager
├─ di/
│  ├─ NetworkModule.kt                // OkHttp, Retrofit, AirQualityApi, Json
│  ├─ DatabaseModule.kt               // Room AirDatabase, PlaceDao, HourDao
│  ├─ FirebaseModule.kt               // FirebaseHolder
│  ├─ RepositoryModule.kt             // @Binds интерфейсов → реализации
│  ├─ DispatcherModule.kt             // @IoDispatcher, @DefaultDispatcher
│  └─ PlatformModule.kt               // DataStore, Clock
├─ domain/                            // чистый Kotlin
│  ├─ model/                          // Place, HourPoint, VentWindow, WindowsResult, Metric, UserSettings, AuthState, AppError
│  ├─ repository/                     // AirRepository, PlaceRepository, AuthRepository, SettingsRepository, LocationProvider, Notifier
│  └─ usecase/
│     ├─ air/                         // ComputeWindowsUseCase, ObserveForecastUseCase, RefreshForecastUseCase, CompareRegionsUseCase
│     ├─ place/                       // ObservePlacesUseCase, GetPlaceUseCase, AddPlaceUseCase, UpdatePlaceUseCase, DeletePlaceUseCase, ValidatePlaceUseCase
│     ├─ auth/                        // ObserveAuthUseCase, SignInUseCase, SignUpUseCase, SignOutUseCase
│     └─ settings/                    // ObserveSettingsUseCase, SetLimitUseCase, SetMetricUseCase, SetThemeUseCase, SetQuietHoursUseCase, SetSelectedPlaceUseCase
├─ data/
│  ├─ remote/                         // AirQualityApi, dto/AirQualityDto, firestore/{FirebaseHolder,PlaceDoc,PlaceRemoteSource}
│  ├─ local/                          // AirDatabase, dao/{PlaceDao,HourDao}, entity/{PlaceEntity,HourEntity}, prefs/SettingsDataStore
│  ├─ mapper/                         // PlaceMappers, HourMappers
│  ├─ repository/                     // AirRepositoryImpl, PlaceRepositoryImpl, AuthRepositoryImpl, SettingsRepositoryImpl
│  ├─ platform/                       // FusedLocationProvider, AndroidNotifier
│  ├─ work/                           // AirCheckWorker (@HiltWorker)
│  └─ push/                           // AirAlertService (FirebaseMessagingService)
└─ presentation/
   ├─ MainActivity.kt                 // Single-Activity, только тема + AppNavHost
   ├─ navigation/                     // AppNavHost, Routes
   ├─ theme/                          // Color, Type, Shape, Spacing, Theme
   ├─ components/                     // StateViews, UiText
   │  └─ scene/                       // SkyModel, WindowScene, DayRibbon (+CompareStrip), HourTimeline, AirDecor (FloatingNavBar), AirTextField
   ├─ root/                           // RootViewModel
   ├─ auth/                           // AuthScreen, AuthViewModel, AuthUiState
   ├─ today/                          // TodayScreen, TodayViewModel, TodayUiState
   ├─ places/                         // PlacesScreen, PlacesViewModel, PlacesUiState
   ├─ placedetail/                    // PlaceDetailScreen, PlaceDetailViewModel, PlaceDetailUiState
   ├─ placeedit/                      // PlaceEditScreen, PlaceEditViewModel, PlaceEditUiState
   ├─ compare/                        // CompareScreen, CompareViewModel, CompareUiState
   └─ settings/                       // SettingsScreen, SettingsViewModel, SettingsUiState
```

## Настройка и сборка

1. Создайте проект в **Firebase Console** и добавьте Android-приложение с package name **`kz.airwindow`**.
2. Скачайте `google-services.json` и положите его в **`app/google-services.json`**.
3. Включите **Authentication → Sign-in method → Email/Password**.
4. Создайте **Cloud Firestore** и опубликуйте правила безопасности из [`firestore.rules`](./firestore.rules) (owner-only доступ под `users/{uid}`, валидация полей места, без test mode).
5. **Ключ API для Open-Meteo не нужен** — используется публичный эндпоинт `https://air-quality-api.open-meteo.com/v1/air-quality`.
6. Сборка и проверки:
   ```bash
   ./gradlew testDebugUnitTest lint assembleDebug
   ```
   Готовый APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Firebase

- `app/google-services.json` **не хранится в git** (указан в `.gitignore`) — каждый разработчик скачивает свой из Firebase Console.
- Правила Firestore — [`firestore.rules`](./firestore.rules): owner-only доступ `users/{uid}/...` (читать и писать может только владелец `uid`). Деплой:
  ```bash
  firebase deploy --only firestore:rules
  ```

## Библиотеки

- Jetpack Compose + Material 3 (BOM `2024.12.01`)
- Navigation Compose (`2.8.5`)
- Lifecycle Runtime/ViewModel Compose (`2.8.7`)
- Hilt (`2.52`) + Hilt Navigation Compose / Hilt Work (`1.2.0`) + KSP (`2.0.21-1.0.27`)
- Room (`2.6.1`)
- DataStore Preferences (`1.1.1`)
- WorkManager (`2.10.0`)
- Retrofit (`2.11.0`) + OkHttp (`4.12.0`) + kotlinx.serialization (`1.7.3`)
- Kotlin Coroutines (`1.8.1`)
- Firebase BOM (`33.7.0`): Auth, Firestore, Cloud Messaging
- Play Services Location (`21.3.0`)
- osmdroid (`6.1.20`) — карта выбора точки на тайлах OpenStreetMap (без API-ключа)
- Core Library Desugaring (`2.1.4`) для `java.time` на API 26+
- Unit tests: JUnit 4, Coroutines Test, Turbine, MockK

## Таблица навыков (рубрика курса → файл)

| ID | Требование | Файл |
|---|---|---|
| FN-1 | Debug APK ставится на чистый эмулятор, основной сценарий работает | [Release v1.0](https://github.com/abylau2/AirWindow/releases/tag/v1.0) → `AirWindow-debug.apk` |
| AR-1 | Пакеты `presentation/`, `domain/`, `data/`, `di/` | `app/src/main/java/kz/airwindow/` |
| AR-2 | Чистый `domain/` без Android/Room/Retrofit/Firebase | `domain/**` |
| AR-3 | Интерфейсы в `domain/`, реализации в `data/` | `domain/repository/Repositories.kt`, `data/repository/*Impl.kt` |
| AR-4 | UseCases в `domain/usecase/` | `domain/usecase/**` |
| AR-5 | Один `StateFlow<UiState>` на экран, приватный `MutableStateFlow` | `presentation/*/*ViewModel.kt` |
| AR-6 | UDF: UI не обращается к `data/`/DAO/API/Firebase | `presentation/**/*Screen.kt` |
| AR-7 | DI через Hilt модули и `@HiltAndroidApp` | `di/*.kt`, `AirWindowApp.kt` |
| AR-8 | Мапперы DTO/Entity/Doc ↔ Domain | `data/mapper/PlaceMappers.kt`, `data/mapper/HourMappers.kt` |
| AR-9 | Single-Activity (только тема + `NavHost`) | `presentation/MainActivity.kt` |
| AR-10 | Зарегистрированный `Service` | `data/push/AirAlertService.kt`, `AndroidManifest.xml` |
| FN-2 | Полный CRUD по местам | `presentation/places/`, `placedetail/`, `placeedit/` |
| FN-3 | 7 экранов + 4 вкладки (Вид / Окна / Сравнить / Настройки) + аргументы `place/{placeId}`, `placeEdit?placeId={id}` | `presentation/navigation/AppNavHost.kt`, `Routes.kt` |
| FN-4 | REST API (Retrofit + kotlinx.serialization) | `data/remote/AirQualityApi.kt`, `dto/AirQualityDto.kt` |
| FN-5 | Loading / Empty / Error + Retry на data-экранах | `TodayScreen.kt`, `PlacesScreen.kt`, `PlaceDetailScreen.kt`, `CompareScreen.kt` |
| FN-6 | Room (`Entity`, `DAO` с `Flow`, `Database`) | `data/local/AirDatabase.kt`, `dao/Daos.kt`, `entity/Entities.kt` |
| FN-7 | DataStore для настроек (тема, лимит, метрика, тихие часы) | `data/local/prefs/SettingsDataStore.kt` |
| FN-8 | Оффлайн-кэш прогноза в Room | `data/repository/AirRepositoryImpl.kt` |
| FN-9 | Переживание поворота (ViewModel + `rememberSaveable`) | `AuthScreen.kt`, `TodayScreen.kt`, `PlaceDetailScreen.kt` |
| FN-10 | Корутины в `viewModelScope`, DI-диспетчеры, без `GlobalScope`/`runBlocking` | `di/DispatcherModule.kt`, `*ViewModel.kt` |
| FN-11 | Flow → `StateFlow` (`stateIn` + `WhileSubscribed(5_000)` + `catch`) | `TodayViewModel.kt`, `PlacesViewModel.kt`, `SettingsViewModel.kt` |
| FN-12 | Runtime permissions (`POST_NOTIFICATIONS`, `ACCESS_COARSE_LOCATION`) с объяснением и fallback | `PlaceDetailScreen.kt`, `PlaceEditScreen.kt` |
| FN-13 | Firebase Auth (вход, регистрация, выход, сессия) | `data/repository/AuthRepositoryImpl.kt`, `presentation/auth/` |
| FN-14 | Firestore `users/{uid}/places/{id}` + owner-only rules | `data/remote/firestore/PlaceRemoteSource.kt`, `firestore.rules` |
| UI-1..UI-10 | Compose, `LazyColumn(key)`, своя M3 тема, светлая/тёмная, landscape, a11y, анимации, hoisting | `presentation/theme/`, `presentation/components/scene/` (`WindowScene.kt`, `DayRibbon.kt`, `AirDecor.kt`), `TodayScreen.kt`, `CompareScreen.kt` |
| CQ-1..CQ-4 | `data class`/`sealed interface`, 0 `!!`, SOLID, строки в `strings.xml` | Весь проект, `res/values/strings.xml` |

## Тесты

```bash
./gradlew testDebugUnitTest   # unit-тесты
./gradlew lint                # 0 ошибок
```

| Тест | Что проверяет |
|---|---|
| `domain/ComputeWindowsUseCaseTest.kt` (7 тестов) | поиск «чистых окон» по часам и порогу |
| `domain/ValidatePlaceUseCaseTest.kt` | валидация имени и координат места |
| `domain/AirRepositoryImplTest.kt` | свежий кэш Room не идёт в сеть; `IOException` → ошибка «нет сети» |
| `presentation/PlacesViewModelTest.kt` | состояния Empty / Data / Error и подтверждение удаления места |

## Источник данных

- Прогноз качества воздуха: [Open-Meteo Air Quality API](https://open-meteo.com/en/docs/air-quality-api) (CC BY 4.0, ключ не требуется).
