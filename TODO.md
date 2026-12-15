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
- [x] CI unit/lint/debug APK и API26/35 smoke workflow.
- [x] CI #5 exact SHA 54c7755: build, owner-signed APK, device API26/35 прошли.
- [x] Gradle Wrapper 8.13: официальные SHA-256 JAR/дистрибутива, CI использует wrapper.
- [ ] Проверить candidate dependency verification metadata из CI, зафиксировать проверенные контрольные суммы и повторить строгий CI.
- [x] Улучшить стартовый экран: сначала чтение, затем источник; доступная перемотка и настройка размера слова с preview.
- [ ] Измерить Material 3 Compose vs Views (пока выбраны platform Views без новых runtime-зависимостей; фактического сравнительного бенчмарка нет).
- [x] Extended grapheme ranges и самостоятельные emoji/symbol tokens, keycaps, сокращения с кавычками, инициалы, длинная цепочка дефисов; fixtures JVM/Android.
- [ ] Проверить Unicode fixtures на API26/35; версия Unicode зависит от платформы, полного conformance suite пока нет.
- [ ] Проверить компактный in-memory WordIndex на API26/35 с 1 млн слов: тест build/seek и запись heap snapshot/elapsed добавлены, результаты ожидаются; затем disk-backed streaming, требуется для 1.0.0.
- [x] Частное атомарное хранение последнего текста, checkpoint позиции по SHA-256, восстановление в паузе.
- [x] Малый черновик до 32k UTF-16 при пересоздании Activity, single-flight импорт, skip/reopen onboarding, SeekBar.
- [ ] Device flow test: восстановление позиции/черновика при recreate, отказ пустого источника, конкурирующий запрос, повторный запуск Activity; настоящий process death и SAF failure/cancel требуют отдельных сценариев.
- [ ] Обновить README/QA на основании фактических результатов, закрыть 0.1.0.

- [x] Исправить поиск sdkmanager после CI #2 (exit 127), setup-android и явный SDK path.
- [x] Подключить owner signing, SHA-256 сертификата и APK, exact-SHA signed artifact (проверено CI #5).
- [x] Добавить компактный индекс вместо списка объектов, тест 1 млн слов, отмену при уничтожении Activity, ограничить редактор больших файлов.
- [x] Настраиваемый шаг скорости 1–200, прямой ввод 30–2000.

- [x] Удалить setup-android@v3 (CI #3: obsolete tools package); использовать preinstalled SDK, явный sdkmanager и проверку SDK.
- [x] Навигация по предложениям/абзацам, тесты, базовые исключения для сокращений RU/EN.
- [x] Device test атомарного сохранения последнего документа; выполнено CI #5.

- [x] CI #4: устранить двойные запросы Maven Central/Plugin Portal; Google Central mirror в CI, фильтрация Google Maven, ограниченный retry 429 до запуска задач. Проверить новый CI.

Далее ROADMAP.md. Реализован начальный Classic, не все семь стратегий; adaptive timing запланирован. Владелец 2026-12-16 разрешил опубликовать подписанный GitHub **prerelease 0.1.0** после закрытия критериев этапа и exact-SHA CI. Не публиковать dev-сборки как завершённую 0.1.0; не публиковать stable. До публикации проверить лицензионные notices и release assets (APK, SHA-256, source SHA, сертификат). 
