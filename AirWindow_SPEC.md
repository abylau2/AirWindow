# AirWindow — полное руководство от А до Я

> Android-приложение: **«когда сегодня можно открыть окно»**.
> Показывает почасовой прогноз PM2.5 / US AQI для точек Алматы, превращает его в «окна проветривания» и предупреждает, когда окно открывается.
> Без ИИ-функций, без чат-ботов, без «умных советов от нейросети». Только данные, правила и честный расчёт.

Данные на 19.12.2026 (замер перед стартом, перепроверить перед демо — воздух меняется):

| Точка | us_aqi | pm2_5, µg/m³ |
|---|---|---|
| Центр (43.24, 76.89) | 81–104 | 13.5–64.0 |
| Медеу (43.157, 77.058) | 49–55 | 2.3–20.1 |

---

## 0. Оглавление

1. Идея и принципы
2. Что видит пользователь (экраны и сценарии)
3. Дизайн-система (цвет, шрифт, сетка, компоненты, анимации)
4. Стек и структура проекта
5. Подготовка: Firebase, Gradle, манифест
6. Данные: API, модели, Room, DataStore, Firestore
7. Алгоритм «окон проветривания» (сердце приложения)
8. Слои: Repository → UseCase → ViewModel → UI
9. Экраны подробно
10. Уведомления, WorkManager, FirebaseMessagingService
11. Разрешения
12. Confirm-диалоги
13. Ошибки, оффлайн, пустые состояния
14. Безопасность и Firestore rules
15. Тесты
16. План на 3 часа (по минутам)
17. Сценарий демо на проекторе (3 минуты)
18. Чек-лист сдачи
19. Что НЕ делать

---

## 1. Идея и принципы

**Проблема.** В Алматы зимой в центре PM2.5 скачет от 13 до 64 µg/m³ за день. Человек не знает, *когда* проветривать. Обычные приложения показывают одну цифру «сейчас» и цветной круг. Это бесполезно: решение нужно на целый день вперёд.

**Решение.** Приложение берёт почасовой прогноз и по порогу пользователя (например, 15 µg/m³) режет сутки на «окна»: зелёные интервалы, когда можно открыть форточку. Двигаешь ползунок лимита — окна перестраиваются мгновенно.

**Принципы:**

1. **Один главный ответ на экране:** «Ближайшее окно: 03:00–07:00». Всё остальное вторично.
2. **Живые данные без моков.** Любая цифра на экране пришла из Open-Meteo или из кэша с пометкой «обновлено 14:05».
3. **Пользователь управляет порогом.** Приложение не решает за него, что «чисто».
4. **Честность.** Нет данных → так и пишем. Не рисуем «примерно».
5. **Без ИИ.** Ни слова про «умный», ни градиентов-фиолетовых-в-розовый, ни эмодзи вместо иконок, ни генерируемых советов. Рекомендации — только строгие правила из раздела 7.

**Единицы и метрика по умолчанию:** PM2.5 (µg/m³). US AQI — переключатель в настройках. Причина: у PM2.5 в центре разброс за день ~4.7× (13.5→64.0), у US AQI всего 81→104, на PM2.5 ползунок виден глазу.

---

## 2. Что видит пользователь

### 2.1 Карта экранов

```
Splash (системный)
  └─ Auth (вход / регистрация)
       └─ Main (Bottom Navigation, 3 вкладки)
            ├─ Сегодня        — окна на ближайшие 24 ч по выбранной точке
            ├─ Места          — список точек, сравнение
            │    ├─ Место: создание / редактирование
            │    └─ Сравнение «Центр vs Медеу»
            └─ Настройки      — лимит, метрика, тихие часы, тема, аккаунт
```

### 2.2 Главные сценарии

| № | Сценарий | Результат |
|---|---|---|
| S1 | Регистрация по email/паролю | Попадаем на «Сегодня», создаётся точка «Центр» из пресета |
| S2 | Открыл «Сегодня» | Видна лента 24 ч, подсвечено ближайшее окно, текущее значение |
| S3 | Двигаю ползунок лимита | Окна перестраиваются на глазах, значение лимита сохраняется |
| S4 | Добавляю точку из пресета / по координатам / «моё местоположение» | Точка в Room + Firestore |
| S5 | Сравниваю Центр и Медеу | Две ленты друг под другом, разница в числе «зелёных часов» |
| S6 | Включаю уведомление для точки | WorkManager начинает проверять, приходит пуш «Окно откроется в 03:00» |
| S7 | Нет интернета | Показан кэш + плашка «Нет сети. Данные от 14:05» |
| S8 | Выход из аккаунта | Confirm-диалог → Auth |

### 2.3 Тексты (русский, короткие, без воды)

- Заголовок главной карточки: `Ближайшее окно` / `Окон сегодня нет`
- Подпись: `03:00–07:00 · 4 ч · PM2.5 до 12`
- Сейчас: `Сейчас 38 µg/m³ — выше вашего лимита 15`
- Нет окон: `При лимите 15 µg/m³ окон на ближайшие 24 часа нет. Самый чистый час — 05:00 (18 µg/m³).`

Язык интерфейса: русский (строки в `strings.xml`, английский — вторым файлом `values-en`, если останется время).

---

## 3. Дизайн-система

### 3.1 Концепция: «Окно» как визуальный мотив

Весь интерфейс построен на одной метафоре: **сутки — это ряд окон в стене**. Каждый час — вертикальная «створка». Зелёная — открыта (чисто), серая со штриховкой — закрыта (грязно). Никаких круглых спидометров и светофоров.

Настроение: спокойный редакционный стиль, как у печатной метеосводки. Много воздуха, крупные цифры, мало декора.

### 3.2 Палитра

Светлая тема («Бумага»):

