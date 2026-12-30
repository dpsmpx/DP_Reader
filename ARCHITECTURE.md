# Архитектура (рабочее решение)

Kotlin/JVM + Android Kotlin, Platform Material Views для 0.1.0 как низкозависимая оболочка и специализированная область RSVP; сравнение с Material 3 Compose из DP Clock остаётся отдельной задачей (сравнительных измерений пока нет). API 26+, без NDK/ML/WebView/сетевого SDK по умолчанию. Не копировать тяжёлые зависимости доноров. Gradle wrapper, pinned toolchain/version catalog, dependency verification, кеши Gradle и Android SDK; версия инструментов определяется и фиксируется при bootstrap.

## Модули и зависимости
- :core:model — идентификаторы документов, диапазоны исходного текста, настройки, сессии, события; никаких Android зависимостей.
- :core:text — Unicode segmentation, TXT/MD, разметка предложений/абзацев, mapping исходных offsets; потоковый TokenSource, индекс для seek.
- :core:rsvp — стратегии PresentationStrategy, FocusPolicy, TimingPolicy, PlaybackStateMachine; чистый JVM. Clock/Scheduler интерфейсы, детерминированные тесты с fake clock.
- :core:training — упражнения, scoring, adaptive policy; версии алгоритма, без UI.
- :core:storage-api — DocumentRepository, SessionRepository, BackupCodec contracts.
- :data:local — SQLite/Room после оценки, внутренние файлы/индексы, миграции, транзакции.
- :platform:transfer — SAF, share intake/export, URL extraction, ограничения, проверки.
- :platform:updates — GitHub release metadata, download/verification, установка через системный диалог.
- :feature:reader, :feature:library, :feature:training, :feature:statistics, :feature:settings — UI и use cases; ни один feature не зависит напрямую от другого.
- :app — композиция зависимостей, навигация, onboarding, lifecycle, permission orchestration, diagnostics. Разделять физические Gradle-модули по мере реализации, не создавать пустые заглушки.

Направление зависимостей: app -> features/platform/data -> core contracts. Core не знает о платформе. Запрещены циклы. DI вручную на старте, без тяжёлого контейнера.

## Движок и данные
Immutable DocumentVersion + SourceRange (явно UTF-16 offsets в исходнике, grapheme-aware UI); original bytes/text preserved. Cursor содержит документ/ревизию, word index, offset и mode sub-index; при редактировании инвалидировать индекс и безопасно восстанавливать позицию. Потоковое чтение/индекс блоков, ограниченный кэш, cancellation. Не разрезать surrogate pair, combining marks, emoji ZWJ и русские графемы. Корректная пунктуация, сокращения, дефис, числа, URL. Сопоставление MD -> оригинал. На Android ICU, portable JVM adapter с проверенными fixtures.

Frame содержит диапазон исходных слов, display segments, focus grapheme, duration, count; renderer измеряет glyph advances и центрирует фактическую позицию графемы, не пробелами. Учитывать bidi/лигатуры/шрифт и масштаб, не обрезать длинные слова: перенос/разбиение с сохранением cursor. WPM 30–2000, интервалы дробные; baseline 60000/WPM мс. Adaptive: нормализованный или явно обозначенный базовый WPM, показывать measured WPM. Character и Chunk учитывают исходные слова, не frames. Scheduler uses monotonic clock, vsync-aware draw, при просрочке не догонять ценой пропуска слов; фиксировать lateness и фактические интервалы. Пауза отменяет pending callbacks; seek/speed/mode changes сериализованы. Сохранять позицию с ограниченной частотой и при pause/lifecycle; no busy loop, no wake lock в фоне.

## Реализация 0.2.0-dev.1

Модуль :core:rsvp использует :core:text для обхода графем. Presentation создаёт один текущий кадр по индексу исходного слова. Кадр хранит первое слово, текст показа, число исходных слов и общий интервал. Playback продвигается на это число только после окончания полного интервала. Кнопки навигации и ползунок адресуют исходные слова. Переключение режима и восстановление возвращают к началу текущего кадра. Соседние слова читаются из принятой версии текста по запросу на паузе. Хранение всего индекса в памяти остаётся ограничением. [Правила расчёта времени](docs/RSVP_RESEARCH.md).

## Тренировки
Раздельные метрики: normalized word edit distance (например, max(0, 1 - edits/max(N,M,1))), LCS/порядок, полнота и лишние слова, точность дословного воспроизведения. Case/punctuation/ё policy явная, без неявного изменения исходника. Сложность и адаптация — конфигурируемые, консервативные, с ограничением шага и откатом при падении оценки. Не интерпретировать дословность как семантическое понимание. На больших ответах ограничить вычислительную сложность. Stats: append-only reading/training sessions с версией алгоритма; агрегаты по времени и режиму; приватность.

## Безопасность
Входящие URI только через ContentResolver; проверять размер, формат, читаемость, permissions; не доверять именам, не исполнять HTML/JS/MD. URL HTTP(S) с предпочтением HTTPS; блокировать loopback/private/link-local и redirects туда (включая DNS rebinding), лимиты/таймауты и отмена. Backup schema + manifest + digest, bounded parsing, zip-slip/zip bomb guard если архив; staging + verify + atomic swap/transaction; тест восстановления после аварии. Криптография только после отдельного решения; не изобретать собственную. Update signed APK: проверка package/version/digest/signers, HTTPS/allowlist redirects, явное подтверждение. Пререлизы не подменяют stable.

## Публикация
CI на GitHub-hosted runner до отдельного согласования DP; unit, lint, instrumented API26 и актуальный API, stress; артефакты exact SHA. Стабильный workflow fail closed при отсутствии секретов подписи, проверяет сертификат, APK и provenance; release только по утверждённому процессу. После предоставления ключа пререлизы для распространения подписываются тем же постоянным ключом; debug-подпись только для QA. Секреты доступны только доверенному main, не PR. Обычная dev-сборка формирует артефакт без публикации. По решению владельца версия 0.1.0 остаётся подписанным артефактом Actions без тега или публикации. Измерять APK, heap, CPU, frame timing, энергию на доступном стенде, не симулировать результаты.

## Представление кадров в 0.2.0-dev.2

В посимвольном режиме ReadingFrame хранит смещение UTF-16 внутри текущего слова. В checkpoint оно записывается вместе с ключом документа и индексом слова. При восстановлении принимается только граница графемы. Ручная перемотка начинает выбранное слово заново. Полноэкранный диалог использует тот же Playback и обработчик таймера, что и основной экран. При выходе воспроизведение приостанавливается. ORP использует тот же ReaderWordView в обоих представлениях. Параметры описаны в docs/RSVP_RESEARCH.md.

## Оформление в 0.2.0-dev.3

`Appearance` хранит настройки в SharedPreferences. Предпросмотр работает с временной копией. Тема применяется перед созданием представлений, её смена пересоздаёт Activity на паузе. Черновики свыше 32 000 символов передаются через non-configuration instance только внутри процесса. После завершения процесса для таких текстов гарантируется только восстановление ранее загруженного текста.

Положение задаётся в процентах. Для одной строки X задаёт точку привязки ORP или середины строки с ограничением по краям. Y распределяет свободное место над и под текстом. Перетаскивание в полном экране отключает жесты чтения и сохраняет координаты при отпускании пальца.
