# Лабораторна робота №7. Формальна специфікація фрагмента системи (Z-нотація та VDM)

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Формально специфікувати критичний фрагмент системи «Clone Army» у Z-нотації та мовою VDM-SL, виразити частину обмежень математичною структурою, виконати неформальні обовʼязки доведення, побудувати таблиці простежуваності й зафіксувати виявлені неоднозначності вимог та розбіжності з UML-моделями попередніх робіт.

## 2. Вихідні дані
Використано варіанти використання UC1–UC4 ([lab01](../lab01/lab01_report.md)), класи, переліки й множинності з [lab02_classes.puml](../lab02/lab02_classes.puml) та [словника моделі](../glossary.md), конкретні приклади обмежень з [lab03](../lab03/lab03_report.md), логіку циклів раундів і тактів із [lab04](../lab04/lab04_report.md), життєвий цикл `GameSession` із [lab05_session_state.puml](../lab05/lab05_session_state.puml) та порядок викликів із [lab06_sequence_a.puml](../lab06/lab06_sequence_a.puml).

**Обґрунтування вибору фрагмента.** Обрано підсистему керування раундами ігрового сеансу, лімітами тактів `roundTickLimit` і клонів `cloneLimit`, життєвим циклом записів `Recording`, створенням клонів `Clone` та формуванням підсумкового проходження `Playthrough`. Фрагмент охоплює пʼять повʼязаних сутностей діаграми класів (`GameSession`, `Level`, `Recording`, `Clone`, `Playthrough`) і клас `GameSession`, для якого в Лабораторній роботі №5 побудовано діаграму станів. Саме в цьому фрагменті зосереджено найчутливіші інваріанти детермінованої симуляції: перевищення `roundTickLimit` або `cloneLimit`, втрата відповідності між активним/закритим записом і станом сеансу, дублювання або пропуск клона, а також передчасне створення `Playthrough` без досягнення цілі чи закриття записів.

## 3. Виконання роботи

### 3.1. Бізнес-правила фрагмента

| № | Правило природною мовою | Джерело |
|---|---|---|
| П1 | Кожен рівень `Level` задає додатний ліміт тактів раунду `roundTickLimit` (`1..3600`) та невідʼємний ліміт клонів `cloneLimit` (`0..10`); у межах сеансу `currentTick ≤ roundTickLimit`, а `roundNumber ≤ cloneLimit + 1` | Атрибути `Level`, `GameSession` ([lab02](../lab02/lab02_classes.puml)); обмеження прикладу [lab03](../lab03/lab03_report.md); логіка раундів [lab04](../lab04/lab04_report.md) |
| П2 | Кожен сеанс `GameSession` виконується рівно на одному рівні, має не більше одного активного незавершеного запису `Recording` (унікального для сеансу) та формує не більше одного `Playthrough`, яке належить лише цьому сеансу | Асоціації `runs on`, `o--`, `produces` ([lab02](../lab02/lab02_classes.puml)) |
| П3 | Активний запис існує тоді й лише тоді, коли сеанс перебуває у стані `Running` або `Paused`; кожен `Clone` відтворює рівно один окремий закритий `Recording` свого сеансу, а кількість клонів у сеансі завжди дорівнює `roundNumber - 1` (тобто не перевищує `cloneLimit`) | Діаграма обʼєктів ([lab03](../lab03/lab03_report.md)); сценарій А ([lab06](../lab06/lab06_report.md)) |
| П4 | Операція `advanceTick()` дозволена лише у стані `Running`, доки ціль рівня не досягнута й `currentTick < roundTickLimit`; призупинення (`Paused`) і відновлення (`resume()`) зберігають `currentTick` | Підстани `Simulating`, `LimitReached`, історія `[H]` ([lab05](../lab05/lab05_session_state.puml)) |
| П5 | `finishRound()` закриває активний запис і переводить сеанс у `RoundFinished` лише за досягнення цілі або `currentTick = roundTickLimit`; `restartRound()` зі станів `Running` або `Paused` відкидає активний запис і повертає сеанс у `Ready` з `currentTick = 0`, не змінюючи `roundNumber` і наявних клонів | Переходи `finishRound()`, `restartRound()`, дія входу `Ready` ([lab05](../lab05/lab05_session_state.puml)) |
| П6 | Зі стану `RoundFinished` без досягнення цілі `prepareNextRound()` переводить сеанс у `Ready`, скидає `currentTick` у `0`, збільшує `roundNumber` на 1 і створює `Clone` для щойно закритого запису лише за умови `roundNumber ≤ cloneLimit`; інакше (`roundNumber > cloneLimit`) можливий лише перехід `fail()` до `Failed` | Переходи `prepareNextRound()`, `fail()` ([lab05](../lab05/lab05_session_state.puml)) |
| П7 | `Playthrough` існує тоді й лише тоді, коли сеанс перебуває у стані `Completed`; завершення `complete()` можливе лише з `RoundFinished` за досягнення цілі, причому на момент завершення сеанс уже має щонайменше один (`roundNumber ≥ 1`) закритий запис | Перехід `complete()`, асоціація `Playthrough "0..1" -- "1..*" Recording` ([lab02](../lab02/lab02_classes.puml)) |

### 3.2. Неоднозначності вимог та прийняті рішення