| Роль | Цвет | HEX |
|---|---|---|
| background | тёплый светло-серый | `#F4F2ED` |
| surface | почти белый | `#FBFAF7` |
| surfaceVariant | | `#E7E4DC` |
| onSurface (текст) | чернильный | `#16191C` |
| onSurfaceMuted | | `#5E645F` |
| outline | | `#CFCBC0` |
| primary (акцент) | глубокий хвойный | `#1F5F4A` |
| open (окно открыто) | свежая зелень | `#3FA66B` |
| open-container | | `#D6EBDD` |
| closed (закрыто) | дымный | `#8C8F8A` |
| bad (сильное превышение) | кирпичный | `#B5482F` |
| warn (около порога) | охра | `#C99A2E` |
| error | | `#B3261E` |

Тёмная тема («Ночь»):

| Роль | HEX |
|---|---|
| background | `#0F1311` |
| surface | `#171C19` |
| surfaceVariant | `#232A26` |
| onSurface | `#E8EAE5` |
| onSurfaceMuted | `#9AA19B` |
| outline | `#38403B` |
| primary | `#6FCB9A` |
| open | `#58C487` |
| closed | `#6B706B` |
| bad | `#E0735A` |
| warn | `#E0B54F` |

**Правила цвета:**
- Не опираемся только на цвет (дальтонизм): закрытые часы имеют **диагональную штриховку**, открытые — сплошную заливку. Плюс подписи числами.
- Градации для значения PM2.5 (подсветка цифры, не фона): ≤ лимит → `open`; лимит…лимит×1.5 → `warn`; > лимит×1.5 → `bad`.
- Никаких градиентов, кроме тонкого перехода в шапке графика (по желанию).

### 3.3 Типографика

- **Manrope** (заголовки, текст) — положить `manrope_*.ttf` в `res/font/`.
- **JetBrains Mono** (числа: µg/m³, часы) — моноширинный, цифры не «прыгают» при анимации.

| Стиль | Шрифт | Размер/вес |
|---|---|---|
| Display (значение «38») | JetBrains Mono | 64sp / Medium |
| Title | Manrope | 22sp / SemiBold |
| Body | Manrope | 16sp / Regular |
| Label | Manrope | 13sp / Medium, +0.4 spacing |
| Number-small | JetBrains Mono | 14sp |

Ставь `fontFeatureSettings = "tnum"` для чисел там, где Manrope.

### 3.4 Сетка и форма

- База 4dp. Отступы экрана 20dp. Между блоками 16–24dp.
- Скругления: карточки 20dp, кнопки 14dp, чипы 10dp. Единый радиус везде — иначе выглядит «собранно из кусков».
- Тени не используем. Разделение — тоном поверхности и тонкой обводкой 1dp (`outline`).
- Минимальная зона касания 48dp.

### 3.5 Фирменный компонент: **WindowStrip** (лента окон)

24 вертикальные створки, ширина = ширина экрана / 24 (минус зазор 2dp).

- Высота створки пропорциональна PM2.5 (чем грязнее — тем выше столбик), но **окраска** — по порогу: ниже лимита `open`, выше — `closed` + штриховка.
- Горизонтальная пунктирная линия — лимит пользователя. Ползунок двигает её, створки перекрашиваются.
- Под лентой — подписи часов каждые 3 часа (`00 03 06 …`), текущий час — вертикальная метка «сейчас».
- Над зелёными сериями — скобка с подписью `03–07`.
- Тап по створке → всплывающая плашка: `05:00 · 18 µg/m³ · US AQI 64`.

Реализация — `Canvas` в Compose (не 24 отдельных composable): быстрее и позволяет рисовать штриховку через `drawLine` с `clipRect`.

```kotlin
@Composable
fun WindowStrip(
    hours: List<HourPoint>,
    limit: Double,
    nowIndex: Int,
    onHourTap: (HourPoint) -> Unit,
    modifier: Modifier = Modifier
) { /* Canvas + pointerInput(detectTapGestures) */ }
```

Анимация: при смене лимита каждая створка плавно меняет цвет (`animateColorAsState`, 220 мс, `FastOutSlowInEasing`). Это и есть «вау» на проекторе.

### 3.6 Остальные компоненты

| Компонент | Описание |
|---|---|
| `NextWindowCard` | Крупная карточка: время окна, длительность, пик PM2.5. Фон `open-container` если окно есть, `surfaceVariant` если нет |
| `LimitSlider` | Слайдер 5–100 µg/m³ шаг 1, над ним крупное значение. Метки-пресеты 10 / 15 / 25 / 35 (чипы под слайдером) |
| `PlaceRow` | Название, район, мини-лента на 24 ч (спарклайн-створки без подписей), индикатор уведомлений |
| `CompareBlock` | Две ленты друг под другом + строка «Медеу: 17 открытых часов, Центр: 6» |
| `StatusBanner` | Тонкая плашка сверху: нет сети / данные устарели / ошибка |
| `ConfirmDialog` | Единый диалог (раздел 12) |
| `EmptyState` | Иконка-контур (Material Symbols Outlined), заголовок, одна кнопка действия |

Иконки: Material Symbols (Outlined, weight 400). Эмодзи в интерфейсе не используем.

### 3.7 Навигация и жесты

- Bottom Navigation: `Сегодня`, `Места`, `Настройки`.
- Переходы: fade-through 200 мс между вкладками, shared-axis по X для вход в «Место».
- Pull-to-refresh на «Сегодня» и «Места».
- Системная кнопка «назад» на несохранённой форме → confirm.

### 3.8 Доступность

- Контраст текста ≥ 4.5:1 (проверить `#5E645F` на `#F4F2ED` — ок).
- `contentDescription` у ленты: «Окна проветривания. Открыто 6 часов. Ближайшее окно с 03 до 07».
- Масштаб шрифта 200% не ломает верстку (никаких фиксированных высот у текста).

---

## 4. Стек и структура проекта

