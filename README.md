# AirWindow

**Когда сегодня в Алматы можно открыть окно.**

В зимний смог приложения качества воздуха показывают одну цифру «прямо сейчас», но не отвечают на вопрос, *когда* лучше проветрить квартиру. **AirWindow** берёт почасовой прогноз Open-Meteo, находит непрерывные интервалы ниже вашего личного порога PM2.5 / US AQI и показывает готовые «окна проветривания» для каждого сохранённого места (дом, офис, школа, Медеу).

## Основные возможности

- **24-часовая лента окон проветривания (`WindowStrip`)**: вертикальные створки (открыто — зелёным, закрыто — со штриховкой для доступности), линия лимита, отметка «сейчас», тап по любому часу.
- **Живой ползунок лимита PM2.5 / US AQI**: мгновенный пересчёт окон с анимацией и сохранением в DataStore (с debounce 300 мс).
- **Полный CRUD по местам**: создание, просмотр деталей, редактирование и удаление (с пресетами районов Алматы и геолокацией).
- **Сравнение точек (например, Центр vs Медеу)**: наглядно показывает разницу в часах чистого воздуха между городом и горами.
- **Оффлайн-кэш в Room**: прогноз кэшируется на 30 минут; без сети отображаются последние данные с баннером «Нет сети. Данные от HH:mm».
- **Уведомления и FCM**: `AirCheckWorker` (WorkManager, каждые 6 ч, с учётом тихих часов) и `AirAlertService` (`FirebaseMessagingService`). Запрос `POST_NOTIFICATIONS` с экраном-объяснением и fallback-кнопкой «Открыть настройки».
- **Безопасный UX**: подтверждения для всех необратимых действий (выход из аккаунта, удаление места, уход с несохранённой формы).
- **Светлая и тёмная темы**, адаптация под landscape (`Today` и `Compare` в 2 колонки), русский интерфейс (`strings.xml`).

## Скриншоты

> Добавьте 4–6 скриншотов в папку `docs/screenshots/` (включая тёмную тему) и раскомментируйте ссылки:
> - Today (светлая тема)
> - Today (тёмная тема)
> - Places (список мест)
> - PlaceEdit (валидация и пресеты Алматы)
> - Compare (Центр vs Медеу)
> - Диалог подтверждения выхода

## Демо-видео

> Добавьте ссылку на 2-минутное демо-видео (вход → лента и ползунок → добавление места → уведомление → сравнение → выход с диалогом).

## Скачать APK

> После создания релиза: `Releases → AirWindow 1.0 → app-debug.apk`.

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
   ├─ components/                     // WindowStrip, NextWindowCard, LimitSlider, PlaceRow, AirBottomBar, StateViews, UiText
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
- Core Library Desugaring (`2.1.4`) для `java.time` на API 24+
- Unit tests: JUnit 4, Coroutines Test, Turbine, MockK

## Таблица навыков (рубрика курса → файл)

| ID | Требование | Файл |
|---|---|---|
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
| FN-3 | 7 экранов + аргументы `place/{placeId}`, `placeEdit?placeId={id}` | `presentation/navigation/AppNavHost.kt`, `Routes.kt` |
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
| UI-1..UI-10 | Compose, `LazyColumn(key)`, своя M3 тема, светлая/тёмная, landscape, a11y, анимации, hoisting | `presentation/theme/`, `presentation/components/WindowStrip.kt`, `TodayScreen.kt`, `CompareScreen.kt` |
| CQ-1..CQ-4 | `data class`/`sealed interface`, 0 `!!`, SOLID, строки в `strings.xml` | Весь проект, `res/values/strings.xml` |

## Источник данных

- Прогноз качества воздуха: [Open-Meteo Air Quality API](https://open-meteo.com/en/docs/air-quality-api) (CC BY 4.0, ключ не требуется).