| № | Що було неоднозначним | Чому проблема стала видимою | Прийняте рішення |
|---|---|---|---|
| Н1 | Допустимі межі цілих атрибутів `Level.roundTickLimit: int` і `Level.cloneLimit: int` | Тип `int` у діаграмі класів допускає нульові або відʼємні ліміти (наприклад, `roundTickLimit ≤ 0`), за яких жоден такт неможливий або умова `currentTick = 0` одразу порушує інваріант | Введено глобальні константи `minTickLimit = 1`, `maxTickLimit = 3600`, `maxCloneLimit = 10` та обмеження типів `1..3600` і `0..10` (`cloneLimit = 0` означає проходження без клонів за 1 раунд) |
| Н2 | Подання підстанів `Simulating` і `LimitReached` у стані сеансу та пріоритет при досягненні цілі на останньому такті | У Лаб. №2 `SessionStatus` містить 6 значень, тоді як у Лаб. №5 діаграма має 7 листкових станів; крім того, на такті `roundTickLimit` можуть одночасно справджуватися `goalReached` і `currentTick = roundTickLimit` | У вільний тип взято 6 значень `SessionStatus`, а `Simulating` і `LimitReached` визначено умовами `currentTick < roundTickLimit` та `currentTick = roundTickLimit` у стані `Running` (пауза зберігає `currentTick`, що забезпечує семантику `[H]`); при збігу подій на останньому такті пріоритет має `goalReached` |
| Н3 | Співвідношення між `roundNumber`, кількістю клонів та `cloneLimit` | Охоронна умова `roundNumber <= cloneLimit` у Лаб. №5 при буквальному читанні без контексту виглядає як обмеження числа раундів величиною `cloneLimit`, хоча в раунді 1 клонів немає | Зафіксовано формулу `#clones = roundNumber - 1` і діапазон `1 ≤ roundNumber ≤ cloneLimit + 1`: клон створюється при переході `prepareNextRound()`, тому при `cloneLimit = k` доступно до `k` клонів і `k + 1` раундів |

### 3.3. Z-специфікація

Файл: [lab07_spec_z.txt](lab07_spec_z.txt).

**Типи та константи.** Використано пʼять базових типів (`SESSION`, `LEVEL`, `RECORDING`, `CLONE`, `PLAYTHROUGH`), вільний тип станів `SessionStatus`, допоміжні перелічувані типи `GoalStatus` і `Response` та аксіоматичні константи `minTickLimit`, `maxTickLimit`, `maxCloneLimit`. Ідентифікатори подано латиницею відповідно до єдиного словника моделі, щоб уникнути плутанини між апострофом і штрихом стану `'` у Z.

**Правила, виражені структурою.** Частину обмежень П1–П3 і П7 закодовано самими математичними конструкціями без окремих рядків предиката:
- інтервальні типи `minTickLimit .. maxTickLimit` і `0 .. maxCloneLimit` у `roundTickLimit` та `cloneLimit` забезпечують допустимі межі лімітів рівня (П1);
- часткові функції `sessionLevel : SESSION ⇸ LEVEL` та `closedRecs : RECORDING ⇸ SESSION` гарантують, що кожен сеанс привʼязаний щонайбільше до одного рівня, а кожен закритий запис — до одного сеансу (П2);
- часткові інʼєкції `activeRec : SESSION ⤔ RECORDING`, `cloneRec : CLONE ⤔ RECORDING` та `playthrough : SESSION ⤔ PLAYTHROUGH` гарантують однозначність «один до одного» в межах активної привʼязки: один активний запис належить лише одному сеансу, один закритий запис відтворюється щонайбільше одним клоном, і кожне проходження відповідає єдиному сеансу (П2, П3, П7).

**Стан та операції.** Схема `SimulationState` містить 11 змінних і 12 рядків інваріанта (у тому числі міжсутнісні рядки між `GameSession`, `Level`, `Recording`, `Clone` і `Playthrough`). Початковий стан `InitSimulationState` ініціалізує всі відображення та множини порожніми. Специфіковано шість `Δ`-операцій переходів Лаб. №5 (`StartRound`, `AdvanceTick`, `FinishRound`, `PrepareNextRound`, `RestartRound`, `CompleteSession`) з явною рамкою `x' = x` для всіх незмінених змінних, один `Ξ`-запит (`RemainingRounds`) та повну операцію `AdvanceTickTotal`, побудовану обчисленням схем із чотирма помилковими ситуаціями (`NotRunningError`, `GoalAlreadyReachedError`, `TickLimitReachedError`, `UnknownSessionError`). Переходи `pause()`, `resume()` і `fail()` у Z не розписано окремими блоками для стислості, оскільки перші два змінюють лише `status` (`running ↔ paused`), а `fail()` змінює `status` з `roundFinished` на `failed` за умови `s? ∉ goalReached ∧ roundNumber s? > cloneLimit (sessionLevel s?)`.