| Что | Выбор | Зачем |
|---|---|---|
| Язык | Kotlin | |
| UI | Jetpack Compose + Material 3 | |
| Архитектура | MVVM + UseCases + Repository, один модуль | Чётко для рубрики, не раздуто |
| DI | Hilt | |
| Сеть | Retrofit + kotlinx.serialization (или Moshi) + OkHttp | |
| Локально | Room (кэш и места), DataStore Preferences (настройки) | |
| Облако | Firebase Auth (Email/Password) + Firestore | |
| Фон | WorkManager | |
| Пуши | `FirebaseMessagingService` (+ локальные уведомления) | |
| Асинхронность | Coroutines + Flow | |
| Навигация | Navigation Compose | |
| minSdk / targetSdk | 26 / 35 | |

Версии берём **актуальные из Android Studio / version catalog** (`libs.versions.toml`); не копируем «с потолка».

### 4.1 Структура пакетов

```
kz.airwindow
├─ AirWindowApp.kt                  // @HiltAndroidApp, канал уведомлений
├─ MainActivity.kt
├─ di/
│   ├─ NetworkModule.kt
│   ├─ DatabaseModule.kt
│   └─ FirebaseModule.kt
├─ data/
│   ├─ remote/
│   │   ├─ AirQualityApi.kt         // Retrofit
│   │   ├─ dto/AirQualityResponse.kt
│   │   └─ firestore/PlaceRemoteSource.kt
│   ├─ local/
│   │   ├─ AirDatabase.kt
│   │   ├─ dao/PlaceDao.kt, HourDao.kt
│   │   ├─ entity/PlaceEntity.kt, HourEntity.kt
│   │   └─ prefs/SettingsStore.kt   // DataStore
│   ├─ mapper/Mappers.kt
│   └─ repository/
│       ├─ AirRepositoryImpl.kt
│       ├─ PlaceRepositoryImpl.kt
│       ├─ AuthRepositoryImpl.kt
│       └─ SettingsRepositoryImpl.kt
├─ domain/
│   ├─ model/ Place, HourPoint, VentWindow, Metric, UserSettings
│   ├─ repository/ (интерфейсы)
│   └─ usecase/
│       ├─ ObserveForecastUseCase.kt
│       ├─ ComputeWindowsUseCase.kt
│       ├─ AddPlaceUseCase.kt, DeletePlaceUseCase.kt, UpdatePlaceUseCase.kt
│       ├─ CompareRegionsUseCase.kt
│       ├─ SignInUseCase.kt, SignUpUseCase.kt, SignOutUseCase.kt
│       └─ ValidatePlaceUseCase.kt
├─ ui/
│   ├─ theme/ Color.kt, Type.kt, Shape.kt, Theme.kt
│   ├─ components/ WindowStrip, NextWindowCard, LimitSlider, PlaceRow, ConfirmDialog, StatusBanner, EmptyState
│   ├─ nav/ NavGraph.kt, Routes.kt
│   ├─ auth/ AuthScreen + AuthViewModel
│   ├─ today/ TodayScreen + TodayViewModel
│   ├─ places/ PlacesScreen, PlaceEditScreen, CompareScreen + ViewModels
│   └─ settings/ SettingsScreen + SettingsViewModel
├─ work/
│   ├─ AirCheckWorker.kt
│   └─ NotificationHelper.kt
├─ push/
│   └─ AirAlertService.kt           // FirebaseMessagingService
└─ util/ TimeUtils.kt, Result.kt
```

Правило слоёв: `ui` знает `domain`; `domain` не знает ни Android, ни Retrofit; `data` реализует интерфейсы `domain`.

---

## 5. Подготовка

### 5.1 Firebase

1. Firebase Console → Add project → Add Android app → package **`kz.airwindow`**.
2. Скачать `google-services.json` → положить в `app/`.
3. Authentication → Sign-in method → включить **Email/Password**.
4. Firestore Database → Create → режим production → регион ближайший (europe-west / eur3).
5. Вставить rules из раздела 14.
6. Cloud Messaging включён по умолчанию.

### 5.2 Gradle (ключевые куски)

`settings.gradle.kts` — стандартный (google(), mavenCentral()).

`app/build.gradle.kts` — плагины: `com.android.application`, `kotlin-android`, `kotlin-compose` (если Kotlin 2.x), `com.google.dagger.hilt.android`, `com.google.devtools.ksp`, `com.google.gms.google-services`, `kotlinx-serialization`.

Зависимости (названия артефактов, версии — в каталоге):
- `androidx.compose:compose-bom`, `material3`, `material-icons-extended` (или Symbols), `activity-compose`, `navigation-compose`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`
- `hilt-android`, `hilt-compiler` (ksp), `androidx.hilt:hilt-navigation-compose`, `androidx.hilt:hilt-work`
- `room-runtime`, `room-ktx`, `room-compiler` (ksp)
- `datastore-preferences`
- `retrofit`, `converter-kotlinx-serialization`, `okhttp`, `logging-interceptor` (только debug)
- `work-runtime-ktx`
- `firebase-bom`, `firebase-auth-ktx`, `firebase-firestore-ktx`, `firebase-messaging-ktx`
- `play-services-location` (для «Моё местоположение»)
- тесты: `junit`, `kotlinx-coroutines-test`, `turbine`, `mockk`, `room-testing`, `compose-ui-test-junit4`

### 5.3 AndroidManifest.xml

```xml
<uses-permission android:name="android.permission.INTERNET"/>
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/>

<application
    android:name=".AirWindowApp"
    android:allowBackup="false"
    android:icon="@mipmap/ic_launcher"
    android:label="@string/app_name"
    android:theme="@style/Theme.AirWindow">

    <activity android:name=".MainActivity" android:exported="true">
        <intent-filter>
            <action android:name="android.intent.action.MAIN"/>
            <category android:name="android.intent.category.LAUNCHER"/>
        </intent-filter>
    </activity>

    <service
        android:name=".push.AirAlertService"
        android:exported="false">
        <intent-filter>
            <action android:name="com.google.firebase.MESSAGING_EVENT"/>
        </intent-filter>
    </service>
