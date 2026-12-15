# 0.1.0-dev — статус реализации

- [x] Зафиксировать требования, GPLv3, исследование и аудит доноров.
- [x] Проверить main, ветки, PR, Actions перед кодом.
- [x] Зафиксировать JDK17/Gradle 8.13/AGP 8.13.2/Kotlin 2.2.21/SDK36.
- [x] Настроить кеш Gradle и gitignore.
- [x] Android app API26, applicationId, versioning.
- [x] JVM modules core:model, core:text, core:rsvp; модель word, cursor, range, frame.
- [x] Базовая Unicode lexical segmentation RU/EN (полная графемная сегментация пока не реализована).
- [x] TXT BOM/strict UTF-8 и тесты ошибок.
- [x] Базовый MD-to-prose с offsets и тестами.
- [x] Classic timing, 30–2000 WPM, 150/5 defaults, monotonic state machine и unit tests.
- [x] Минимальный экран ввода, SAF TXT/MD, play/pause/seek, демо, первичный onboarding, RU/EN и system light/dark.
- [x] CI unit/lint/debug APK и API26/35 smoke workflow (код настроен, результат отдельно).
- [ ] Проверить exact SHA CI и исправить дефекты до закрытия этапа.
- [ ] Добавить Gradle wrapper с проверкой SHA-256 дистрибутива и dependency verification metadata; не отключать проверки.
- [ ] Измерить Material 3 Compose vs Views; оформить решение, улучшить стартовый экран и настройки.
- [ ] Полная Unicode grapheme segmentation и исправление сокращений/emoji/пунктуации; усилить device QA реальными сценариями.
- [ ] Проверить компактный in-memory WordIndex на устройстве с 1 млн слов, затем disk-backed streaming; новый лимит 2 млн токенов / 32 MiB ввода.
- [x] Частное атомарное хранение последнего текста, checkpoint позиции по SHA-256, восстановление в паузе.
- [ ] Проверить поворот, process death, отказ импорта и конкурентные операции на устройстве; полноценная библиотека позже.
- [ ] Обновить README/QA на основании фактических результатов, закрыть 0.1.0.

- [x] Исправить поиск sdkmanager после CI #2 (exit 127), setup-android и явный SDK path.
- [x] Подключить owner signing, SHA-256 сертификата и APK, exact-SHA signed artifact (фактическая проверка ожидается).
- [x] Добавить компактный индекс вместо списка объектов, тест 1 млн слов, отмену предыдущего импорта, ограничить редактор больших файлов.
- [x] Настраиваемый шаг скорости 1–200, прямой ввод 30–2000.

- [x] Удалить setup-android@v3 (CI #3: obsolete tools package); использовать preinstalled SDK, явный sdkmanager и проверку SDK.
- [x] Навигация по предложениям/абзацам, тесты, базовые исключения для сокращений RU/EN.
- [x] Device test атомарного сохранения последнего документа; фактическое выполнение ожидается.

- [x] CI #4: устранить двойные запросы Maven Central/Plugin Portal; Google Central mirror в CI, фильтрация Google Maven, ограниченный retry 429 до запуска задач. Проверить новый CI.

Далее ROADMAP.md. Реализован начальный Classic, не все семь стратегий; adaptive timing запланирован. Не публиковать стабильный релиз без ключа. 