```text
Лабораторна робота №7. Z-специфікація фрагмента системи «Clone Army»:
управління раундами сеансу, лімітами тактів і клонів, записами та проходженням.
Символи — Unicode.

[SESSION, LEVEL, RECORDING, CLONE, PLAYTHROUGH]

SessionStatus ::= ready | running | paused | roundFinished | completed | failed

GoalStatus ::= goalYes | goalNo

Response ::= ok | notRunning | goalAlreadyReached | tickLimitReached | unknownSession

│ minTickLimit, maxTickLimit, maxCloneLimit : ℕ₁
├──────────────────────────────────────────────────
│ minTickLimit = 1
│ maxTickLimit = 3600
│ maxCloneLimit = 10

┌─ SimulationState ───────────────────────────────────────────────────────────────
│ roundTickLimit : LEVEL ⇸ minTickLimit .. maxTickLimit
│ cloneLimit     : LEVEL ⇸ 0 .. maxCloneLimit
│ sessionLevel   : SESSION ⇸ LEVEL
│ status         : SESSION ⇸ SessionStatus
│ currentTick    : SESSION ⇸ ℕ
│ roundNumber    : SESSION ⇸ ℕ₁
│ goalReached    : ℙ SESSION
│ activeRec      : SESSION ⤔ RECORDING
│ closedRecs     : RECORDING ⇸ SESSION
│ cloneRec       : CLONE ⤔ RECORDING
│ playthrough    : SESSION ⤔ PLAYTHROUGH
├─────────────────────────────────────────────────────────────────────────────────
│ dom roundTickLimit = dom cloneLimit
│ dom sessionLevel = dom status ∧ dom currentTick = dom status ∧ dom roundNumber = dom status
│ ran sessionLevel ⊆ dom roundTickLimit
│ goalReached ⊆ dom status
│ dom activeRec = { s : dom status | status s ∈ {running, paused} }
│ ran activeRec ∩ dom closedRecs = ∅
│ ran closedRecs ⊆ dom status
│ ran cloneRec ⊆ dom closedRecs
│ dom playthrough = { s : dom status | status s = completed }
│ ∀ s : dom status • currentTick s ≤ roundTickLimit (sessionLevel s) ∧ roundNumber s ≤ cloneLimit (sessionLevel s) + 1
│ ∀ s : dom status • status s = ready ⇒ currentTick s = 0 ∧ s ∉ goalReached
│ ∀ s : dom status • #{ c : dom cloneRec | closedRecs (cloneRec c) = s } = roundNumber s - 1
│ ∀ s : dom status • status s ∈ {ready, running, paused} ⇒ #{ r : dom closedRecs | closedRecs r = s } = roundNumber s - 1
│ ∀ s : dom status • status s ∈ {roundFinished, completed, failed} ⇒ #{ r : dom closedRecs | closedRecs r = s } = roundNumber s
│ ∀ s : dom status • status s = completed ⇒ s ∈ goalReached
│ ∀ s : dom status • status s = failed ⇒ s ∉ goalReached ∧ roundNumber s > cloneLimit (sessionLevel s)
└─────────────────────────────────────────────────────────────────────────────────

┌─ InitSimulationState ───────────────────────────────────────────────────────────
│ SimulationState'
├─────────────────────────────────────────────────────────────────────────────────
│ roundTickLimit' = ∅ ∧ cloneLimit' = ∅
│ sessionLevel' = ∅ ∧ status' = ∅ ∧ currentTick' = ∅ ∧ roundNumber' = ∅
│ goalReached' = ∅ ∧ activeRec' = ∅ ∧ closedRecs' = ∅
│ cloneRec' = ∅ ∧ playthrough' = ∅
└─────────────────────────────────────────────────────────────────────────────────

┌─ StartRound ────────────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ r? : RECORDING
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = ready
│ r? ∉ ran activeRec ∪ dom closedRecs
│ status' = status ⊕ {s? ↦ running}
│ activeRec' = activeRec ∪ {s? ↦ r?}
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ currentTick' = currentTick ∧ roundNumber' = roundNumber
│ goalReached' = goalReached ∧ closedRecs' = closedRecs
│ cloneRec' = cloneRec ∧ playthrough' = playthrough
└─────────────────────────────────────────────────────────────────────────────────

┌─ AdvanceTick ───────────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ reached? : GoalStatus
│ newTick! : ℕ
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = running
│ s? ∉ goalReached
│ currentTick s? < roundTickLimit (sessionLevel s?)
│ newTick! = currentTick s? + 1
│ currentTick' = currentTick ⊕ {s? ↦ newTick!}
│ reached? = goalYes ⇒ goalReached' = goalReached ∪ {s?}
│ reached? = goalNo ⇒ goalReached' = goalReached
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ status' = status ∧ roundNumber' = roundNumber
│ activeRec' = activeRec ∧ closedRecs' = closedRecs
│ cloneRec' = cloneRec ∧ playthrough' = playthrough
└─────────────────────────────────────────────────────────────────────────────────

┌─ FinishRound ───────────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ r! : RECORDING
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = running
│ s? ∈ goalReached ∨ currentTick s? = roundTickLimit (sessionLevel s?)
│ r! = activeRec s?
│ activeRec' = {s?} ⩤ activeRec
│ closedRecs' = closedRecs ∪ {r! ↦ s?}
│ status' = status ⊕ {s? ↦ roundFinished}
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ currentTick' = currentTick ∧ roundNumber' = roundNumber
│ goalReached' = goalReached ∧ cloneRec' = cloneRec ∧ playthrough' = playthrough
└─────────────────────────────────────────────────────────────────────────────────

┌─ PrepareNextRound ──────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ c? : CLONE
│ r! : RECORDING
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = roundFinished
│ s? ∉ goalReached
│ roundNumber s? ≤ cloneLimit (sessionLevel s?)
│ c? ∉ dom cloneRec
│ r! ∈ dom closedRecs ∧ closedRecs r! = s? ∧ r! ∉ ran cloneRec
│ cloneRec' = cloneRec ∪ {c? ↦ r!}
│ status' = status ⊕ {s? ↦ ready}
│ currentTick' = currentTick ⊕ {s? ↦ 0}
│ roundNumber' = roundNumber ⊕ {s? ↦ roundNumber s? + 1}
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ goalReached' = goalReached
│ activeRec' = activeRec ∧ closedRecs' = closedRecs ∧ playthrough' = playthrough
└─────────────────────────────────────────────────────────────────────────────────

┌─ RestartRound ──────────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ discarded! : RECORDING
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? ∈ {running, paused}
│ discarded! = activeRec s?
│ activeRec' = {s?} ⩤ activeRec
│ status' = status ⊕ {s? ↦ ready}
│ currentTick' = currentTick ⊕ {s? ↦ 0}
│ goalReached' = goalReached ∖ {s?}
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ roundNumber' = roundNumber
│ closedRecs' = closedRecs ∧ cloneRec' = cloneRec ∧ playthrough' = playthrough
└─────────────────────────────────────────────────────────────────────────────────

┌─ CompleteSession ───────────────────────────────────────────────────────────────
│ ΔSimulationState
│ s? : SESSION
│ p? : PLAYTHROUGH
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = roundFinished
│ s? ∈ goalReached
│ p? ∉ ran playthrough
│ status' = status ⊕ {s? ↦ completed}
│ playthrough' = playthrough ∪ {s? ↦ p?}
│ roundTickLimit' = roundTickLimit ∧ cloneLimit' = cloneLimit
│ sessionLevel' = sessionLevel ∧ currentTick' = currentTick ∧ roundNumber' = roundNumber
│ goalReached' = goalReached ∧ activeRec' = activeRec
│ closedRecs' = closedRecs ∧ cloneRec' = cloneRec
└─────────────────────────────────────────────────────────────────────────────────

┌─ RemainingRounds ───────────────────────────────────────────────────────────────
│ ΞSimulationState
│ s? : SESSION
│ remRounds! : ℕ
│ remTicks! : ℕ
│ clones! : ℙ CLONE
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ remTicks! = roundTickLimit (sessionLevel s?) - currentTick s?
│ remRounds! = (cloneLimit (sessionLevel s?) + 1) - roundNumber s?
│ clones! = { c : dom cloneRec | closedRecs (cloneRec c) = s? }
└─────────────────────────────────────────────────────────────────────────────────

┌─ NotRunningError ───────────────────────────────────────────────────────────────
│ ΞSimulationState
│ s? : SESSION
│ reached? : GoalStatus
│ newTick! : ℕ
│ resp! : Response
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? ≠ running
│ newTick! = currentTick s?
│ resp! = notRunning
└─────────────────────────────────────────────────────────────────────────────────

┌─ GoalAlreadyReachedError ───────────────────────────────────────────────────────
│ ΞSimulationState
│ s? : SESSION
│ reached? : GoalStatus
│ newTick! : ℕ
│ resp! : Response
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = running
│ s? ∈ goalReached
│ newTick! = currentTick s?
│ resp! = goalAlreadyReached
└─────────────────────────────────────────────────────────────────────────────────

┌─ TickLimitReachedError ─────────────────────────────────────────────────────────
│ ΞSimulationState
│ s? : SESSION
│ reached? : GoalStatus
│ newTick! : ℕ
│ resp! : Response
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∈ dom status
│ status s? = running
│ s? ∉ goalReached
│ currentTick s? = roundTickLimit (sessionLevel s?)
│ newTick! = currentTick s?
│ resp! = tickLimitReached
└─────────────────────────────────────────────────────────────────────────────────

┌─ UnknownSessionError ───────────────────────────────────────────────────────────
│ ΞSimulationState
│ s? : SESSION
│ reached? : GoalStatus
│ newTick! : ℕ
│ resp! : Response
├─────────────────────────────────────────────────────────────────────────────────
│ s? ∉ dom status
│ newTick! = 0
│ resp! = unknownSession
└─────────────────────────────────────────────────────────────────────────────────

TickOk ≙ [ resp! : Response | resp! = ok ]

AdvanceTickTotal ≙ (AdvanceTick ∧ TickOk) ∨ NotRunningError ∨ GoalAlreadyReachedError
                   ∨ TickLimitReachedError ∨ UnknownSessionError
```

