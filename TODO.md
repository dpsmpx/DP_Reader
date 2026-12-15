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
- [ ] Перейти на bounded indexed source, end-to-end 1 млн слов; текущий UI ограничен 100k.
- [ ] Восстановление позиции и безопасное поведение при повороте, расширенные тесты lifecycle.
- [ ] Обновить README/QA на основании фактических результатов, закрыть 0.1.0.

Далее ROADMAP.md. Реализован начальный Classic, не все семь стратегий; adaptive timing и настраиваемый шаг запланированы. Не публиковать стабильный релиз без ключа. 
