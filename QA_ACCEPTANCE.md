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