### 3.4. Специфікація VDM-SL

Файл: [lab07_spec.vdmsl](lab07_spec.vdmsl).

Модуль VDM-SL відтворює ту саму модель: блок `values` задає межі лімітів, блок `types` описує непрозорі ідентифікатори (`token`), перелічувані типи та два типи з інваріантами (`TickLimit` і `CloneLimit`), блок `state SimulationState` містить `inv` та `init`. Явна функція `remainingRounds` обчислює залишок раундів до вичерпання `cloneLimit`, а неявна функція `pickUnclonedRecording` формалізує вибір закритого запису поточного сеансу, для якого ще не створено клона. Пʼять операцій із блоками `pre` та `post` (`StartRound`, `AdvanceTick`, `FinishRound`, `PrepareNextRound`, `CompleteSession`) використовують `atomic (...)`, щоб проміжне оновлення однієї змінної (наприклад, `status` без `activeRec` чи `closedRecs`) не порушувало міжзмінні інваріанти до завершення операції.

У локальному середовищі інструменти `vdmj` та Overture не встановлені, тому автоматичної перевірки синтаксису й типів не запускалося; синтаксичну та типову узгодженість (типи операторів `munion`, `<-:`, `++`, коротке замикання логічного `and` в інваріантах, відсутність не-присвоювань усередині `atomic`) перевірено вручну за стандартом ISO VDM-SL.