</application>
```

`<service>` зарегистрирован буквально (требование рубрики AR-10).

---

## 6. Данные

### 6.1 API: Open-Meteo Air Quality (без ключа)

```
GET https://air-quality-api.open-meteo.com/v1/air-quality
    ?latitude=43.24
    &longitude=76.89
    &hourly=pm2_5,pm10,us_aqi
    &timezone=Asia%2FAlmaty
    &forecast_days=2
    &past_days=0
```

Ответ (упрощённо):

```json
{
  "latitude": 43.24, "longitude": 76.89,
  "timezone": "Asia/Almaty",
  "hourly_units": { "pm2_5": "μg/m³", "us_aqi": "" },
  "hourly": {
    "time":  ["2026-12-19T00:00", "2026-12-19T01:00", "..."],
    "pm2_5": [13.9, 14.2, "..."],
    "pm10":  [20.1, 21.0, "..."],
    "us_aqi":[81, 83, "..."]
  }
}
```

Нюансы:
- Значения могут быть `null` (нет данных) → `Double?` в DTO, такие часы помечаем «нет данных» и **не считаем окном**.
- Время приходит без смещения, в зоне `Asia/Almaty` (мы её запросили). Парсить `LocalDateTime`, зону держать `ZoneId.of("Asia/Almaty")`; для произвольной точки зону берём из ответа.
- Берём 48 часов, показываем ближайшие 24 от «сейчас».

```kotlin
interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun forecast(
        @Query("latitude") lat: Double,
        @Query("longitude") lon: Double,
        @Query("hourly") hourly: String = "pm2_5,pm10,us_aqi",
        @Query("timezone") tz: String = "Asia/Almaty",
        @Query("forecast_days") days: Int = 2
    ): AirQualityResponse
}
```

OkHttp: таймаут 10 с, 1 повтор на IOException. Кэш HTTP не нужен — есть Room.

### 6.2 Доменные модели

```kotlin
data class Place(
    val id: String,            // UUID
    val name: String,          // "Школа"
    val district: String?,     // "Бостандык"
    val lat: Double,
    val lon: Double,
    val notify: Boolean,
    val updatedAt: Long
)

data class HourPoint(
    val time: LocalDateTime,
    val pm25: Double?,
    val pm10: Double?,
    val usAqi: Int?
)

data class VentWindow(
    val start: LocalDateTime,
    val endExclusive: LocalDateTime,
    val avgPm25: Double,
    val maxPm25: Double
) { val hours get() = Duration.between(start, endExclusive).toHours().toInt() }

enum class Metric { PM25, US_AQI }

data class UserSettings(
    val metric: Metric = Metric.PM25,
    val limitPm25: Double = 15.0,
    val limitUsAqi: Int = 50,
    val quietFrom: LocalTime = LocalTime.of(23, 0),
    val quietTo: LocalTime = LocalTime.of(7, 0),
    val windowsOnlyAwake: Boolean = false,   // не предлагать окна в тихие часы
    val theme: ThemeMode = ThemeMode.SYSTEM
)
```

### 6.3 Room

```kotlin
@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey val id: String,
    val name: String, val district: String?,
    val lat: Double, val lon: Double,
    val notify: Boolean, val updatedAt: Long
)

