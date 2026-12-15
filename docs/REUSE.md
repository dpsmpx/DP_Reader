# Аудит доноров dpsmpx (2026-12-15)

Проверены деревья пяти репозиториев и выборочно исходные файлы. Ниже ссылки на blob SHA прочитанного исходника и кандидаты, обнаруженные по дереву. Это план переноса, а не выполненная интеграция. Владелец разрешил повторно использовать собственный код, но чужие компоненты/шрифты/ресурсы сохраняют свои права. При переносе фиксировать commit/blob, путь, авторство, лицензию, изменения, тесты. Не переносить секреты, данные пользователя, чужие ключи подписи и ненужные зависимости.

| Донор | Проверенные компоненты (blob SHA) | Применение / ограничения |
|---|---|---|
| [DP Clock](https://github.com/dpsmpx/DP_Clock) | OnboardingUi.kt dcca77e2733bdba7fa84a75b505f2fa969ecbc70; Theme.kt 23a951d099eb9e4c4e0ecb432ff9930f93bdbe63; Backup.kt 0fa6e0d90f9a9843d634ad08f19a2322140e42e0 | Material 3, dynamic/AMOLED/contrast, onboarding, versioned backup codec patterns. Исключить специфичные будильники/Xiaomi-проверки. |
| [DP Launcher](https://github.com/dpsmpx/DP_Launcher) | core/UpdatePolicy.kt c4da3c439f05c410011850497ce486b07821827c; BackupDocuments.kt 76988fc0bce99baa52238fe37cbef53674ed79cb; core/BackupCrypto.kt 52f98ae40213930d52a633aa5379b1790a8c6a16 | Allowlist, проверка SHA-256/signers/version, strict UTF-8, recovery. Лимит backup 8 MiB и in-memory crypto не подходят для больших книг без переработки; сменить repo/package/asset names. |
| [DP Knowledge System](https://github.com/dpsmpx/DP_Knowledge_System) | Android MarkdownMeta.kt 08d95ff1e8ab14b0b2f93cba8dec2e08dd5811b9 | Названия по заголовкам/файлам, метаданные Markdown. Не полноценный парсер; не переносить LLM, Markor целиком и embedding stack. |
| [DPmetaApp](https://github.com/dpsmpx/DPmetaApp) | core/formats Markdown.kt ef0b8be2819b035b1fe6f2fbda72c209376e4036 | ATX-заголовки, fence-aware prose; адаптировать к читательскому Markdown, тесты сложной разметки. |
| [DPpass](https://github.com/dpsmpx/DPpass) | diagnostics Redactor.kt ff35fb297c1afe4bcbe32838fafee12343652d66; LegalNoticesTask.kt 7cdc4a45cc49ace683c8b867f306f82cb5111a37 | Redaction/report pipeline, автоматическая полнота notices; не копировать Go tooling/сетевое ядро. Тексты книг не включать в диагностику вообще. |

Дополнительные кандидаты по именам файлов (нужен аудит исходников и тестов):
- DP Launcher: SafBackupTarget, BackupShareProvider, BackupTreeWriter, ReleaseHistory, ReleaseNoteParser, LauncherUpdateController, ReleaseDiscoveryTest, AndroidBackupIntegrationTest, release.yml; docs/benchmarks для методики, не для копирования результатов.
- DP Clock: AutoBackupUi/BackupUi, AutoBackupTest, SettingsScreen, D-023 calendar/statistics, release.yml; оценить графики и напоминания (наличие готового универсального графика пока не подтверждено).
- DPKS: KnowledgeNotesSaf, KnowledgePortableExportDestination, KnowledgeGitHubUpdates, docs/SIGNED_APK_EMULATOR_GATE.md, docs/INTEGRATION_LICENSE_AUDIT.md.
- DPmetaApp: core/metrics, core/notify, ExportProvider, NoticeCatalog, LicenseNoticeReader, тесты; шаблон модульности.
- DPpass: diagnostics Report/Outcome/DeviceLog, ImportFlow/ExportFlow, PendingDocumentExport, UpdateCache, тесты.

Приоритет: DP Clock UI, DP Launcher transfer/update, DPmetaApp/DPKS MD, DPpass diagnostics/legal. Общий код переносить небольшими независимыми компонентами с адаптацией к архитектуре Reader. GPL-3.0-only — предварительная трактовка лицензии проекта; внешние материалы проверять отдельно.