```vdm
-- Лабораторна робота №7. Специфікація VDM-SL: керування раундами, клонами,
-- записами та проходженням у системі «Clone Army».

values
  MIN_TICK_LIMIT : nat1 = 1;
  MAX_TICK_LIMIT : nat1 = 3600;
  MAX_CLONE_LIMIT : nat = 10

types
  SessionId     = token;
  LevelId       = token;
  RecordingId   = token;
  CloneId       = token;
  PlaythroughId = token;

  SessionStatus = <Ready> | <Running> | <Paused> | <RoundFinished> | <Completed> | <Failed>;

  GoalStatus = <GoalYes> | <GoalNo>;

  TickLimit = nat1
  inv t == MIN_TICK_LIMIT <= t and t <= MAX_TICK_LIMIT;

  CloneLimit = nat
  inv c == c <= MAX_CLONE_LIMIT

state SimulationState of
  roundTickLimit : map LevelId to TickLimit
  cloneLimit     : map LevelId to CloneLimit
  sessionLevel   : map SessionId to LevelId
  status         : map SessionId to SessionStatus
  currentTick    : map SessionId to nat
  roundNumber    : map SessionId to nat1
  goalReached    : set of SessionId
  activeRec      : inmap SessionId to RecordingId
  closedRecs     : map RecordingId to SessionId
  cloneRec       : inmap CloneId to RecordingId
  playthrough    : inmap SessionId to PlaythroughId
inv mk_SimulationState(rtl, cl, sl, st, ct, rn, gr, ar, cr, clr, pt) ==
  dom rtl = dom cl
  and dom sl = dom st and dom ct = dom st and dom rn = dom st
  and rng sl subset dom rtl
  and gr subset dom st
  and dom ar = {s | s in set dom st & st(s) in set {<Running>, <Paused>}}
  and rng ar inter dom cr = {}
  and rng cr subset dom st
  and rng clr subset dom cr
  and dom pt = {s | s in set dom st & st(s) = <Completed>}
  and (forall s in set dom st &
        ct(s) <= rtl(sl(s)) and rn(s) <= cl(sl(s)) + 1)
  and (forall s in set dom st &
        st(s) = <Ready> => ct(s) = 0 and s not in set gr)
  and (forall s in set dom st &
        card {c | c in set dom clr & cr(clr(c)) = s} = rn(s) - 1)
  and (forall s in set dom st &
        st(s) in set {<Ready>, <Running>, <Paused>} =>
          card {r | r in set dom cr & cr(r) = s} = rn(s) - 1)
  and (forall s in set dom st &
        st(s) in set {<RoundFinished>, <Completed>, <Failed>} =>
          card {r | r in set dom cr & cr(r) = s} = rn(s))
  and (forall s in set dom st &
        st(s) = <Completed> => s in set gr)
  and (forall s in set dom st &
        st(s) = <Failed> => s not in set gr and rn(s) > cl(sl(s)))
init s == s = mk_SimulationState({|->}, {|->}, {|->}, {|->}, {|->}, {|->}, {}, {|->}, {|->}, {|->}, {|->})
end

functions
  -- П1, П6: явна функція обчислення залишку раундів до вичерпання cloneLimit
  remainingRounds : SessionId * map SessionId to nat1 * map SessionId to LevelId * map LevelId to CloneLimit -> nat
  remainingRounds(s, rn, sl, cl) ==
    (cl(sl(s)) + 1) - rn(s)
  pre s in set dom rn and s in set dom sl and sl(s) in set dom cl
      and rn(s) <= cl(sl(s)) + 1;

  -- П3, П6: неявна функція вибору закритого запису сеансу без призначеного клона
  pickUnclonedRecording(s : SessionId,
                        cr : map RecordingId to SessionId,
                        clr : inmap CloneId to RecordingId) r : RecordingId
  pre exists rec in set dom cr & cr(rec) = s and rec not in set rng clr
  post r in set dom cr and cr(r) = s and r not in set rng clr

operations
  StartRound : SessionId * RecordingId ==> ()
  StartRound(s, r) ==
    atomic (status := status ++ {s |-> <Running>};
            activeRec := activeRec munion {s |-> r})
  pre s in set dom status and status(s) = <Ready>
      and r not in set (rng activeRec union dom closedRecs)
  post status = status~ ++ {s |-> <Running>}
       and activeRec = activeRec~ munion {s |-> r};

  AdvanceTick : SessionId * GoalStatus ==> nat
  AdvanceTick(s, reached) ==
    let newTick = currentTick(s) + 1 in
     (atomic (currentTick := currentTick ++ {s |-> newTick};
              goalReached := if reached = <GoalYes>
                             then goalReached union {s}
                             else goalReached);
      return newTick)
  pre s in set dom status and status(s) = <Running>
      and s not in set goalReached
      and currentTick(s) < roundTickLimit(sessionLevel(s))
  post RESULT = currentTick~(s) + 1
       and currentTick = currentTick~ ++ {s |-> RESULT}
       and (reached = <GoalYes> => goalReached = goalReached~ union {s})
       and (reached = <GoalNo> => goalReached = goalReached~);

  FinishRound : SessionId ==> RecordingId
  FinishRound(s) ==
    let r = activeRec(s) in
     (atomic (activeRec := {s} <-: activeRec;
              closedRecs := closedRecs munion {r |-> s};
              status := status ++ {s |-> <RoundFinished>});
      return r)
  pre s in set dom status and status(s) = <Running>
      and (s in set goalReached or currentTick(s) = roundTickLimit(sessionLevel(s)))
  post RESULT = activeRec~(s)
       and activeRec = {s} <-: activeRec~
       and closedRecs = closedRecs~ munion {RESULT |-> s}
       and status = status~ ++ {s |-> <RoundFinished>};

  PrepareNextRound : SessionId * CloneId ==> RecordingId
  PrepareNextRound(s, c) ==
    let r in set {rec | rec in set dom closedRecs & closedRecs(rec) = s and rec not in set rng cloneRec} in
     (atomic (cloneRec := cloneRec munion {c |-> r};
              status := status ++ {s |-> <Ready>};
              currentTick := currentTick ++ {s |-> 0};
              roundNumber := roundNumber ++ {s |-> roundNumber(s) + 1});
      return r)
  pre s in set dom status and status(s) = <RoundFinished>
      and s not in set goalReached
      and roundNumber(s) <= cloneLimit(sessionLevel(s))
      and c not in set dom cloneRec
  post RESULT in set dom closedRecs~
       and closedRecs~(RESULT) = s
       and RESULT not in set rng cloneRec~
       and cloneRec = cloneRec~ munion {c |-> RESULT}
       and status = status~ ++ {s |-> <Ready>}
       and currentTick = currentTick~ ++ {s |-> 0}
       and roundNumber = roundNumber~ ++ {s |-> roundNumber~(s) + 1};

  CompleteSession : SessionId * PlaythroughId ==> ()
  CompleteSession(s, p) ==
    atomic (status := status ++ {s |-> <Completed>};
            playthrough := playthrough munion {s |-> p})
  pre s in set dom status and status(s) = <RoundFinished>
      and s in set goalReached
      and p not in set rng playthrough
  post status = status~ ++ {s |-> <Completed>}
       and playthrough = playthrough~ munion {s |-> p}
```

### 3.5. Обовʼязки доведення

**ОД1. Початковий стан задовольняє інваріант.** У схемі `InitSimulationState` усі 11 змінних порожні (`∅`). Тоді:
- `dom roundTickLimit' = ∅ = dom cloneLimit'`;
- `dom sessionLevel' = dom status' = dom currentTick' = dom roundNumber' = ∅`, а також `ran sessionLevel' = ∅ ⊆ ∅` і `goalReached' = ∅ ⊆ ∅`;
- `dom activeRec' = ∅ = { s : ∅ | status' s ∈ {running, paused} }`, `ran activeRec' ∩ dom closedRecs' = ∅`, `ran closedRecs' = ∅ ⊆ ∅`, `ran cloneRec' = ∅ ⊆ ∅`;
- `dom playthrough' = ∅ = { s : ∅ | status' s = completed }`;
- усі сім універсальних кванторів `∀ s : dom status' • …` пробігають порожню множину `∅`, отже є тривіально істинними.
Таким чином, початковий стан є коректним станом `SimulationState`.

