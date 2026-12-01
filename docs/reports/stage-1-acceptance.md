# Приёмка этапа 1 (T19)

Ветка: `feat/qa-stage1-acceptance` (от `feat/build-skeleton`, T01–T18). Изменён только тестовый код и этот отчёт.

## Итог
Рекомендация: **готово к ревью**. Блокирующих дефектов не найдено. `./gradlew check` зелёный.
Не проверено автоматически (нет устройства): `connectedAndroidDeviceTest`, бенчмарк FPS, ручной чек-лист (раздел 5) — за владельцем.

## 1. Сквозной тест
`shared/replay/src/commonTest/kotlin/com/professorflask/replay/RecordedGameEndToEndTest.kt`.
Клиентский код в shared не тянется: правило записи воспроизведено в тесте по `GameViewModel.tick` / `buildReplay`
(`client/ui/.../game/GameViewModel.kt:211–249`): перед `step` каждое действие тика пишется как `TickInput(engine.state.tick, action)`,
`endTick = engine.state.tick` на момент сборки. «Игрок» — псевдослучайные инпуты из `:shared:rng` (только в тесте).
Сценарии: брошенная партия; проигранная партия (уровень 20, Hi); партия без инпутов; повторный `replay()` того же файла.
Проверяется: `decode(encode(r)) == r`, канонический повторный encode, и `replay()` даёт те же `result`, `stats`, `finalState`, `finalHash` и список хешей, что живой движок.
Запуск: `./gradlew :shared:replay:jvmTest` (в `check` также идёт `androidHostTest`).

## 2. Покрытие (Kover, `koverXmlReport`)
| Модуль | Строки | Ветки |
|---|---|---|
| `:shared:engine` | 99,2% (650/655) | 94,5% (375/397) |
| `:shared:rng` | 100% (52/52) | 90,9% (10/11) |
| `:shared:replay` | 100% (65/65) | 93,8% (75/80) |

Порог 80% выполнен с запасом. Непромахнутые строки/ветки в engine: `BoardRules.kt` (29, 41, 81–82, 109, 111), `Board.kt` (34, 38),
`LevelTable.kt` (6, 13), `VirusPlacement.kt` (34–38, 45, 50, 56, 66 — ветки тупика/перегенерации), `CapsuleLogic.kt:120`,
`StateCodec.kt` (211, 215, 251, 256), `EngineImpl.kt` (29, 38). Критичных правил среди них нет; наиболее содержательная — перегенерация расстановки вирусов при тупике (низкий приоритет).

## 3. Детерминизм
- `detekt` и `verifyDeterminism` по engine/rng входят в `check` — зелёные.
- grep по `shared/engine/src/commonMain` и `shared/rng/src/commonMain` (Float/Double, `kotlin.random`, `System.`, `currentTimeMillis`, `nanoTime`, `java.`, `android.`, `HashMap/HashSet/mapOf/setOf/groupBy`, `.random`, `shuffled`, литералы с точкой): совпадений нет, кроме `Board.kt:36 hashCode() = cells.contentHashCode()`. Это контракт `equals/hashCode` значения, на симуляцию не влияет (хеш состояния — собственный FNV-1a в `StateCodec`). Замечаний нет.

## 4. Сверка с `docs/decisions/stage-1.md`
Соответствует (проверено по коду): пакет и applicationId `com.professorflask`; Hilt в `:app`/`:client:ui`;
формулы вирусов, зоны и скорость по уровням (`LevelTable.kt`); расстановка вирусов (порядок цветов, запрет троек, перегенерация, поток `viruses`, `VirusPlacement.kt`);
появление капсулы (0,3)–(0,4), поражение при занятой клетке (`CapsuleLogic.spawn`); цикл поворотов и правила H→V / V→H (`CapsuleLogic.rotated`, `halves()`);
мешок из 9 пар; константы `EngineConfig` (40/25/15, min 6/5/4, −1 за 10 капсул, lock 15 / 5 сбросов, clear 20, fall 4, spawn 10, SD 10800/÷2/min 2/5);
sudden death — только константы; SOFT на земле фиксирует, HARD мгновенно; первая капсула в `create`, `capsulesUsed`; интервал n-й капсулы;
`Replay.endTick` и валидация в `replay()`; формат файла `PFREPLAY 1` (контрольная сумма FNV — уточнение engine-dev в рамках его свободы); `IllegalArgumentException` на ошибки;
golden-файлы в общих ресурсах, `androidDeviceTest` настроен в `shared/engine/build.gradle.kts`;
жесты (24 dp, 16–40, тап 200 мс, флик 1500 dp/с и 48 dp, блок после HARD до `onSpawn`), DAS 10 / ARR 4 / SOFT 4, геймпад (`GamepadMapper.kt`);
последовательный прогресс кампании 0–20 (`CampaignProgress`); формы для дальтоников по умолчанию выключены (`Models.kt:17`).

