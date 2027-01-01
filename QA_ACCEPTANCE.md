# Приёмка 1.0.0

Ниже критерии, не результаты. Все должны быть подтверждены артефактами/логами exact commit SHA. Не выдавать эмулятор за физическое устройство и зелёный CI за полную проверку.

- [ ] Все семь RSVP стратегий доступны; Classic и ORP различимы, Adaptive управляется, Chunk не теряет слова, Character не делит графемы, Progressive и Personalized работают по правилам.
- [ ] 30–2000 WPM, defaults 150/5, адаптивность on, все способы seek, пауза, опциональный preview, bookmarks, resume после process death.
- [ ] Fake clock tests: 30/150/300/1000/2000 WPM, speed changes, pause/resume, cancel, rotation, lifecycle, нагрузка; ноль пропущенных/дублированных исходных слов в линейной сессии. Измерить реальный displayed timing, drift, p50/p95 jitter, фактическую WPM; на перегрузке не пропускать кадры текста и честно показывать снижение скорости.
- [ ] Unicode RU/EN, emoji/combining, punctuation, abbreviations, long words, mixed script, MD formatting, malformed bytes.
- [ ] 1 млн слов: импорт, индекс, seek near end, restart, backup roundtrip; bounded heap/no OOM/ANR, замеры CPU/RAM/времени на API26 и актуальной API; не вводить лимит APK.
- [ ] TXT/MD/manual/clipboard/SAF/Share/URL, cancel, URI permission expiry, неправильный MIME, malicious archive/oversize, URL timeout/redirect/private addresses.
- [ ] Backup roundtrip всех пользовательских данных, corrupt/unknown version rejection, atomic restore и recovery, отсутствие потерь при отмене.
- [ ] Onboarding skip/reopen, калибровка, курсы, 5 уровней, 1/5/10/custom duration, детерминированная scoring, адаптация, контрольные тренировки, статистика/графики, opt-out goals/reminders.
- [ ] Светлая/тёмная/AMOLED/system, RU/EN, системный и встроенные шрифты с notices, масштаб/цвет/контраст/drag position, fullscreen, configurable gestures, volume opt-in, sound/haptics off, landscape/tablets, accessibility.
- [ ] Offline core, никакой аналитики/аккаунтов; no user text in diagnostic reports, экспорт self-test/benchmark.
- [ ] Все bundled text/font/dependency licenses and source notices, About, patent gate; GPL source distribution.
- [ ] GitHub update policy rejects bad hash/package/signers/downgrade; no stable release without owner key; verify signed artifact with apksigner and stable certificate fingerprint. Owner key now configured per owner report; verify actual certificate against keystore. Debug QA artifacts separate; document uninstall/data transfer where signature incompatible.
- [ ] CI unit + lint + integration/device QA, no weakening, exact SHA artifacts and release verification; physical tests if available, missing evidence explicitly tracked.

Performance thresholds beyond functional no-loss requirement to be defined from baseline on identified devices; no fabricated measurements. APK/CPU/GPU/RAM/energy report includes device, build, method, sample counts, known limitations.

## Приёмка подписанного артефакта CI 0.1.0

По решению владельца 0.1.0 остаётся артефактом CI без тега и без публикации в GitHub Releases. Новые режимы и полноценная библиотека остаются будущими этапами.
- [x] Exact-SHA CI финального коммита: unit, lint, API26/35, подпись владельца.
- [x] Classic, TXT/MD, RU/EN, onboarding/demo и настройки; проверены пауза, перемотка, скорость, сохранение и восстановление позиции.
- [x] Unicode fixtures (включая emoji, комбинируемые знаки и сокращения) и million-word build/seek на обоих API; явно раскрыть ограничения in-memory индекса.
- [x] Проверка пересоздания Activity, реального process death, отказа/отмены импорта и отсутствия потери принятого документа.
- [x] Проверенный Gradle Wrapper, reviewed dependency verification metadata, лицензии build и runtime компонентов, исходники и README с ограничениями.
- [x] APK versionName 0.1.0, постоянная подпись с проверенным сертификатом, SHA-256 APK и точный source SHA. Скачать артефакт из Actions, проверить его содержимое и совпадение исходного SHA.

CI #5 (54c7755) полностью успешен, включая артефакт owner-signed и оба device jobs; не является приёмкой dev.4 или финальной 0.1.0.