**ОД2. Операція `FinishRound` зберігає інваріант.** Нехай передумова `FinishRound` виконується: `s? ∈ dom status`, `status s? = running`, `s? ∈ goalReached ∨ currentTick s? = roundTickLimit (sessionLevel s?)`. Змінюються лише `activeRec`, `closedRecs` і `status`:
1. *Визначеність `r!` та інʼєктивність `activeRec'`.* До операції `status s? = running`, тому за інваріантом `s? ∈ dom activeRec`, отже `r! = activeRec s?` визначено. Вилучення елемента з області визначення (`{s?} ⩤ activeRec`) зберігає часткову інʼєктивність `activeRec'`.
2. *Відповідність `dom activeRec'`.* Після операції `dom activeRec' = dom activeRec ∖ {s?}`, а `status' s? = roundFinished ∉ {running, paused}`. Для решти `t ≠ s?` значення `status' t = status t`, тож `dom activeRec' = { s : dom status' | status' s ∈ {running, paused} }` зберігається.
3. *Функціональність `closedRecs'` і неперетинність з `activeRec'`.* До операції `r! ∈ ran activeRec`, а за інваріантом `ran activeRec ∩ dom closedRecs = ∅`, тому `r! ∉ dom closedRecs` і обʼєднання `closedRecs ∪ {r! ↦ s?}` дає часткову функцію. Оскільки `activeRec` є інʼєкцією, жоден інший сеанс `t ≠ s?` не має значення `r!`, тож `r! ∉ ran ({s?} ⩤ activeRec)` і `ran activeRec' ∩ dom closedRecs' = ∅`.
4. *Включення `ran closedRecs' ⊆ dom status'` та `ran cloneRec' ⊆ dom closedRecs'`.* Перше виконується, бо `s? ∈ dom status = dom status'`; друге — бо `cloneRec' = cloneRec` і `dom closedRecs ⊆ dom closedRecs'`.
5. *Кількість закритих записів.* До операції `status s? = running ∈ {ready, running, paused}`, отже `#{ r : dom closedRecs | closedRecs r = s? } = roundNumber s? - 1`. Додавання нової пари `r! ↦ s?` (де `r! ∉ dom closedRecs`) збільшує кількість закритих записів для `s?` до `roundNumber s? = roundNumber' s?`, що відповідає `status' s? = roundFinished ∈ {roundFinished, completed, failed}`. Для `t ≠ s?` множини не змінюються.
6. *Решта рядків інваріанта.* Незмінені змінні й `status' s? = roundFinished ∉ {ready, completed, failed}` зберігають усі інші умови. Інваріант збережено.

**ОД3. Операція `PrepareNextRound` зберігає інваріант.** Нехай передумова `PrepareNextRound` істинна: `s? ∈ dom status`, `status s? = roundFinished`, `s? ∉ goalReached`, `roundNumber s? ≤ cloneLimit (sessionLevel s?)`, `c? ∉ dom cloneRec`.
1. *Існування та єдиність незаклонованого запису `r!`.* За станом `roundFinished` у передісторії інваріант дає `#{ r : dom closedRecs | closedRecs r = s? } = roundNumber s?` і `#{ c : dom cloneRec | closedRecs (cloneRec c) = s? } = roundNumber s? - 1`. Оскільки `cloneRec` є інʼєкцією і `ran cloneRec ⊆ dom closedRecs`, образ множини клонів сеансу `s?` при `cloneRec` є підмножиною його закритих записів потужності `roundNumber s? - 1`. Отже, існує рівно один запис `r! ∈ dom closedRecs` такий, що `closedRecs r! = s?` і `r! ∉ ran cloneRec`.
2. *Інʼєктивність `cloneRec'` і `ran cloneRec' ⊆ dom closedRecs'`.* Оскільки `c? ∉ dom cloneRec` і `r! ∉ ran cloneRec`, пара `c? ↦ r!` не порушує ані функціональності, ані інʼєктивності `cloneRec'`, а `r! ∈ dom closedRecs = dom closedRecs'`.
3. *Домени `activeRec'` і `playthrough'`.* `status s? = roundFinished` і `status' s? = ready` не належать ні `{running, paused}`, ні `{completed}`, тож рівності для `dom activeRec'` і `dom playthrough'` залишаються істинними.
4. *Межі лічильників та інваріант `Ready`.* Із `roundNumber s? ≤ cloneLimit (sessionLevel s?)` випливає `roundNumber' s? = roundNumber s? + 1 ≤ cloneLimit (sessionLevel s?) + 1`. Для такту `currentTick' s? = 0 < minTickLimit ≤ roundTickLimit (sessionLevel s?)`. Стан `status' s? = ready` має `currentTick' s? = 0` та `s? ∉ goalReached = goalReached'` (за передумовою).
5. *Кількість клонів і закритих записів.* Кількість клонів для `s?` зростає з `roundNumber s? - 1` до `roundNumber s? = roundNumber' s? - 1`; кількість закритих записів не змінюється й залишається рівною `roundNumber s? = roundNumber' s? - 1`, що якраз вимагається для `status' s? = ready ∈ {ready, running, paused}`. Для інших сеансів `t ≠ s?` величини не змінюються, бо `closedRecs r! = s?`. Інваріант збережено.

**ОД4. Обчислення передумови операції `PrepareNextRound`.** Відкидання будь-якої з умов передумови операції призводить або до порушення інваріанта нового стану, або до порушення бізнес-правила:

