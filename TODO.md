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
- [ ] Подтвердить полный strict CI после исправления видимости onActivityResult; независимая сверка всех старых checksum ещё не выполнена (TOFU baseline).
- [x] Улучшить стартовый экран: сначала чтение, затем источник; доступная перемотка и настройка размера слова с preview.
- [ ] Измерить Material 3 Compose vs Views (пока выбраны platform Views без новых runtime-зависимостей; фактического сравнительного бенчмарка нет).
- [x] Extended grapheme ranges и самостоятельные emoji/symbol tokens, keycaps, сокращения с кавычками, инициалы, длинная цепочка дефисов; fixtures JVM/Android.
- [ ] CI #6 API26 выявил разделение ZWJ emoji/флагов; заменён regex на portable code-point scanner, сохранить неизменные проверки. Полный Unicode conformance suite пока отсутствует.
- [ ] CI #6: процесс API26 упал в тесте 1 млн слов. Убран regex/Word allocation из построения индекса, добавлен crash log; повторить неизменный тест API26/35. Disk-backed streaming требуется для 1.0.0.
- [x] Частное атомарное хранение последнего текста, checkpoint позиции по SHA-256, восстановление в паузе.
- [x] Малый черновик до 32k UTF-16 при пересоздании Activity, single-flight импорт, skip/reopen onboarding, SeekBar.
- [x] Device flow test (recreate, отказ пустого источника, competing request): прошёл API26 в CI #6.
- [ ] Новые QA: SAF content-provider fixtures (отмена, неисправный UTF-8, недоступный URI, неподдерживаемый тип, валидный MD), разные PID после force-stop; результаты ожидаются.
- [x] О программе, офлайн GPL и Kotlin notices; runtime dependency allowlist + inventory, проверка notices в signed APK.
- [ ] Проверить реальный runtime inventory, полноту лицензий и APK, обновить README/QA по результатам, закрыть 0.1.0.

- [x] Исправить поиск sdkmanager после CI #2 (exit 127), setup-android и явный SDK path.
- [x] Подключить owner signing, SHA-256 сертификата и APK, exact-SHA signed artifact (проверено CI #5).
- [x] Добавить компактный индекс вместо списка объектов, тест 1 млн слов, отмену при уничтожении Activity, ограничить редактор больших файлов.
- [x] Настраиваемый шаг скорости 1–200, прямой ввод 30–2000.

- [x] Удалить setup-android@v3 (CI #3: obsolete tools package); использовать preinstalled SDK, явный sdkmanager и проверку SDK.
- [x] Навигация по предложениям/абзацам, тесты, базовые исключения для сокращений RU/EN.
- [x] Device test атомарного сохранения последнего документа; выполнено CI #5.

- [x] CI #4: устранить двойные запросы Maven Central/Plugin Portal; Google Central mirror в CI, фильтрация Google Maven, ограниченный retry 429 до запуска задач. Проверить новый CI.

Далее ROADMAP.md. Реализован начальный Classic, не все семь стратегий; adaptive timing запланирован. Владелец 2026-12-16 разрешил опубликовать подписанный GitHub **prerelease 0.1.0** после закрытия критериев этапа и exact-SHA CI. Не публиковать dev-сборки как завершённую 0.1.0; не публиковать stable. До публикации проверить лицензионные notices и release assets (APK, SHA-256, source SHA, сертификат). 
