<div align="center">

<p>
  <a href="README.md"><img src="https://img.shields.io/badge/READ_IN_ENGLISH-2B638B?style=for-the-badge&logo=googletranslate&logoColor=white" alt="Read in English" /></a>
  <a href="https://4pda.to/forum/index.php?showtopic=1131339"><img src="https://img.shields.io/badge/4PDA-%D0%A2%D0%B5%D0%BC%D0%B0_%D0%BD%D0%B0_%D1%84%D0%BE%D1%80%D1%83%D0%BC%D0%B5-0072BC?style=for-the-badge" alt="Тема на 4PDA" /></a>
</p>

<img src="docs/icon.avif" alt="Иконка BCR GUI X" width="112" />

# BCR GUI X

**Ультрабыстрый 100% нативный Kotlin-клиент на Material 3 Expressive для [BCR (Basic Call Recorder)](https://github.com/chenxiaolong/BCR) и других программ записи звонков на Android.**

<!-- Плашки стека -->
<p>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.2.10" /></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-2026.12-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
  <a href="https://m3.material.io/"><img src="https://img.shields.io/badge/Material%203-Expressive-1E9E49?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3 Expressive" /></a>
  <a href="https://developer.android.com/media/media3"><img src="https://img.shields.io/badge/Media3-ExoPlayer%201.11-FF6F00?style=for-the-badge&logo=android&logoColor=white" alt="Media3 ExoPlayer" /></a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9337)-3DDC84?style=for-the-badge&logo=android&logoColor=111111" alt="Android 10+" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-1B6D3D?style=for-the-badge&logo=gnu&logoColor=white" alt="GPL-3.0 License" /></a>
</p>

<!-- Живые счётчики GitHub -->
<p>
  <a href="https://github.com/vlw/bcr-gui-x/releases/latest"><img src="https://img.shields.io/github/v/release/vlw/bcr-gui-x?style=flat-square&logo=github&color=1E9E49&labelColor=171D18&label=%D0%A0%D0%B5%D0%BB%D0%B8%D0%B7" alt="Последний релиз" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/releases"><img src="https://img.shields.io/github/downloads/vlw/bcr-gui-x/total?style=flat-square&color=34C759&labelColor=171D18&label=%D0%A1%D0%BA%D0%B0%D1%87%D0%B8%D0%B2%D0%B0%D0%BD%D0%B8%D0%B9" alt="Всего скачиваний" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/actions/workflows/release.yml"><img src="https://img.shields.io/github/actions/workflow/status/vlw/bcr-gui-x/release.yml?style=flat-square&logo=githubactions&logoColor=white&label=Release%20CI&labelColor=171D18" alt="Release CI" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/stargazers"><img src="https://img.shields.io/github/stars/vlw/bcr-gui-x?style=flat-square&logo=github&color=1E9E49&labelColor=171D18" alt="GitHub Stars" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/network/members"><img src="https://img.shields.io/github/forks/vlw/bcr-gui-x?style=flat-square&logo=git&color=2B638B&labelColor=171D18" alt="GitHub Forks" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/issues"><img src="https://img.shields.io/github/issues/vlw/bcr-gui-x?style=flat-square&color=EA4335&labelColor=171D18" alt="Issues" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/commits/dev"><img src="https://img.shields.io/github/last-commit/vlw/bcr-gui-x/dev?style=flat-square&color=4E6353&labelColor=171D18" alt="Последний коммит" /></a>
  <img src="https://img.shields.io/github/repo-size/vlw/bcr-gui-x?style=flat-square&color=1B6D3D&labelColor=171D18" alt="Размер репозитория" />
</p>

<p>
  <a href="https://github.com/vlw/bcr-gui-x/releases/latest">Скачать APK</a> •
  <a href="#скриншоты">Скриншоты</a> •
  <a href="#особенности">Особенности</a> •
  <a href="#поддерживаемые-рекордеры">Рекордеры</a> •
  <a href="#верификация-сборок">Верификация</a> •
  <a href="#сборка">Сборка</a>
</p>

</div>

---