| Умова передумови | Наслідок за її відсутності |
|---|---|
| `s? ∈ dom status` | Вирази `status s?`, `roundNumber s?` і `sessionLevel s?` не визначені; оновлення `status'`, `currentTick'`, `roundNumber'` без `sessionLevel'` порушить рівність `dom sessionLevel = dom status` |
| `status s? = roundFinished` | У `running`/`paused` вихідний елемент `s?` лишиться в `dom activeRec'`, що суперечить `dom activeRec = { s \| status s ∈ {running, paused} }`; у `completed` `s?` лишиться в `dom playthrough'`; у `ready`/`running`/`paused` кількість закритих записів дорівнює кількості клонів, тому запису `r! ∉ ran cloneRec` не існує |
| `s? ∉ goalReached` | Якщо `s? ∈ goalReached`, то після переходу `status' s? = ready` за незмінного `goalReached'` порушиться інваріант `status s = ready ⇒ s ∉ goalReached` і правило П6 (після досягнення цілі сеанс має завершуватися через `CompleteSession`) |
| `roundNumber s? ≤ cloneLimit (sessionLevel s?)` | При `roundNumber s? = cloneLimit (sessionLevel s?) + 1` збільшення номера раунду дало б `cloneLimit + 2`, що прямо порушує інваріант `roundNumber s ≤ cloneLimit (sessionLevel s) + 1` та обмеження П1/П6 |
| `c? ∉ dom cloneRec` | Якщо `c? ∈ dom cloneRec`, обʼєднання `cloneRec ∪ {c? ↦ r!}` припише одному клону два різні записи (бо `r! ∉ ran cloneRec`), зруйнувавши часткову інʼєкцію `cloneRec` |

Усі пʼять умов передумови необхідні: перша, друга, четверта й пʼята захищають структурну коректність і кількісні інваріанти, а `s? ∉ goalReached` поєднує захист інваріанта стану `ready` із бізнес-логікою завершення рівня.

### 3.6. Простежуваність і відповідність діаграмі класів

**Таблиця простежуваності бізнес-правил.**

| Правило | Z-специфікація | VDM-SL | Елемент UML-моделі |
|---|---|---|---|
| П1 | Константи `minTickLimit..maxTickLimit`, `0..maxCloneLimit`; інваріант (рядок 10) | Типи `TickLimit`, `CloneLimit` з `inv`; `inv` стану (рядок 10) | `Level.roundTickLimit`, `Level.cloneLimit`, `GameSession.currentTick`, `GameSession.roundNumber` (Лаб. №2, №4) |
| П2 | Типи `sessionLevel` (`⇸`), `activeRec` (`⤔`), `playthrough` (`⤔`) | `map SessionId to LevelId`, `inmap` для `activeRec` і `playthrough` | Асоціації `runs on`, `o--`, `produces` (Лаб. №2) |
| П3 | Інваріант (рядки 5, 8, 12–14); тип `cloneRec : CLONE ⤔ RECORDING` | `inv` стану (рядки 5, 8, 12–14); `inmap CloneId to RecordingId` | Асоціація `Clone "0..1" -- "1" Recording : replays` (Лаб. №2), діаграма обʼєктів (Лаб. №3) |
| П4 | Передумова і постумова `AdvanceTick`; помилки `AdvanceTickTotal` | `pre`/`post` `AdvanceTick`; збереження `currentTick` | Підстани `Simulating`, `LimitReached`, історія `[H]` (Лаб. №5) |
| П5 | `FinishRound`, `RestartRound`; інваріант стану `ready` (рядок 11) | `FinishRound` з `atomic`; `{s} <-: activeRec` | Переходи `finishRound()`, `restartRound()`, дія входу `Ready` (Лаб. №5), `<<destroy>>` (Лаб. №6) |
| П6 | `PrepareNextRound`; інваріант для `failed` (рядок 16) | `PrepareNextRound`, `remainingRounds`, `pickUnclonedRecording` | Переходи `prepareNextRound()`, `fail()` (Лаб. №5) |
| П7 | Інваріант (рядки 9, 14, 15); `CompleteSession` | `inv` стану (рядки 9, 14, 15); `CompleteSession` | Перехід `complete()`, звʼязок `Playthrough "0..1" -- "1..*" Recording` (Лаб. №2, №5) |

**Відповідність специфікації діаграмі класів.**

| Елемент діаграми класів (Лаб. №2) | Відповідник у специфікації | Коментар |
|---|---|---|
| Клас `Level` (`roundTickLimit`, `cloneLimit`) | Базовий тип `LEVEL`, відображення `roundTickLimit`, `cloneLimit` | Обмежено підінтервали цілих чисел (`TickLimit`, `CloneLimit`, неоднозначність Н1) |
| Клас `GameSession` (`status`, `currentTick`, `roundNumber`) | Базовий тип `SESSION`, змінні `status`, `currentTick`, `roundNumber`, `goalReached` | Узгоджено; `goalReached` введено в стан явно замість зовнішньої примітки Лаб. №5 |
| Перелік `SessionStatus` | Вільний тип `SessionStatus` / `<Ready> \| ... \| <Failed>` | Повний збіг 6 значень; підстани Лаб. №5 визначаються через `currentTick` (Н2) |
| Клас `Recording` (`closed`) | Базовий тип `RECORDING`, пара `activeRec` і `closedRecs` | Розділено незавершений запис (`closed = false`) і множину закритих записів (`closed = true`) |
| Клас `Clone` | Базовий тип `CLONE`, інʼєкція `cloneRec` | Номер раунду та сеанс клона однозначно виводяться через `closedRecs (cloneRec c)` |
| Клас `Playthrough` | Базовий тип `PLAYTHROUGH`, інʼєкція `playthrough` | Описано створення й привʼязку до завершеного сеансу; атрибути публікації лишаються за межами фрагмента |
| `GameSession.start()`, `advanceTick()`, `finishRound()`, `prepareNextRound()`, `restartRound()`, `complete()` | Операції `StartRound`, `AdvanceTick`, `FinishRound`, `PrepareNextRound`, `RestartRound`, `CompleteSession` | Повна відповідність життєвому циклу; уточнено передумови й передачу ідентифікаторів |

