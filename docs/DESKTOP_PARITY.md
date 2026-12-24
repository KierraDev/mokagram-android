# Сверка модулей mokaGram Desktop и Android

Каталоги Telegram/SourceFiles/mokagram на момент сверки. Подсчёт включает C++, заголовки и Python. Колонка Android указывает точку входа, не гарантирует совпадение всех функций или тест на устройстве. Стандартные модули Telegram за пределами каталога в подсчёт не входят.

| ПК | Файлов | Android | Осталось перенести или проверить |
|---|---:|---|---|
| appearance | 2 | MokagramAppearance, MokagramFontApplier | Проверить все пресеты и шрифты |
| asr | 2 | Аналог не подтверждён | Локальное распознавание tinyasr |
| avatar | 2 | AvatarShapeRenderer | Все места отрисовки аватара |
| commands | 2 | QuickCommands, CommandAliasesActivity | Различия полного набора команд |
| effects | 4 | MokagramEffectsOverlay, MokagramStartupOverlay | Эффекты удаления и системные ограничения анимаций |
| feed | 2 | MokagramFeedActivity, MokagramFeedStore | Пагинация и фоновые обновления |
| forward | 2 | CopyForwardHelper | Альбомы, ограничения пересылки |
| ghost | 2 | GhostPolicy, GhostRequests | Сетевое поведение на разных типах чатов |
| history | 7 | MokaHistoryDatabase, MokagramHistoryActivity | Импорт базы ПК и фильтры |
| inline | 4 | InlineEvaluator | Покрытие операторов |
| lang | 2 | MokaUi | Полнота переводов |
| misc | 6 | DcPingHelper, RegDateEstimator | Остальные инструменты |
| msginfo | 4 | MediaFingerprint, MokagramMessageInfoSheet | Состав метаданных |
| music | 47 | MokagramPlayerActivity, MokaMusicIsland, SoundCloudClient, SongSpectrum | Полный каталог, присутствие, YouTube Music, синхронизация и фоновые очереди |
| notes | 2 | MokaNotesStore, MokaNoteEditorSheet | Синхронизация |
| passcode | 7 | FakePasscode, PrivacyLockController | Нужен изолированный тест сброса |
| peek | 2 | PeekController | Паритет жестов |
| perf | 2 | CacheAutoClean, FpsOverlay | Профилирование на физическом устройстве |
| pet | 2 | ChatPet, набор Clawd | Ходьба, сон и перетаскивание |
| plugins | 18 | MokaPlugins, MokaPluginsActivity, MokaPluginCatalog | Три расширения из девяти. События, сетевые и Qt API, обновления каталога |
| profile | 2 | MokaAppearance, ProfileActivity | CDN, удалённые профили, кадрирование и видеоэффекты |
| quote | 4 | MokagramQuoteActivity, ShotPreview, MokaShot, QuoteRenderer | Проверить альбомы, позднюю загрузку медиа и расхождения шрифтов Qt и Android |
| saveinator | 2 | SaveinatorClient, SaveinatorSheet | Нужно проверить ответы сервиса |
| scam | 2 | ScamGuard, ScamGuardUi | Источники и обновления правил |
| settings | 6 | MokagramSettingsRegistry, MokagramCategoryActivity | Сверка каждого ключа и миграций |
| snippets | 2 | SnippetsManagerActivity, SnippetsStore | Синхронизация шаблонов |
| stars | 2 | StarsStatsSheet | Периоды и валюты |
| stash | 2 | MokaDraftStash, 12 текстов на тему | Ответы, вложения, форматирование и пересылки |
| stories | 2 | Аналог не подтверждён | Кастомная публикация Desktop |
| streamer | 2 | StreamerMode, StreamerPolicy | Покрытие всех экранов |
| tiktok | 2 | Аналог не подтверждён | Специализированный модуль |
| tweaks | 2 | MokagramTweaks | Проверка всех переключателей |
| ui | 9 | MokaUi | Отдельные окна и GIF профиля |
| update | 2 | MokagramUpdater | Подписанный канал обновлений |