> Переписанный с нуля на **100% нативном Kotlin + Jetpack Compose** форк [nicorac/bcr-gui](https://github.com/nicorac/bcr-gui).
> Полный отказ от WebView (Ionic / Angular / Capacitor) обеспечивает мгновенный холодный старт, прокрутку 120 Гц, нативный предиктивный жест «Назад» и полную совместимость с базой `.bcr-gui-database.json` (схема v2).

---

## Скриншоты

<div align="center">
<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/ru/01-recordings-light.avif" alt="Список записей и волнистый плеер в светлой теме" width="210" /><br />
      <sub><b>Светлая тема</b><br />Карточки по датам и плеер</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ru/02-player-speed-dark.avif" alt="Линейка скорости воспроизведения в тёмной теме" width="210" /><br />
      <sub><b>Тёмная тема</b><br />Линейка скорости 0.5×–2.5×</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ru/03-output-amoled.avif" alt="Выбор аудиовыхода в теме AMOLED Pure Black" width="210" /><br />
      <sub><b>AMOLED Pure Black</b><br />Авто / Динамик / Ухо</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ru/04-settings-dark.avif" alt="Экран настроек в тёмной теме" width="210" /><br />
      <sub><b>Настройки</b><br />Material 3 Expressive</sub>
    </td>
  </tr>
</table>
</div>

---

## Особенности

### 🎨 Material 3 Expressive
- **`MaterialExpressiveTheme` и пружинная физика** — `material3 1.5.0`, `MotionScheme.expressive()` и плавная работа в 120 Гц.
- **Темы оформления** — динамические цвета (Material You), светлая / тёмная / системная тема и чистый **AMOLED Pure Black**.
- **Сегментированные карточки** — группировка записей по датам (`24dp` внешние / `6dp` внутренние углы) с плавным раскрытием деталей.
- **Нативная навигация** — отдельные системные Activity (`MainActivity`, `SettingsActivity`, `AboutActivity`), аутентичные системные переходы и предиктивный жест «Назад».
- **Адаптивная и монохромная иконка** — векторная иконка с поддержкой системной темизации Android.

### 🎧 Аудиоплеер (Media3 ExoPlayer)
- **Волнистая полоса перемотки 120 Гц** — кастомный `ExpressiveWavySeekBar` без задержек и отскока при отпускании: «змейка» при воспроизведении, плавная прямая линия на паузе и при перемотке.
- **Тактильная линейка скорости (`0.5×–2.5×`)** — плавный выбор с шагом `0.1×` и промежуточными `0.25×` (`0.75×`, `1.25×`, `1.75×`, `2.25×`), виброотклик, кнопки `−` / `+`, быстрые пресеты и мгновенный сброс `1×`.
- **Выбор вывода звука (3 режима)** — **Авто** (датчик приближения), **Динамик** (датчик приближения полностью отключён) и **Ухо** с запоминанием режима.
- **Форматы и фон** — **OPUS/OGG, M4A, FLAC, WAV, AMR** (с точной перемоткой), **MP3**, фоновый `MediaSessionService` с уведомлением и открытие записей напрямую из BCR (`ACTION_VIEW`).

### ⚡ Быстрый SAF и метаданные
- **Быстрое сканирование SAF** — прямые запросы `DocumentsContract` + параллельный парсинг JSON-метаданных BCR v1.49+.
- **Технические характеристики аудио** — формат, каналы (`Моно` / `Стерео`), битрейт (`кбит/с`) и частота (`кГц`) из JSON или через `MediaExtractor`.
- **Названия SIM-карт** — отображение реальных имён операторов (`МТС`, `Билайн`, `A1 BY` и т. д.) через `SubscriptionManager`.
- **Совместимость с BCR-GUI** — читает и обновляет существующую базу `.bcr-gui-database.json` (v2).

### 👤 Контакты, управление и автообновления
- **Аватары и индикаторы** — фото контактов в кружках (с LRU-кэшем), инициалы в тональной палитре Material 3 или иконка для неподписанных номеров; цветные стрелки направления звонка в строке с именем.
- **Поиск и фильтры** — мгновенный поиск без багов курсора (`TextFieldState`), фильтры по направлению (`Все`, `Входящие`, `Исходящие`, `Конференции`) и сортировка по дате/длительности.
- **Массовые действия и контакты** — мультивыделение (поделиться / удалить), поиск по E.164, переименование контакта, создание/редактирование в системных Контактах, экспорт/импорт настроек в JSON.
- **Верифицированные автообновления** — автоматическая проверка GitHub Releases, фоновое скачивание с проверкой **SHA-256** по `SHA256SUMS.txt`, просмотр изменений в приложении и переход на релиз GitHub.

---

## Поддерживаемые рекордеры

BCR GUI X автоматически читает JSON-метаданные BCR и включает **7 встроенных regex-пресетов** + редактор своего шаблона с живым предпросмотром:

| Рекордер | Источник метаданных | Встроенный пресет |
| :--- | :--- | :---: |
| **BCR (Basic Call Recorder)** | JSON-метаданные + разбор имени файла | ✅ |
| **ColorOS / OxygenOS / Realme UI** | Шаблон имени файла | ✅ |
| **GrapheneOS** | Шаблон имени файла | ✅ |
| **Huawei / EMUI** | Шаблон имени файла | ✅ |
| **LineageOS** | Шаблон имени файла | ✅ |
| **ShizuCallRecorder** | Шаблон имени файла | ✅ |
| **True Phone** | Шаблон имени файла | ✅ |
| **Другой рекордер** | Пользовательский regex с предпросмотром | ✅ |

---

## Стек технологий

| Слой | Технология |
| :--- | :--- |
| **Язык** | Kotlin `2.2.10` + Coroutines `1.10.2` + Kotlinx Serialization `1.9.0` |
| **UI** | Jetpack Compose (`compose-bom 2026.12.00`) + Material 3 Expressive (`1.5.0`) |
| **Аудио** | AndroidX Media3 ExoPlayer & MediaSession `1.11.1` |
| **Хранилище** | Android SAF + DataStore Preferences `1.3.0` |
| **Сборка** | AGP `9.5.3` • Gradle `9.8.2` • Compile SDK `37.2` • Target SDK `37` • Min SDK `29` |
| **Пакет** | `com.github.vlw.bcrgui` *(ставится рядом с `com.github.nicorac.bcrgui`)* |

---

## Верификация сборок

Каждый официальный релиз в [GitHub Releases](https://github.com/vlw/bcr-gui-x/releases) собирается в GitHub Actions, подписывается выделенным ключом **ECDSA P-384 (`secp384r1` / `SHA384withECDSA`)** (APK Signature Scheme v3, `dependenciesInfo` вырезан), проверяется через `apksigner` и сопровождается криптографической аттестацией **GitHub Artifact Attestations (SLSA Build Provenance)**:

- **SHA-256 отпечаток сертификата подписи:**
  ```text
  81:F5:C8:1B:44:3B:57:38:1A:E5:F3:CE:2A:EB:46:76:B6:8B:67:C4:C6:69:5A:6A:57:F6:24:61:F7:87:E8:90
  ```
- **Проверка SLSA Build Provenance:**
  ```bash
  gh attestation verify BCR-GUI-X-v2.0.1-release.apk --repo vlw/bcr-gui-x
  ```
- **Проверка контрольной суммы и подписи APK:**
  ```bash
  sha256sum -c SHA256SUMS.txt
  apksigner verify --verbose --print-certs BCR-GUI-X-v2.0.1-release.apk
  ```

---

## Сборка

Требуется **JDK 21** и Android SDK (`compileSdk 37.2`).

```bash
# Клонировать репозиторий
git clone https://github.com/vlw/bcr-gui-x.git
cd bcr-gui-x

# Запустить юнит-тесты
./gradlew testDebugUnitTest

# Собрать debug или release APK
./gradlew assembleDebug
./gradlew assembleRelease
```

---

## Обратная связь и лицензия

- Сообщить о баге или предложить доработку можно в [GitHub Issues](https://github.com/vlw/bcr-gui-x/issues) или в [теме на 4PDA](https://4pda.to/forum/index.php?showtopic=1131339).
- Оригинальный проект и формат базы `.bcr-gui-database.json` — [nicorac/bcr-gui](https://github.com/nicorac/bcr-gui).
- Приложение-компаньон для [chenxiaolong/BCR (Basic Call Recorder)](https://github.com/chenxiaolong/BCR).
- Лицензия **GNU General Public License v3.0** — см. [LICENSE](LICENSE).