**Виявлені розбіжності між формальною специфікацією та UML-моделями (Лаб. 02, 05, 06).**
1. **Необмежений тип `int` для лімітів у `Level` (Лаб. 02).** Діаграма класів задає `roundTickLimit: int` і `cloneLimit: int` без обмежень знака й діапазону, що дозволяє некоректні рівні (`roundTickLimit ≤ 0`, `cloneLimit < 0`). *Рекомендація:* у коді реалізації (Лаб. 11) додати валідацію `roundTickLimit >= 1` та `cloneLimit >= 0` у конструкторі `Level` і зафіксувати інваріант у примітці діаграми класів.
2. **Нерозрізнення відкритого та закритих `Recording` у множинності `GameSession "0..1" o-- "0..*" Recording` (Лаб. 02).** Агрегація показує всі записи сеансу разом, хоча під час активного раунду існує щонайбільше один відкритий запис (`activeRec`, `0..1`), який знищується при `restartRound()`, а закриті записи (`closedRecs`) є незмінними. *Рекомендація:* зафіксувати правило «щонайбільше один запис із `closed = false` на сеанс» як інваріант моделі.
3. **Необмежена множинність `GameSession "1" *-- "0..*" Clone` (Лаб. 02).** Діаграма класів допускає довільну кількість клонів, не повʼязуючи її з `cloneLimit` та `roundNumber`. Формалізація уточнила точний звʼязок `#clones = roundNumber - 1 ≤ cloneLimit`.
4. **Неявний статус `goalReached` у `GameSession` (Лаб. 02 та Лаб. 05).** У Лаб. №5 `goalReached` задано лише приміткою `level.isGoal(player.x, player.y)`, а в Лаб. №2 такого поля чи методу в `GameSession` немає. У специфікації його довелося включити в стан явно, щоб сформулювати передумови `AdvanceTick`, `FinishRound`, `PrepareNextRound` і `CompleteSession`.
5. **Параметри ідентифікаторів при створенні сутностей (Лаб. 02 та Лаб. 06).** У UML-моделях `start()`, `prepareNextRound()` і `complete()` створюють `Recording`, `Clone` і `Playthrough` внутрішньо без передачі ID, тоді як у Z/VDM-SL свіжі ідентифікатори (`r?`, `c?`, `p?`) передаються ззовні з умовою унікальності (`∉ dom` / `∉ ran`). При кодогенерації це відповідатиме фабричному створенню обʼєктів із генерацією `UUID` усередині методів `GameSession`.

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| UC1–UC4 | lab01 | Уточнено формальні передумови та граничні випадки (`cloneLimit = 0`, досягнення цілі на останньому такті) |
| Класи `GameSession`, `Level`, `Recording`, `Clone`, `Playthrough` і перелік `SessionStatus` | lab02, `glossary.md` | Імена класів, атрибутів і операцій збережено без змін; виявлено розбіжності в обмеженнях `int` та `goalReached` (зафіксовано в п. 3.6 для врахування в наступних роботах) |
| Обʼєкти `session1`, `level1`, `clone1`, `recording1` | lab03 | Стан знімка `lab03_objects.puml` (`roundNumber = 2`, `currentTick = 45`, `cloneLimit = 3`, 1 клон, 1 закритий запис) задовольняє всі інваріанти `SimulationState` (зокрема з урахуванням активного запису другого раунду) |
| Цикл тактів, цикл раундів, `roundNumber <= cloneLimit` | lab04 | Правило пріоритету `goalReached` і формулу `cloneLimit + 1` раундів формалізовано в інваріантах і передумовах |
| Стани та переходи `GameSession` | lab05 | Усі 6 станів `SessionStatus` і 6 основних переходів перенесено в Z/VDM-SL; підстани `Simulating`/`LimitReached` виражено через `currentTick < roundTickLimit` та `currentTick = roundTickLimit`; заборонені переходи в `AdvanceTick` оформлено в `AdvanceTickTotal` |
| Порядок `advanceTick()` перед `isGoal()`, `<<create>>`/`<<destroy>>` для `Recording` | lab06 | Підтверджено передумовою `s? ∉ goalReached` в `AdvanceTick` і розділенням `activeRec` / `closedRecs` при `StartRound`, `FinishRound`, `RestartRound` |

## 5. Використання ШІ
Я використав ШІ для перекладу підготовленої Z-схеми у синтаксис VDM-SL та пошуку потенційних неоднозначностей у сформульованих бізнес-правилах. Після аналізу запропонованого варіанта специфікації я виявив і виправив такі помилки:

- у першій версії VDM-SL всередині блоку `atomic (...)` операції `AdvanceTick` було використано умовний оператор `if reached = <GoalYes> then goalReached := ...`, що суперечить синтаксису `atomic` (допускає лише послідовність присвоєнь); я замінив його на присвоєння `goalReached := if ... then ... else ...`;
- у схемі `AdvanceTickTotal` початково помилкові схеми не містили вихідної змінної `newTick!`, через що сигнатури операндів у дизʼюнкції Z не збігалися з `AdvanceTick`; я додав `newTick!` до всіх чотирьох помилкових схем.

Окрім того, я свідомо розділив записи на `activeRec` (`⤔`) і `closedRecs` (`⇸`) замість єдиного відображення з прапорцем, що зробило інваріанти в `StartRound`, `FinishRound` і `RestartRound` значно простішими для доведення.

## 6. Висновки
Формалізовано фрагмент системи «Clone Army» із пʼяти повʼязаних класів у Z-нотації та мовою VDM-SL. Математична структура часткових функцій і часткових інʼєкцій (`⇸`, `⤔`, `inmap`) дала змогу компактно виразити обмеження «один активний запис на сеанс», «один клон на закритий запис» та «одне проходження на завершений сеанс» без зайвих рядків інваріанта. Виконання обовʼязків доведення ОД1–ОД4 підтвердило узгодженість початкового стану, коректність переходів `FinishRound` і `PrepareNextRound` (зокрема існування й єдиність незаклонованого запису) та необхідність кожної умови передумови. Формалізація також виявила три неоднозначності вимог і пʼять розбіжностей із попередніми UML-моделями (необмежені цілі типи лімітів, відсутність явного поля `goalReached` та розмежування відкритих і закритих записів), які враховано для подальшої верифікації в Alloy та кодогенерації.