Расхождений с решениями не найдено. Без запуска на устройстве не проверялось (в чек-лист): цвета рендера `#E8463A/#F5C542/#3A7BE8`, «Свободная игра» после уровня 20, пороги FPS.

Замечания (не расхождения, низкий приоритет):
- `connectedAndroidDeviceTest` не запускался — в окружении агента нет устройства.
- Нет теста на ветку тупика расстановки вирусов (раздел 2).
- Отложенные сообщения (`QueueJoin` без level/speed, лимит 30 действий/с) относятся к этапам 2/4.

## 5. Ручной чек-лист для владельца (устройство)
Подготовка: `./gradlew :app:installDebug` (телефон по USB, отладка включена).
1. Кампания: новая установка — открыт только уровень 0; выиграть 0 — открывается 1; закрытые уровни не запускаются.
2. Уровень 20 от начала до конца: 84 вируса, зона строк 3–15, скорость Hi; пройти до победы; экран победы; далее доступна «Свободная игра» с выбором уровня и скорости.
3. Поражение: заполнить поле до верха — экран поражения, прогресс не растёт.
4. Жесты: drag по горизонтали (24 dp = столбец), тап = поворот CW, медленный свайп вниз = SOFT, быстрый флик вниз = HARD и игнор ввода до следующей капсулы; опция раздельного поворота (левая половина CCW, правая CW).
5. Кнопки/геймпад: D-pad ←/→/↓, ↑/A = CW, B = CCW, X/R1/пробел = HARD; автоповтор ←/→ (DAS 10, ARR 4) и ↓ (каждые 4 тика); поворот и HARD не повторяются.
6. Настройки: шаг столбца 16–40 dp, раздельный поворот, формы для дальтоников (по умолчанию выкл.) — сохраняются после перезапуска.
7. Прогресс после перезапуска: `adb shell am force-stop com.professorflask`, открыть приложение — уровни и настройки на месте.
8. Брошенная и завершённая партии не вызывают ошибок при сохранении реплея.

Автотесты на устройстве: `./gradlew connectedAndroidDeviceTest` (golden-реплеи движка и rng на Android; хеши те же, что на JVM).
Бенчмарк (только реальный телефон, build type `benchmark`): `./gradlew :benchmark:tasks --all | grep -i benchmark` — найти задачу `connected…BenchmarkAndroidTest` и запустить её.
Критерии: `frameDurationCpuMs` P95 ≤ 16 мс, P99 ≤ 20 мс; `frameOverrunMs` P99 ≤ 4 мс. Результаты — в сводку FPS.

## 6. Проверка
`./gradlew check` — зелёный. Покрытие: `./gradlew :shared:engine:koverXmlReport :shared:rng:koverXmlReport :shared:replay:koverXmlReport`, отчёты в `shared/*/build/reports/kover/report.xml`.

## Результаты на устройстве (владелец, 2026-11-30)
- `./gradlew :app:installDebug` — приложение ставится и запускается, игра работает (Samsung Galaxy).
- `./gradlew :shared:engine:connectedAndroidDeviceTest` — **зелёный**: golden-реплеи дают на Android те же хеши, что на JVM. Детерминизм JVM ↔ Android подтверждён.
  - Перед этим пришлось исправить имена тестов с пробелами (DEX < 040 их не допускает), коммит `a8cf571`.
- Бенчмарк FPS (`:benchmark:connectedBenchmarkAndroidTest`) — ожидает замера.