CI #6 exact 58d99e7: build, signed artifact checksum and certificate check succeeded. API26: Activity recreate, failure and competing-load test passed; grapheme assertion failed and million-word process crashed. No milestone pass. dev.5 adds strict checksum baseline, portable scanner, process recovery and content-provider tests, crash log and runtime inventory/notice verification; exact-SHA device results pending.

CI #7 exact a35799c: strict classpath verification failed before compilation; three missing metadata files now pinned after byte comparison between Central and mirror. New exact-SHA verification pending; no milestone pass.

CI #8 exact 415a179: strict checks, debug package, 19 JVM tests and release runtime audit succeeded; Android test compilation blocked by protected onActivityResult. Public override correction pending new CI. Emulator tests/signature/lint final result not confirmed.

### Проверенная базовая сборка dev.5

[CI #9](https://github.com/dpsmpx/DP_Reader/actions/runs/49651228145), `250cd051d653c475fcbf02a2475587de1125cb5e`. Strict verification, 19 JVM-тестов, lint (0 ошибок, 9 предупреждений), debug, androidTest, аудит runtime и подпись владельца прошли. Проверены SHA-256 ZIP-артефактов и содержимое отчётов. На обоих эмуляторах прошли 6 основных тестов и обе фазы восстановления с force-stop. Логи падений пусты.

| Эмулятор | Индекс 1 млн слов, мс | Занято в куче после seek, байт | PID до и после |
| --- | ---: | ---: | --- |
| API 26 | 2896 | 20 630 512 | 4412 → 4461 |
| API 35 | 2496 | 25 494 128 | 3437 → 3725 |

Один замер на эмуляторе x86_64 с синтетической строкой `"word ".repeat(1_000_000)`. Время включает создание строки, память измерена однократно. Проверены переход к последнему слову и его смещение. Импорт большой книги с диска, пиковая память и восстановление миллиона слов требуют отдельных тестов. SAF проверялся через callback и тестовый провайдер. Системный выбор файла вручную не проверялся.

Артефакт 16931706953 содержит APK 704 060 байт, versionCode 5, SHA-256 `f2f375e4bc21cd913e39117d50447387ec4795963be1677be81dfa4b92ab0c41`. Локально проверены файл контрольной суммы, source SHA, идентификатор пакета, версия, подпись через apksigner 36.0.0 и побайтовое совпадение NOTICE.txt с исходником этого коммита. Для последующих версий проверки повторяются.

### Проверенная базовая сборка dev.6

[CI #10](https://github.com/dpsmpx/DP_Reader/actions/runs/52464088652), `314d824e8dd420fe8904c39438d23b3131b841c2`. Все 22 JVM-теста пройдены. Lint в CI — 0 ошибок, 5 предупреждений. На API 26 и 35 прошли 7 тестов и обе фазы восстановления с разными PID. Владелец подтвердил работоспособность приложения. Модель устройства и ОС не указаны.

| Эмулятор | Индекс 1 млн слов, мс | Снимок кучи, байт | PID до и после |
| --- | ---: | ---: | --- |
| API 26 | 2975 | 19 311 384 | 4380 → 4456 |
| API 35 | 8673 | 20 263 760 | 3361 → 3627 |

Время на API 35 выше, чем в #9. Сравнение единичных замеров на разных виртуальных машинах не позволяет определить причину. APK 708 448 байт, SHA-256 `50ab10ed2a7c8076b21c172ad37317f06f106c15b71f672683d1139febcaeeb2`. Из артефакта 18120856872 проверены подпись, сертификат, исходный SHA, пакет, версия, NOTICE и runtime. Дальнейшие проверки 0.1.0 включают обе локали, сокращения, доступную перемотку, валидацию полей скорости и восстановление настроек.

### 0.1.0 — артефакт CI для владельца

[CI #11](https://github.com/dpsmpx/DP_Reader/actions/runs/52467870130) завершился успешно на `eaa5efd264f79f06aaaac2acf503e5329f5759f9`. Пройдены 22 JVM-теста, lint (0 ошибок, 5 предупреждений о версиях), аудит runtime и подписание. На каждом эмуляторе прошли 10 тестов и обе фазы восстановления. Проверены доступная перемотка, валидация настроек скорости, изменение размера слова, локализованные строки и сокращения. Журналы падений пусты.

| Эмулятор | Индекс 1 млн слов, мс | Снимок кучи, байт | PID до и после |
| --- | ---: | ---: | --- |
| API 26 | 3065 | 20 428 768 | 4669 → 4766 |
| API 35 | 11498 | 16 089 856 | 3657 → 3827 |

[Артефакт 18121883668](https://github.com/dpsmpx/DP_Reader/actions/runs/52467870130/artifacts/18121883668) скачан и проверен. SHA-256 APK `c742d93791a6315dc2b042c4701dcc6d96435ffea355dbaaa548e162e83142b4`, 709 292 байта. Один подписант, SHA-256 сертификата `98d0331cfca128d42a621c36134c87a3081b8260a341ff12174e5f7c2d66d9e4`. Проверены исходный SHA, versionCode 7, versionName 0.1.0, пакет, API 26/36, NOTICE и runtime. Тег и релиз не создавались. Ограничения замеров те же, что в CI #9. Эмуляторные тесты выполнялись на debug APK.

## Этап 0.2.0

[CI #12](https://github.com/dpsmpx/DP_Reader/actions/runs/52468819651) на `696804472a8a6f727f71d335056235bba8520ef9` прошёл. В dev.1 выполнены 29 JVM-тестов, 11 основных тестов и две фазы восстановления на каждом из API 26 и 35. Lint в CI — 0 ошибок, 5 предупреждений. Проверен APK 720 492 байта, SHA-256 `1cbfc1bdd30bd2c359ea7748b74ec29a00351131dfed5393b0972d96eafad849`, сертификат совпал с 0.1.0. Индекс миллиона слов занял 5201 мс на API 26 и 3397 мс на API 35. Условия и ограничения как в CI #9.

Для dev.2 добавлены проверки графем, смены скорости, восстановления смещения, средней скорости и опорного диапазона. Сценарий Android охватывает восстановление при пересоздании экрана, переключение на ORP, выделение, открытие полного экрана, жесты и кнопки. Проверка выделенного диапазона не заменяет измерения пиксельной привязки на физических экранах.

Локальная проверка dev.2 на JDK 17 с лимитом кучи 96 МиБ прошла на строке «Привет, мир! Today we test each word in this sentence.» с двойным переводом строки, повторённой 100 000 раз. При базовой скорости 150 слов/мин и имитации задержки 100 мс каждые 100 кадров проверены индексы, текст, переходы и средняя скорость. Для каждого режима обработано 1 000 000 слов, в посимвольном режиме — 4 500 000 кадров, в группах — 500 000. Проверка не измеряет время отрисовки или память приложения на Android.

[CI #13](https://github.com/dpsmpx/DP_Reader/actions/runs/52769599493) на `1a289e2ffded504b79c122d21a0176bedbd3d8a7` прошёл. В dev.2 выполнены 33 JVM-теста, 12 основных тестов и обе фазы восстановления после force-stop на каждом из API 26 и 35. Проверены подпись и SHA-256 APK размером 728 516 байт, `ce0ee0655e7910f7c4f4fb1168d7b5725bbd7651cfc313f0f837c16c439bda0e`.

В dev.3 добавлены проверки предпросмотра, ошибки ввода цвета, применения темы AMOLED, сохранения черновика из 32 001 символа и позиции при пересоздании экрана, отмены изменений и перетаскивания. На физических устройствах остаётся проверить контраст всех тем, края поля, масштаб системы и попадание пальцем в элементы управления.

Повтор локального прогона dev.3 по той же методике и с лимитом 96 МиБ прошёл для пяти режимов. На миллионе слов расчётные скорости с имитацией опозданий составили 150 (классический), 124 (адаптивный), 150 (группы), 148 (посимвольный) и 150 (ORP) слов/мин.

[CI #14](https://github.com/dpsmpx/DP_Reader/actions/runs/52773267794) на `466534afbb7d271c119f5f18822ac1b6a228ea2f` прошёл. В dev.3 выполнены 33 JVM-теста, по 13 основных тестов и обе фазы восстановления после force-stop на API 26 и 35. APK 1 147 260 байт, SHA-256 `a2e319c87dbc76ea33c71277e0df8a961b1257e36713d9ae4e0045147b8f694a`. Сертификат подтверждён, оба встроенных шрифта совпали с исходными файлами.

Для dev.4 тест drawIntervalsUnderLoad выставляет 2000 слов/мин в классическом режиме и задерживает UI на 120 мс перед первой отрисовкой. Для 41 одинакового слова проверяется порядок индексов. Метрики DPReaderQA в device-metrics.txt включают задержку до конца onDraw, p50/p95 абсолютного отклонения 40 интервалов от 30 мс и суммарный дрейф. Скорость рассчитывается между первым и последним onDraw, начальная задержка указана отдельно. Проверка не измеряет время вывода пикселей дисплеем.

В CI #16 эмулятор API 35 выявил повторное уведомление об отрисовке индексов 13, 30 и 31. При раннем вызове Handler до дедлайна Playback теперь повторно планируется только таймер. Повторный запрос отрисовки исключён. Тест требует точной последовательности 0–40, без удаления повторов. В артефактах device-api хранится reader-qa.png с синтетическим текстом для проверки оформления.

[CI #17](https://github.com/dpsmpx/DP_Reader/actions/runs/52932468241) на `1fde24cf0f7c913e7dd8df01e9402bd621dbbf22` прошёл. В dev.4 выполнены 33 JVM-теста, по 17 основных тестов и обе фазы восстановления на API 26 и 35. Скорость по onDraw в стресс-тесте составила 1781 и 1755 слов/мин. Подписанный APK из пререлиза совпал с CI, SHA-256 `4f2479ebd02aa5879ab6bb31de4d6cd50c0d0d101f06622d2ba77e71d247eccb`.

Регрессия dev.5 воспроизводит адаптивное чтение с моноширинным шрифтом. Проверяются слово «пакетов», положение стрелки при переходе к «я», полный экран, сохранение закрепления после пересоздания и выключение указателя.

В CI #18 на API 35 при переходе в полный экран первое измерение Y было 223 px, следующее — 244 px. На API 30+ область полного экрана теперь учитывает постоянные вырезы дисплея независимо от временного появления системных панелей. Замер выполняется после получения фокуса окном. Требование точного совпадения Y сохранено.

[CI #19](https://github.com/dpsmpx/DP_Reader/actions/runs/52936786090) на `c2126c4095415c9e0fc2fcf0f5ee150a5158eae6` прошёл. В dev.5 выполнены 34 JVM-теста, по 18 основных тестов и обе фазы восстановления на API 26 и 35. Проверены координаты стрелки и её отображение в адаптивном режиме на слове «пакетов». Опубликованный APK v0.2.0-dev.5 совпал с CI, SHA-256 `e3b72e37064830e7b727333c9a822199c4088d3c5c7f390ec1b43c7d169cef1c`.

## Этап 0.3.0

В dev.1 добавлены сценарии переноса старого файла, различения TXT/MD, исключения дубликатов, проверки целостности, удаления неактивного текста, защиты черновика при переключении, возврата к позиции и работы закладок. Вторая фаза force-stop также проверяет, что запись библиотеки, закладка и прогресс доступны после смены PID.

В CI #20 основные сценарии прошли, при force-stop сразу после отложенной записи на обоих API исчезала последняя закладка. Для явных изменений закладок используется commit в фоновом потоке. Список обновляется после подтверждения записи. В проверке сохранено принудительное завершение процесса без искусственной задержки.

[CI #21](https://github.com/dpsmpx/DP_Reader/actions/runs/52950075688) на `458a98f3098a1cb73f02760e87c072e1ccaa5eb1` прошёл. В dev.1 выполнены 35 JVM-тестов, по 20 основных тестов и обе фазы восстановления на API 26 и 35. Проверены подпись и SHA-256 APK `36db1be70009ab598723a36eeab779d5eaceb87f5d24cb3a3a35230f4dec9f7a`.

В dev.2 добавлены сценарии поиска кириллицы без учёта регистра, пустой выдачи, проверки названия, переименования с сохранением позиции и закладки, удаления текущего и единственного документа, сохранения черновика при удалении, отмены и подтверждения импорта поверх черновика. Для проверки разметки используется library-qa.png с тестовым названием.

[CI #22](https://github.com/dpsmpx/DP_Reader/actions/runs/52960161658) на `2d13d5e152326e884f6cae92ccff1108d9ea4f46` прошёл. В dev.2 выполнены 35 JVM-тестов, по 22 основных теста и обе фазы восстановления на API 26 и 35. Проверены подпись и SHA-256 APK `1ec64a1382b49b4a1be3ff63eb1f592baab891500bec9ae4d147db5d02aeca03`. Владелец подтвердил работу сборки.

В dev.3 добавлены тесты ACTION_SEND для текста и файла, ClipData, пустого и неподдерживаемого ввода, нескольких элементов, холодного запуска, пересоздания до и после подтверждения, повторной отправки в открытый редактор, отмены и недоступного файла. Используется локальный тестовый провайдер. Отдельно проверить системное меню и временную выдачу доступа из стороннего приложения на телефоне.