@Entity(
    tableName = "hours",
    primaryKeys = ["placeId", "epochHour"],
    foreignKeys = [ForeignKey(PlaceEntity::class, ["id"], ["placeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("placeId")]
)
data class HourEntity(
    val placeId: String,
    val epochHour: Long,        // время в UTC, часы с эпохи — стабильный ключ
    val pm25: Double?, val pm10: Double?, val usAqi: Int?,
    val fetchedAt: Long
)
```

DAO:
- `PlaceDao`: `observeAll(): Flow<List<PlaceEntity>>`, `upsert`, `delete`, `getById`.
- `HourDao`: `observe(placeId, fromHour): Flow<List<HourEntity>>`, `replaceForPlace(placeId, list)` в `@Transaction` (delete + insert), `lastFetchedAt(placeId)`.

Политика кэша: если `fetchedAt` моложе 30 минут — сеть не дёргаем (кроме pull-to-refresh). Если сети нет — показываем что есть и плашку с временем.

### 6.4 DataStore

Ключи: `metric`, `limit_pm25`, `limit_us_aqi`, `quiet_from`, `quiet_to`, `windows_only_awake`, `theme`, `selected_place_id`, `notif_permission_asked`.
Наружу — `Flow<UserSettings>`. Запись лимита с debounce 300 мс (чтобы ползунок не долбил диск).

### 6.5 Firestore

```
users/{uid}
  └─ places/{placeId}
        name: string
        district: string | null
        lat: number
        lon: number
        notify: boolean
        updatedAt: timestamp
users/{uid}
  └─ (поле) settings: { metric, limitPm25, limitUsAqi, quietFrom, quietTo }
```

Синхронизация:
- Источник правды для UI — Room.
- Создали/изменили/удалили место → пишем в Room сразу, затем в Firestore (`set` / `delete`). Ошибка Firestore не ломает UI: ставим флаг `pendingSync` (по желанию) и повторяем при следующем запуске.
- После входа: подписка на `users/{uid}/places` (snapshot listener) → upsert в Room. Так при входе с другого устройства точки приедут.
- Конфликты: побеждает больший `updatedAt`.

---

## 7. Алгоритм «окон проветривания»

### 7.1 Определения

- Час **открыт**, если значение выбранной метрики не `null` и `≤ limit`.
- **Окно** — максимальная непрерывная серия открытых часов длиной ≥ `minWindowHours` (по умолчанию 1).
- «Сейчас» — текущий час по зоне точки.

### 7.2 Код

```kotlin
class ComputeWindowsUseCase @Inject constructor() {

    operator fun invoke(
        hours: List<HourPoint>,       // отсортированы по времени, шаг 1 час
        metric: Metric,
        limit: Double,
        now: LocalDateTime,
        horizonHours: Int = 24,
        minWindowHours: Int = 1,
        awakeOnly: Boolean = false,
        quiet: ClosedRange<LocalTime>? = null
    ): WindowsResult {
        val from = now.truncatedTo(ChronoUnit.HOURS)
        val to = from.plusHours(horizonHours.toLong())
        val slice = hours.filter { !it.time.isBefore(from) && it.time.isBefore(to) }

        fun value(h: HourPoint): Double? = when (metric) {
            Metric.PM25 -> h.pm25
            Metric.US_AQI -> h.usAqi?.toDouble()
        }
        fun isOpen(h: HourPoint): Boolean {
            val v = value(h) ?: return false
            if (v > limit) return false
            if (awakeOnly && quiet != null && h.time.toLocalTime().inQuiet(quiet)) return false
            return true
        }

        val windows = mutableListOf<VentWindow>()
        var run = mutableListOf<HourPoint>()
        fun flush() {
            if (run.size >= minWindowHours) {
                val vs = run.mapNotNull(::value)
                windows += VentWindow(
                    start = run.first().time,
                    endExclusive = run.last().time.plusHours(1),
                    avgPm25 = vs.average(),
                    maxPm25 = vs.max()
                )
            }
            run = mutableListOf()
        }
        for (h in slice) {
            // разрыв по времени (пропущенный час) тоже закрывает серию
            if (run.isNotEmpty() && run.last().time.plusHours(1) != h.time) flush()
            if (isOpen(h)) run += h else flush()
        }
        flush()

        val next = windows.firstOrNull { it.endExclusive.isAfter(now) }
        val longest = windows.maxWithOrNull(
            compareBy<VentWindow> { it.hours }.thenByDescending { -it.avgPm25 }
        )
        val cleanest = slice
            .filter { value(it) != null }
            .minByOrNull { value(it)!! }

        return WindowsResult(
            windows = windows,
            next = next,
            longest = longest,
            cleanestHour = cleanest,
            openHoursCount = windows.sumOf { it.hours },
            dataGaps = slice.count { value(it) == null }
        )
    }
}
```

`WindowsResult(windows, next, longest, cleanestHour, openHoursCount, dataGaps)`.

### 7.3 Правила текста

- Есть `next`, и текущее время внутри него → «Окно открыто сейчас, до 07:00».
- Есть `next`, начинается позже → «Ближайшее окно 03:00–07:00».
- Нет окон, но есть данные → «Окон нет. Самый чистый час — 05:00 (18 µg/m³)».
- Все часы `null` → «Нет данных по этой точке».

### 7.4 Сравнение регионов

`CompareRegionsUseCase(placeA, placeB)`: считает `WindowsResult` для обеих при одном лимите и возвращает:
- `openHoursA`, `openHoursB`
- разницу в «чистых часах»
- среднее PM2.5 за 24 ч для каждой

Вывод на экране: `Медеу: 17 ч открыто · Центр: 6 ч` — на реальных данных 19.12 разница очевидна.

### 7.5 Единицы лимита

Слайдер в PM2.5: 5–100 шаг 1 (по умолчанию 15). В режиме US AQI: 20–200 шаг 5 (по умолчанию 50). При переключении метрики лимит не конвертируем автоматически — у каждой метрики свой сохранённый лимит.

---

## 8. Слои в коде

### 8.1 Repository

```kotlin
interface AirRepository {
    fun observeHours(place: Place): Flow<List<HourPoint>>
    suspend fun refresh(place: Place, force: Boolean = false): RefreshResult
    fun lastFetchedAt(placeId: String): Flow<Long?>
}

sealed interface RefreshResult {
    data object Fresh : RefreshResult          // сходили в сеть
    data object Cached : RefreshResult         // кэш ещё свежий
    data class Failed(val cause: AppError) : RefreshResult
}
```

`AppError`: `NoNetwork`, `Timeout`, `Server(code)`, `Parse`, `Unknown`.
Сетевые исключения ловим в репозитории и превращаем в `AppError`; во ViewModel не летит ни одного сырого `Exception`.

### 8.2 UseCase-ы

Каждый — один публичный `invoke`. Валидация вынесена отдельно:

```kotlin
class ValidatePlaceUseCase @Inject constructor() {
    operator fun invoke(name: String, lat: String, lon: String): PlaceValidation {
        val n = name.trim()
        val la = lat.replace(',', '.').toDoubleOrNull()
        val lo = lon.replace(',', '.').toDoubleOrNull()
        return PlaceValidation(
            nameError = when {
                n.isEmpty() -> "Введите название"
                n.length > 40 -> "Не длиннее 40 символов"
                else -> null
            },
            latError = if (la == null || la !in -90.0..90.0) "Широта от -90 до 90" else null,
            lonError = if (lo == null || lo !in -180.0..180.0) "Долгота от -180 до 180" else null
        )
    }
}
```

### 8.3 ViewModel

Единый паттерн: `UiState` (data class) + `StateFlow` + одноразовые события через `Channel`/`SharedFlow`.

```kotlin
@HiltViewModel
class TodayViewModel @Inject constructor(
    observeForecast: ObserveForecastUseCase,
    private val computeWindows: ComputeWindowsUseCase,
    private val settings: SettingsRepository,
    private val places: PlaceRepository,
    private val air: AirRepository,
    private val clock: Clock
) : ViewModel() {

    val state: StateFlow<TodayUiState> = combine(
        places.observeSelected(),
        settings.observe()
    ) { place, s -> place to s }
        .flatMapLatest { (place, s) ->
            if (place == null) flowOf(TodayUiState.NoPlace)
            else observeForecast(place).map { hours ->
                val limit = if (s.metric == Metric.PM25) s.limitPm25 else s.limitUsAqi.toDouble()
                val r = computeWindows(hours, s.metric, limit, LocalDateTime.now(clock))
                TodayUiState.Content(place, hours, r, limit, s.metric, lastFetched = ...)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState.Loading)

    fun onLimitChange(v: Double) = viewModelScope.launch { settings.setLimit(v) }
    fun onRefresh() = viewModelScope.launch { /* air.refresh(force = true) */ }
}
```

Важно: **ползунок меняет локальный `sliderValue` мгновенно** (для плавности), а в DataStore пишется с debounce. Пересчёт окон — от локального значения, чтобы лента реагировала в реальном времени.

### 8.4 UI-правила

- `collectAsStateWithLifecycle()` везде.
- Экраны stateless: `TodayScreen(state, onEvent)`; ViewModel подключается в обёртке `TodayRoute`.
- `remember` / `derivedStateOf` для того, что не должно пересчитываться при каждой рекомпозиции.
- `Modifier`-параметр первым необязательным в каждом composable.
- `rememberSaveable` для текста форм (переживает поворот).

---

## 9. Экраны подробно

### 9.1 Auth

Состав: логотип-«окно» (простая векторная фигура 2×2 створки), заголовок, два поля, кнопка, переключатель «Вход / Регистрация».

- Email: валидация `Patterns.EMAIL_ADDRESS`.
- Пароль: ≥ 6 символов (ограничение Firebase), кнопка «показать».
- Ошибки Firebase переводим в человеческие: `ERROR_INVALID_CREDENTIAL` → «Неверная почта или пароль», `ERROR_EMAIL_ALREADY_IN_USE` → «Эта почта уже зарегистрирована», `network` → «Нет сети».
- Кнопка блокируется на время запроса, внутри — индикатор.
- «Забыли пароль?» → `sendPasswordResetEmail` (бонус).
- Автовход: если `currentUser != null` — сразу на Main.

### 9.2 Сегодня

Сверху вниз:

1. **Шапка:** название точки (тап → выпадающий список точек), дата `Сб, 19 декабря`.
2. **StatusBanner** (если нужно).
3. **Текущее значение:** большое число `38` (Display, моно), единицы `µg/m³`, подпись цвета по порогу, рядом US AQI мелко.
4. **NextWindowCard.**
5. **WindowStrip** на всю ширину.
6. **LimitSlider** + чипы-пресеты.
7. **Три мини-факта** в ряд: `Открыто часов: 6` · `Самое длинное: 4 ч` · `Самый чистый час: 05:00`.
8. Кнопка «Сравнить с другой точкой» → CompareScreen.

Pull-to-refresh. Время последнего обновления внизу мелким шрифтом: `Обновлено 14:05`.

Состояния: Loading (скелет ленты — 24 серые створки с лёгкой пульсацией), Content, NoPlace, Error (с кэшем и без).

### 9.3 Места

- Список `PlaceRow` (LazyColumn, ключи по `id`).
- Свайп влево — удаление (с confirm; свайп откатывается, пока не подтвердят).
- FAB «Добавить место».
- Пустое состояние: «Добавьте первое место» + кнопка.
- Тап по строке — выбрать точкой на «Сегодня»; долгое нажатие / иконка карандаша — редактирование.

### 9.4 Место: создание / редактирование

Поля: название, район (необязательно), широта, долгота, переключатель «Уведомлять об окнах».

Способы задать координаты:
1. **Пресеты Алматы** (чипы): Центр (43.238, 76.945), Медеу (43.157, 77.058), Бостандык (43.213, 76.905), Алмалинский (43.255, 76.925), Кок-Тобе (43.228, 76.975), Аэропорт (43.352, 77.040).
   > Координаты пресетов — ориентировочные центры районов; перед сдачей сверить на карте и поправить. (Для «Центр» из живого замера 19.12 использовалась точка 43.24, 76.89 — взять её, чтобы цифры в демо совпали.)
2. **Моё местоположение** — запрос `ACCESS_COARSE_LOCATION` (раздел 11), затем `FusedLocationProviderClient.getCurrentLocation`.
3. **Вручную** — два числовых поля.

Кнопки: «Сохранить» (disabled, пока есть ошибки), «Отмена».
Несохранённые правки + «назад» → confirm «Отменить несохранённые изменения?».
При сохранении сразу делаем `refresh` для точки, чтобы лента была готова.

### 9.5 Сравнение

Выбор двух точек (дропдауны), общий лимит-слайдер, две `WindowStrip` друг под другом, итоговая строка с разницей часов. По умолчанию подставляются «Центр» и «Медеу», если есть.

### 9.6 Настройки

Секции:
- **Порог:** метрика (PM2.5 / US AQI) сегментной кнопкой; лимит слайдером.
- **Уведомления:** общий переключатель, тихие часы (два TimePicker), «не предлагать окна в тихие часы».
- **Оформление:** Система / Светлая / Тёмная.
- **Аккаунт:** email, кнопка «Выйти» (с confirm).
- **О приложении:** версия, источник данных «Open-Meteo (CC BY 4.0)», ссылка.

> Open-Meteo требует атрибуцию для бесплатного использования — в «О приложении» указать источник. Проверить актуальные условия на их сайте перед сдачей.

---

## 10. Уведомления и фон

### 10.1 Каналы

`air_windows` — «Окна проветривания», importance DEFAULT. Создаём в `AirWindowApp.onCreate()` (API 26+ — обязательно).

### 10.2 WorkManager

`AirCheckWorker : CoroutineWorker` (через `@HiltWorker`), периодичность 30 минут (минимум для периодики — 15).

Логика одного запуска:
1. Для каждой точки с `notify = true`: `refresh(place)`.
2. Посчитать окна по текущему лимиту.
3. Если есть окно, которое **начинается в ближайшие 60 минут** и по этому окну ещё не слали уведомление → показать.
4. Если сейчас тихие часы → ничего не показываем.
5. Дедупликация: в DataStore хранить `lastNotifiedWindowStart` по `placeId`. Одно окно — одно уведомление.

```kotlin
val request = PeriodicWorkRequestBuilder<AirCheckWorker>(30, TimeUnit.MINUTES)
    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
    .build()
WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
    "air_check", ExistingPeriodicWorkPolicy.UPDATE, request
)
```

Включаем при первом включении уведомлений, отменяем, когда нет ни одной точки с `notify`.

### 10.3 Текст уведомления

Заголовок: `Окно откроется в 03:00`
Текст: `Центр · до 07:00 · PM2.5 до 12 µg/m³`
Тап → открывает `Сегодня` на нужной точке (`PendingIntent` с extra `placeId`).

### 10.4 AirAlertService (FirebaseMessagingService)

```kotlin
class AirAlertService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // сохранить токен в users/{uid}/tokens/{token} (если пользователь вошёл)
    }
    override fun onMessageReceived(message: RemoteMessage) {
        // data-сообщение: title, body, placeId → NotificationHelper.show(...)
    }
}
```

Для демо хватит ручной отправки из Firebase Console → Cloud Messaging → «Send test message» на токен устройства. Основная логика уведомлений — локальная (WorkManager); FCM — дополнительный канал, он же закрывает требование про зарегистрированный сервис.

### 10.5 Проверка в эмуляторе

Периодическая работа ждёт интервала — для демо добавить **скрытую кнопку** (debug-сборка) «Проверить сейчас», которая запускает `OneTimeWorkRequest` того же воркера. Либо `adb shell cmd jobscheduler run -f kz.airwindow <jobId>`.

---

## 11. Разрешения

| Разрешение | Когда просим | Если отказали |
|---|---|---|
| `POST_NOTIFICATIONS` (API 33+) | При первом включении уведомлений у точки (не на старте) | Переключатель откатывается; показываем объяснение «Без разрешения мы не сможем сообщить об окне» + кнопка **«Настройки»** (`ACTION_APP_NOTIFICATION_SETTINGS`) |
| `ACCESS_COARSE_LOCATION` | Только по нажатию «Моё местоположение» | Объяснение + кнопка «Настройки» + остаются пресеты и ручной ввод |

Порядок по Android-правилам:
1. Если разрешение есть — действуем.
2. Если `shouldShowRequestPermissionRationale` — сначала наш диалог с объяснением, потом системный запрос.
3. Если «Больше не спрашивать» — только кнопка в системные настройки.

Приложение **полностью работает без обоих разрешений**.

Реализация: `rememberLauncherForActivityResult(RequestPermission())`.

---

## 12. Confirm-диалоги (требование преподавателя)

Единый `ConfirmDialog(title, text, confirmLabel, dismissLabel, destructive)`:

| Действие | Заголовок | Текст | Кнопки |
|---|---|---|---|
| Выйти | Выйти из аккаунта? | Вы уверены, что хотите выйти? | Выйти / Остаться |
| Удалить место | Удалить «Школа»? | Настройки уведомлений будут потеряны. | Удалить / Отмена |
| Уйти с несохранённой формы | Отменить изменения? | Отменить несохранённые изменения? | Отменить / Продолжить |

`destructive = true` красит основную кнопку цветом `bad`. Диалог закрывается тапом по «Отмена» и не закрывается тапом вне области для деструктивных действий.

Контроль «несохранённых»: сравнить `initialForm` и `currentForm` (`data class`), диалог показывать только если они различаются. Перехват системного «назад» — `BackHandler(enabled = isDirty)`.

---

## 13. Ошибки, оффлайн, пустые состояния

| Ситуация | Поведение |
|---|---|
| Нет сети, кэш есть | Данные из кэша + `StatusBanner`: «Нет сети. Данные от 14:05» |
| Нет сети, кэша нет | EmptyState: «Не удалось загрузить» + кнопка «Повторить» |
| Данные старше 3 часов | Баннер «Данные устарели», окна показываем, но с пометкой |
| Null в часах | Створка серая пунктиром, не считается окном; в фактах `Нет данных: N ч` |
| Сервер 5xx / таймаут | Баннер + кнопка «Повторить», приложение не падает |
| Firestore недоступен | Тихо работаем на Room, при следующем старте синхронизируем |
| Нет ни одной точки | EmptyState «Добавьте место» |
| Пользователь удалил выбранную точку | `selected_place_id` сбрасывается на первую в списке |

Каждая ошибка — человеческая фраза, без «Exception», кодов и стек-трейсов в UI.

---

## 14. Безопасность и Firestore rules

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid} {
      allow read, write: if request.auth != null && request.auth.uid == uid;

      match /places/{placeId} {
        allow read, delete: if request.auth != null && request.auth.uid == uid;
        allow create, update: if request.auth != null && request.auth.uid == uid
          && request.resource.data.name is string
          && request.resource.data.name.size() > 0
          && request.resource.data.name.size() <= 40
          && request.resource.data.lat is number
          && request.resource.data.lat >= -90 && request.resource.data.lat <= 90
          && request.resource.data.lon is number
          && request.resource.data.lon >= -180 && request.resource.data.lon <= 180
          && request.resource.data.notify is bool;
      }

      match /tokens/{token} {
        allow read, write: if request.auth != null && request.auth.uid == uid;
      }
    }
  }
}
```

Прочее:
- `google-services.json` в публичный репозиторий не выкладываем без необходимости (добавить в `.gitignore`, если репо публичный; для учебного приватного — на усмотрение).
- Никаких секретных ключей в коде — у Open-Meteo их нет.
- `android:allowBackup="false"`, `usesCleartextTraffic` не включаем (всё по HTTPS).
- Логи OkHttp — только в debug.

---

## 15. Тесты

Минимум, который реально ловит баги:

**Unit (JUnit + coroutines-test):**
- `ComputeWindowsUseCaseTest`:
  - все часы ниже лимита → одно окно на 24 ч;
  - все выше → окон нет, `cleanestHour` корректен;
  - чередование → правильные границы;
  - `null` в середине серии разрывает окно;
  - пропущенный час в данных разрывает окно;
  - граничное значение `value == limit` → открыт;
  - `awakeOnly` вырезает тихие часы, в том числе через полночь (23:00–07:00);
  - `next`, когда «сейчас» внутри окна.
- `ValidatePlaceUseCaseTest`: пустое имя, запятая в числах, выход за диапазон.
- `AirRepositoryImplTest` (mockk): свежий кэш → сеть не вызывается; `force` → вызывается; IOException → `Failed(NoNetwork)`.
- `SettingsStore`: запись/чтение (через `TestScope` и temp-файл DataStore).

**Room (instrumented):** `replaceForPlace` атомарно, каскадное удаление часов при удалении места.

**UI (Compose test):** экран «Сегодня» с фейковым состоянием — отображается «Ближайшее окно»; клик по «Выйти» → виден диалог; «Отмена» → диалог закрылся.

Фиксированное время в тестах — через `Clock.fixed(...)`, а не `LocalDateTime.now()` в логике.

---

## 16. План на 3 часа

| Время | Что | Готово, когда |
|---|---|---|
| 0:00–0:15 | Проект, Gradle, Hilt, Firebase json, тема (цвета, шрифты) | Пустой экран в нашей теме запускается |
| 0:15–0:40 | Retrofit + DTO + модели + **ComputeWindowsUseCase + unit-тесты** | Тесты зелёные на реальном JSON из Open-Meteo |
| 0:40–1:05 | Room, DataStore, репозитории | Данные текут `API → Room → Flow` |
| 1:05–1:35 | **WindowStrip + экран «Сегодня»** со слайдером | Ползунок перекрашивает ленту — главный «вау» готов |
| 1:35–1:55 | Auth + Firestore sync мест | Регистрация, точки появляются в консоли Firebase |
| 1:55–2:20 | Места, форма места, пресеты, confirm-диалоги, `BackHandler` | CRUD работает |
| 2:20–2:40 | Сравнение, настройки, тёмная тема | Центр vs Медеу на одном экране |
| 2:40–2:55 | WorkManager, уведомление, `AirAlertService`, разрешения | Пуш приходит по кнопке «Проверить сейчас» |
| 2:55–3:00 | Прогон демо-сценария, иконка, commit | Всё из раздела 18 отмечено |

**Правило времени:** если к 1:35 лента не работает — режем сравнение и FCM-тест до минимума. Лента и ползунок — ядро, остальное — вокруг.

Коммиты по слоям: `chore: project setup`, `feat(domain): vent windows`, `feat(data): api+room`, `feat(ui): window strip`, `feat(auth)…`, `feat(places)…`, `feat(notify)…`, `test: …`, `docs: README`.

---

## 17. Сценарий демо на проекторе (3 минуты)

1. **(0:00)** Открываю приложение, уже залогинен. «Алматы, 19 декабря, пик смога. Вот Центр: сейчас 38, а у меня лимит 15».
2. **(0:20)** Показываю ленту: «Серые часы — закрыто, зелёные — окна. Ближайшее окно в 03:00».
3. **(0:40)** Двигаю ползунок 15 → 35. Створки перекрашиваются, окон становится больше. Возвращаю назад. Это без моков — данные живые (показать «Обновлено 14:05» и источник).
4. **(1:10)** «Места» → «Сравнить»: Центр vs Медеу. «В центре 6 чистых часов, на Медеу — 17».
5. **(1:40)** Добавляю точку «Школа» по пресету «Бостандык». Нажимаю «Назад» с несохранённой формой — confirm. Сохраняю.
6. **(2:05)** Включаю уведомления → системный запрос разрешения → «Проверить сейчас» → приходит пуш. Тап по пушу открывает точку.
7. **(2:30)** Показываю Firebase Console: место лежит в Firestore. Отключаю сеть (авиарежим) → приложение показывает кэш с баннером.
8. **(2:50)** Настройки → «Выйти» → confirm → экран входа. Конец.

Подготовка за 10 минут до: проверить, что эмулятор/телефон с сетью, аккаунт создан заранее, у «Центра» есть данные в кэше, разрешение на уведомления ещё **не** выдано (чтобы показать запрос).

---

## 18. Чек-лист сдачи

- [ ] Собирается с нуля (`./gradlew clean assembleDebug`), без предупреждений-ошибок
- [ ] `<service>` `AirAlertService` в манифесте
- [ ] Email/Password вход, регистрация, выход
- [ ] Места: создание, редактирование, удаление; данные в Room **и** Firestore
- [ ] Валидация всех форм с текстами ошибок под полями
- [ ] Confirm: выход, удаление места, отмена несохранённого (+ `BackHandler`)
- [ ] Разрешения: объяснение, отказ, «Настройки», приложение работает без них
- [ ] Лента окон, ползунок, ближайшее окно, сравнение регионов
- [ ] Оффлайн-кэш и баннер
- [ ] Уведомления по окнам (WorkManager) + FCM-сервис
- [ ] Тёмная и светлая темы, поворот экрана не теряет ввод
- [ ] Unit-тесты алгоритма окон проходят
- [ ] Иконка приложения и название, без дефолтного логотипа Android
- [ ] Атрибуция Open-Meteo в «О приложении»
- [ ] README: что это, как собрать, куда положить `google-services.json`, скриншоты
- [ ] Демо прогнано целиком минимум 2 раза

---

## 19. Что НЕ делать

- Не подключать никакие LLM/чат-модули и не писать «AI-рекомендации».
- Не мокать данные «для красоты»: пустое состояние лучше выдуманной цифры.
- Не рисовать светофор/спидометр — наш язык это створки.
- Не использовать эмодзи в интерфейсе, неоновые градиенты, стеклянные карточки.
- Не усложнять: никаких мультимодульных проектов, GraphQL, собственных бэкендов.
- Не просить разрешения на старте «на всякий случай».
- Не хранить пароль и не логировать токены.
- Не оставлять `TODO()` и закомментированный код в сдаваемой ветке.
- Не менять набор экранов в последние 30 минут — только чинить.
