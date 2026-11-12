# Перенос логики Desktop -> Android

Сверено с `Telegram/SourceFiles/mokagram/` в Desktop. Функции переносятся на Java и Android UI; Qt/C++ desktop-код нельзя включить в Android-приложение напрямую. Здесь «реализовано» означает наличие интеграции в исходниках, а не подтверждение поведения на устройстве.

| Модуль Desktop | Состояние Android |
| --- | --- |
| Дизайн-система (`design.md`) | Реализовано на этапе 1: палитра `#1c1c1c / #282828 / #323232 / #0a84ff / #151515` в тёмных темах и плоская светлая палитра, тогглы `40x24dp`, общие компоненты `MokaUi`, `PackIcons` (`mymoka`, `iOSTelegram`). |
| Ядро настроек и `.mokaset` | Реализовано на этапе 1: `MokagramSettingsRegistry`, `MokagramJson`, `MokagramPresetCodec` с экспортом/импортом `.mokaset` через SAF, предпросмотром изменений, бэкапом и юнит-тестами (`MokagramPresetTest`). |
| Хаб настроек и «Важное» | Реализовано на этапе 1: `MokagramSettingsActivity` с категориями и глобальным поиском, `MokagramCategoryActivity` (поиск, чипы, сброс секций и строк, «было -> станет», диалог перезапуска), `MokagramImportantActivity` (`Ozon`, `CryptoBot`, `xRocket`, `Stars` -> `@mokagent`), атрибуция в `SettingsActivity`. |
| Призрак и исключения | Реализовано на этапе 2: Призрак, расписание, «Прочитать сейчас», список исключений (`MokaGhostExceptionsDialog`), приватный режим в 1 клик (`MokaPrivacyLockDialog`). |
| Режим стримера, Peek, EXIF, обход защиты | Реализовано на этапе 2: `StreamerMask`, `FLAG_SECURE`, очистка EXIF (`MetadataStripper`), обход `noforwards`. |
| Скрытие заблокированных и чат-твики | Реализовано на этапе 2: скрытие заблокированных, автоперевод, секунды во времени, лимит выделения, локальные закрепы. |
| История правок и удалений (`moka_history.db`) | Реализовано на этапе 3: `MokaHistoryDatabase`, призраки удалённых, дифф правок, просмотрщик истории, регекс-фильтры (`RegexFiltersActivity`). |
| Безопасность (ScamGuard, чаты, ложный пароль) | Реализовано на этапе 3: `ScamGuard`, `ChatGuards` (стикер-флуд, угрозы, массовые инвайты, контакты ЛС), ложный код (`FakePasscode`). |
| Инлайн-вычислитель, сниппеты, быстрые команды | Реализовано на этапе 3: `InlineEvaluator`, `SnippetsStore`, `QuickCommands`, `CommandAliases`. |
| Цитаты, Saveinator, Лента, DC-пинг, Stars-статистика | Реализовано на этапе 3: `MokagramQuoteActivity`, `SaveinatorSheet`, `MokagramFeedActivity`, `DcPingDialog`, `StarsStatsSheet`, `AutoCleanCache`. |
| Аватары (21 форма), цвета пузырей, частицы, шрифты | Реализовано на этапе 4: `AvatarShapes` (21 форма x 5 типов пиров), `MokagramAppearance`, `MokagramEffectsOverlay` (4 стиля), `MokagramStartupOverlay`, `FancyFontTransform`. Шрифт Nunito подключён. |
| Музыкальный хаб, SoundCloud, тексты, Motion Covers | Реализовано на этапе 5: `MokagramPlayerActivity` (винил, градиенты, волнистая полоса, очередь), `LyricsRepository`/`LrcParser`, `SoundCloudClient`/`SoundCloudLoginActivity`, `AudioFilterController`, `MotionCoverController`. |
| Плагины Python API | Не переносятся напрямую в рамках desktop Python/Qt API; архитектура расширений для Android рассматривается отдельно. |
| Бейджики и дата регистрации | Реализовано в форке (`api.moka.wtf` + `@mokagent`). |

## Отличия текущего этапа

Настройки общие для установки, как desktop-реестр, а не для отдельного аккаунта. Расписание Призрака синхронизировано с форматом `.mokaset` (`"HH:MM"` и целочисленные минуты `0..1439`).

Требуют проверки на устройстве и сборки в CI: экспорт/импорт `.mokaset` через SAF, визуальный вид карточек `MokaSettingRowCell` в светлой и тёмной темах, секретные чаты, исчезающие медиа и уведомления при активном Призраке.
