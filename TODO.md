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
- [x] Зафиксировать candidate metadata из CI #6 (352 компонента / 623 артефакта SHA-256, metadata проверяется, без доверенных исключений); структурный аудит и сравнение Git blob выполнены.
- [x] CI #7: три отсутствовавшие POM/BOM/module metadata записи проверены по Maven Central и зеркалу, добавлены без изменения прежних 623 SHA-256; 626 всего. Добавлена выгрузка отчётов об ошибках verification.
- [x] CI #8 strict verification прошла для выполненных конфигураций, 19 JVM тестов + debug APK и runtime audit успешны; компиляция androidTest остановилась на protected callback.
- [x] CI #9 на 250cd05 прошёл полностью. Повторно загружены и сверены все 626 артефактов. См. docs/THIRD_PARTY.md.
- [x] Улучшить стартовый экран: сначала чтение, затем источник; доступная перемотка и настройка размера слова с preview.
- [ ] Измерить Material 3 Compose vs Views (пока выбраны platform Views без новых runtime-зависимостей; фактического сравнительного бенчмарка нет).
- [x] Extended grapheme ranges и самостоятельные emoji/symbol tokens, keycaps, сокращения с кавычками, инициалы, длинная цепочка дефисов; fixtures JVM/Android.
- [x] ZWJ emoji и флаги с переносимым сканером прошли на обоих API в CI #9. Полный Unicode conformance suite пока отсутствует.
- [x] После исправления падения из CI #6 тест индекса и перехода к миллионному слову прошёл на API26/35 в CI #9. Disk-backed streaming требуется для 1.0.0.
- [x] Частное атомарное хранение последнего текста, checkpoint позиции по SHA-256, восстановление в паузе.
- [x] Малый черновик до 32k UTF-16 при пересоздании Activity, single-flight импорт, skip/reopen onboarding, SeekBar.
- [x] Device flow test (recreate, отказ пустого источника, competing request): прошёл API26 в CI #6.
- [x] CI #9 на обоих API прошёл проверки SAF через тестовый провайдер и восстановление после force-stop с разными PID.
- [x] О программе, офлайн GPL и Kotlin notices; runtime dependency allowlist + inventory, проверка notices в signed APK.
- [x] Проверить APK #9, runtime inventory, notices и лицензии, обновить README/QA. Сводка по 354 компонентам в docs/licenses/dependencies.tsv.
- [x] dev.6 — разделить демо и сессию, индексировать границы, добавить тесты настроек скорости и навигации, проверять TXT с BOM и неверное расширение, закрепить сертификат.
- [ ] Проверить dev.6 в exact-SHA CI с подписанным APK и матрицей API26/35.
- [ ] Закрыть этап по QA_ACCEPTANCE.md, подготовить release notes и финальную версию 0.1.0. Отдельно проверить подписанный артефакт финального коммита.

- [x] Исправить поиск sdkmanager после CI #2 (exit 127), setup-android и явный SDK path.
- [x] Подключить owner signing, SHA-256 сертификата и APK, exact-SHA signed artifact (проверено CI #5).
- [x] Добавить компактный индекс вместо списка объектов, тест 1 млн слов, отмену при уничтожении Activity, ограничить редактор больших файлов.
- [x] Настраиваемый шаг скорости 1–200, прямой ввод 30–2000.

- [x] Удалить setup-android@v3 (CI #3: obsolete tools package); использовать preinstalled SDK, явный sdkmanager и проверку SDK.
- [x] Навигация по предложениям/абзацам, тесты, базовые исключения для сокращений RU/EN.
- [x] Device test атомарного сохранения последнего документа; выполнено CI #5.

- [x] CI #4: устранить двойные запросы Maven Central/Plugin Portal; Google Central mirror в CI, фильтрация Google Maven, ограниченный retry 429 до запуска задач. Проверить новый CI.

Далее ROADMAP.md. Реализован начальный Classic, не все семь стратегий; adaptive timing запланирован. Владелец 2026-12-16 разрешил опубликовать подписанный GitHub **prerelease 0.1.0** после закрытия критериев этапа и exact-SHA CI. Не публиковать dev-сборки как завершённую 0.1.0; не публиковать stable. До публикации проверить лицензионные notices и release assets (APK, SHA-256, source SHA, сертификат). 
