# Лабораторна робота №8. Формальна специфікація та верифікація моделі в Alloy

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Формально описати статичну структуру фрагмента системи «Clone Army» та динамічну поведінку класу `GameSession` засобами Alloy 6, підготувати перевірки структурних обмежень, безпеки, досяжності й живучості з припущеннями справедливості, проаналізувати очікувані контрприклади та мутаційний експеримент і зафіксувати виявлені розбіжності з моделями попередніх лабораторних робіт.

## 2. Вихідні дані
Як єдине джерело істини використано акторів та варіанти використання з [lab01_usecase.puml](../lab01/lab01_usecase.puml), класи, переліки й множинності з [lab02_classes.puml](../lab02/lab02_classes.puml) та [словника моделі](../glossary.md), обмеження прикладу з [lab03](../lab03/lab03_report.md), логіку циклів раундів із [lab04_activity.puml](../lab04/lab04_activity.puml), життєвий цикл `GameSession` із [lab05_session_state.puml](../lab05/lab05_session_state.puml), сценарії послідовності з [lab06](../lab06/lab06_report.md) та формальну Z-специфікацію `SimulationState` з [lab07_spec_z.txt](../lab07/lab07_spec_z.txt).

## 3. Виконання роботи

### 3.1. Статична модель (Частина А)
Файл: [lab08_model_static.als](lab08_model_static.als).

Статична модель охоплює 11 конкретних і абстрактних сигнатур (разом із 6 значеннями переліку `SessionStatus`):
- перелік станів `abstract sig SessionStatus {}` з одиничними підсигнатурами `Ready`, `Running`, `Paused`, `RoundFinished`, `Completed`, `Failed`;
- ієрархія акторів `abstract sig Actor {}` з підсигнатурами `Player` і `RegisteredPlayer`;
- абстрактна сутність `abstract sig SimulationEntity {}` із підсигнатурами `PlayerCharacter` та `Clone`;
- доменні класи `Level`, `GameSession`, `Recording`, `TimedCommand`, `Playthrough`, `UserAccount`.

У полях сигнатур використано всі чотири множинності Alloy:
- `one`: `initiator: one Actor`, `status: one SessionStatus`, `level: one Level`, `playerChar: one PlayerCharacter`, `replays: one Recording`, `completedLevel: one Level`, `owner: one RegisteredPlayer`, `roundTickLimit: one Int`, `cloneLimit: one Int`, `tick: one Int`;
- `lone`: `playthrough: lone Playthrough`, `publishedBy: lone UserAccount`;
- `some`: `refersTo: some Recording`;
- `set`: `clones: set Clone`, `recordings: set Recording`, `commands: set TimedCommand`, `designs: set Level`.

Зворотні множинності композицій та асоціацій, які не виражаються одним полем (наприклад, `1` з боку цілого в композиції або `0..1` з боку агрегації), задано окремими фактами (`PlayerCharComposition`, `CloneComposition`, `CommandComposition`, `RecordingAggregation`, `ReplayAtMostOneClone`, `RecordingAtMostOnePlaythrough`, `PlaythroughAtMostOneSession`, `LevelAtMostOneDesigner`, `RegisteredPlayerSingleAccount`). Додатково зафіксовано бізнес-правила з Лаб. 7: допустимі межі лічильників (`LevelAndCommandBounds`), бієктивність між статусом `Completed` і наявністю `Playthrough` (`CompletedSessionHasPlaythrough`), а також збіг рівня проходження з рівнем сеансу (`PlaythroughMatchesSessionLevel`).

Для уникнення порожньої істини визначено два сценарії здійсненності (`MultiCloneSession` та `RegisteredCanPlayAndPublish` з `expect 1`), одну перевірку перетину підсигнатур акторів (`ActorSubtypesOverlap` з `expect 0`) та пʼять тверджень `assert` + `check`.

```alloy
-- Лабораторна робота №8. Частина А: статична модель за діаграмою класів Лаб. 2.
-- Джерела: glossary.md, lab01/lab01_usecase.puml, lab02/lab02_classes.puml.
module lab08_model_static

abstract sig SessionStatus {}
one sig Ready, Running, Paused, RoundFinished, Completed, Failed extends SessionStatus {}

abstract sig Actor {}
sig Player, RegisteredPlayer extends Actor {}

abstract sig SimulationEntity {}
sig PlayerCharacter extends SimulationEntity {}
sig Clone extends SimulationEntity {
  replays: one Recording
}

sig Level {
  roundTickLimit: one Int,
  cloneLimit: one Int
}

sig GameSession {
  initiator: one Actor,
  status: one SessionStatus,
  level: one Level,
  playerChar: one PlayerCharacter,
  clones: set Clone,
  recordings: set Recording,
  playthrough: lone Playthrough
}

sig Recording {
  commands: set TimedCommand
}

sig TimedCommand {
  tick: one Int
}

sig Playthrough {
  completedLevel: one Level,
  refersTo: some Recording,
  publishedBy: lone UserAccount
}

sig UserAccount {
  owner: one RegisteredPlayer,
  designs: set Level
}

-- Зворотні множинності композицій і асоціацій діаграми класів Лаб. 2
fact PlayerCharComposition {
  all p: PlayerCharacter | one playerChar.p
}

fact CloneComposition {
  all c: Clone | one clones.c
}

fact CommandComposition {
  all cmd: TimedCommand | one commands.cmd
}

fact RecordingAggregation {
  all r: Recording | lone recordings.r
}

fact ReplayAtMostOneClone {
  all r: Recording | lone replays.r
}

fact RecordingAtMostOnePlaythrough {
  all r: Recording | lone refersTo.r
}

fact PlaythroughAtMostOneSession {
  all pt: Playthrough | lone playthrough.pt
}

fact LevelAtMostOneDesigner {
  all l: Level | lone designs.l
}

fact RegisteredPlayerSingleAccount {
  all rp: RegisteredPlayer | lone owner.rp
}

-- Бізнес-правила (Лаб. 7, П1, П2, П7)
fact LevelAndCommandBounds {
  all l: Level | l.roundTickLimit >= 1 and l.cloneLimit >= 0
  all cmd: TimedCommand | cmd.tick >= 0
}

fact CompletedSessionHasPlaythrough {
  all s: GameSession | s.status = Completed iff some s.playthrough
}

fact PlaythroughMatchesSessionLevel {
  all s: GameSession | some s.playthrough implies s.playthrough.completedLevel = s.level
}

-- Сценарії здійсненності (перевірка відсутності порожньої істини)
pred MultiCloneSession {
  some s: GameSession | #s.clones = 2 and #s.recordings >= 2 and s.status = Running
}
run MultiCloneSession for 4 expect 1

pred RegisteredCanPlayAndPublish {
  some s: GameSession, rp: RegisteredPlayer, u: UserAccount |
    s.initiator = rp and s.status = Completed and u.owner = rp and s.playthrough.publishedBy = u
}
run RegisteredCanPlayAndPublish for 4 expect 1

-- Перевірка ієрархії акторів (Лаб. 1 vs Лаб. 8)
run ActorSubtypesOverlap {
  some Player & RegisteredPlayer
} for 3 expect 0

-- Структурні твердження
assert CloneUniqueToSession {
  all disj s1, s2: GameSession | no s1.clones & s2.clones
}
check CloneUniqueToSession for 5 expect 0

assert PlayerCharNotShared {
  all disj s1, s2: GameSession | no s1.playerChar & s2.playerChar
}
check PlayerCharNotShared for 5 expect 0

assert PlaythroughNotShared {
  all disj s1, s2: GameSession | no s1.playthrough & s2.playthrough
}
check PlaythroughNotShared for 5 expect 0

-- Виявлення прогалин діаграми класів Лаб. 2
assert CloneReplaysOwnSessionRecording {
  all s: GameSession, c: s.clones | c.replays in s.recordings
}
check CloneReplaysOwnSessionRecording for 3 expect 1

assert PlaythroughRefersToOwnRecordings {
  all s: GameSession | some s.playthrough implies s.playthrough.refersTo in s.recordings
}
check PlaythroughRefersToOwnRecordings for 3 expect 1
```

### 3.2. Аналіз контрприкладів статичної моделі
Твердження `CloneUniqueToSession`, `PlayerCharNotShared` і `PlaythroughNotShared` безпосередньо випливають зі зворотних множинностей композицій та асоціації `produces` (`one clones.c`, `one playerChar.p`, `lone playthrough.pt`), тому контрприкладів не мають (`expect 0`). Натомість три інші перевірки виявляють суттєві структурні питання:

1. **Контрприклад до `CloneReplaysOwnSessionRecording` (`expect 1`).** На діаграмі класів [lab02_classes.puml](../lab02/lab02_classes.puml) сутності `GameSession`, `Clone` та `Recording` утворюють трикутник звʼязків (`GameSession "1" *-- "0..*" Clone`, `GameSession "0..1" o-- "0..*" Recording`, `Clone "0..1" -- "1" Recording : replays`), проте множинності UML самі по собі не вимагають комутативності цього трикутника. У результаті можлива структура, у якій `Clone0` належить `GameSession0`, але посилається на `Recording0`, відсутній серед `GameSession0.recordings` (або належний іншому сеансу). Це дефект моделі Лаб. 2: до класу `GameSession` необхідно додати обмеження OCL `inv: self.clones->forAll(c | self.recordings->includes(c.replays))`.
2. **Контрприклад до `PlaythroughRefersToOwnRecordings` (`expect 1`).** Аналогічна прогалина виникає в трикутнику `GameSession`–`Playthrough`–`Recording`: діаграма класів не забороняє `Playthrough0`, створеному сеансом `GameSession0`, посилатися на запис іншого сеансу. Рішення: додати OCL-інваріант `self.playthrough <> null implies self.playthrough.refersTo->forAll(r | self.recordings->includes(r))`.
3. **Порожній перетин у `ActorSubtypesOverlap` (`expect 0`).** Підсигнатури `Player` і `RegisteredPlayer`, які розширюють `abstract sig Actor`, в Alloy взаємно не перетинаються (`no Player & RegisteredPlayer`). На відміну від діаграми прецедентів Лаб. 1 (`RegisteredPlayer --|> Player`), таке моделювання розмежовує гостьового гравця й автентифікованого гравця як несумісні типи. Це питання до замовника і потребує узгодження звʼязку `UserAccount` із `GameSession` у діаграмі класів.

Файл діаграми контрприкладу: [lab08_counterexample_static.puml](lab08_counterexample_static.puml).

```plantuml
@startuml
' Контрприклад до твердження CloneReplaysOwnSessionRecording (Лаб. 8, Частина А), межа 3
title check CloneReplaysOwnSessionRecording for 3 — контрприклад
skinparam defaultFontName "DejaVu Sans"

object "Player0" as P0 #F1E8FA
object "Level0" as L0 #FBEBDD {
  roundTickLimit = 1
  cloneLimit = 0
}
object "GameSession0" as S0 #E3EEFB {
  status = Ready
  recordings = ∅
}
object "PlayerCharacter0" as PC0 #E9F6E9
object "Clone0" as C0 #FFF4D6
object "Recording0" as R0 #FDE2E2

S0 --> P0 : initiator
S0 --> L0 : level
S0 *-- PC0 : playerChar
S0 *-- C0 : clones
C0 -[#C0392B,bold]-> R0 : <color:#C0392B>replays</color>

legend bottom
  <color:#C0392B>**Порушення:**</color> Clone0 належить GameSession0, але відтворює Recording0,
  якого немає серед GameSession0.recordings (у Лаб. 2 бракує OCL-інваріанта).
endlegend
@enduml
```

### 3.3. Динамічна модель (Частина Б)
Файл: [lab08_model_dynamic.als](lab08_model_dynamic.als).

Динамічна модель Alloy 6 переносить стан `SimulationState` (Лаб. 7) та переходи життєвого циклу `GameSession` (Лаб. 5). Модель містить 8 змінних елементів стану (`var`): `GameSession.status`, `GameSession.currentTick`, `GameSession.roundNumber`, `GameSession.activeRec`, `GameSession.playthrough`, `Recording.closedOf`, `Clone.replays` та змінну підсигнатуру `var sig GoalReached in GameSession {}`. Щоб запобігти переповненню цілих чисел у скінченній перевірці, межі рівнів масштабовано до `1 <= roundTickLimit <= 5` та `0 <= cloneLimit <= 3` за розрядності `4 Int` (`-8..7`, де `plus[3, 1] = 4` не перевищує `7`). Арифметика тактів і номерів раундів використовує функції `plus` та `minus` (оскільки `+` і `-` в Alloy означають обʼєднання та різницю множин).

Операції охоплюють усі девʼять переходів [lab05_session_state.puml](../lab05/lab05_session_state.puml) і порожній крок `stutter`:

| Операція Alloy | Перехід діаграми станів (Лаб. 5) | Схема Z (Лаб. 7) |
|---|---|---|
| `startRound` | `Ready` → `Running` (`start()`) | `StartRound` |
| `advanceTick` | `Simulating` → `Simulating` / `LimitReached` (`advanceTick()`) | `AdvanceTick` |
| `pause` | `Running` → `Paused` (`pause()`) | у Лаб. 7 згадано оглядово |
| `resume` | `Paused` → `[H]` у `Running` (`resume()`) | у Лаб. 7 згадано оглядово |
| `restartRound` | `Running` / `Paused` → `Ready` (`restartRound()`) | `RestartRound` |
| `finishRound` | `Running` → `RoundFinished` (`finishRound()`) | `FinishRound` |
| `prepareNextRound` | `RoundFinished` → `Ready` (`prepareNextRound()`) | `PrepareNextRound` |
| `complete` | `RoundFinished` → `Completed` (`complete()`) | `CompleteSession` |
| `fail` | `RoundFinished` → `Failed` (`fail()`) | у Лаб. 7 згадано оглядово |
| `stutter` | збереження поточного стану без змін (нескінченність трас) | — |

Предикат `Invariant` містить 14 конʼюнктивних умов, що відтворюють усі інваріанти `SimulationState` (інʼєктивність `activeRec`, `replays`, `playthrough`; тотожності доменів; неперетинність активних і закритих записів; межі `currentTick` і `roundNumber`; рівності для кількості клонів `roundNumber - 1` та закритих записів до й після `finishRound`; умови для `Ready`, `Completed`, `Failed`).

```alloy
-- Лабораторна робота №8. Частина Б: динамічна модель GameSession (Alloy 6).
-- Джерела: lab05/lab05_session_state.puml, lab07/lab07_spec_z.txt.
module lab08_model_dynamic

abstract sig SessionStatus {}
one sig Ready, Running, Paused, RoundFinished, Completed, Failed extends SessionStatus {}

sig Level {
  roundTickLimit: one Int,
  cloneLimit: one Int
}

sig Recording {
  var closedOf: lone GameSession
}

sig Clone {
  var replays: lone Recording
}

sig Playthrough {}

sig GameSession {
  level: one Level,
  var status: one SessionStatus,
  var currentTick: one Int,
  var roundNumber: one Int,
  var activeRec: lone Recording,
  var playthrough: lone Playthrough
}

var sig GoalReached in GameSession {}

fact LevelBounds {
  all l: Level |
    l.roundTickLimit >= 1 and l.roundTickLimit <= 5 and
    l.cloneLimit >= 0 and l.cloneLimit <= 3
}

-- Початковий стан: усі сеанси готові до першого раунду
fact Init {
  all s: GameSession |
    s.status = Ready and
    s.currentTick = 0 and
    s.roundNumber = 1 and
    no s.activeRec and
    no s.playthrough
  no GoalReached
  no closedOf
  no replays
}

-- Інваріант зі схеми SimulationState (Лаб. 7)
pred Invariant {
  all r: Recording | lone activeRec.r
  all r: Recording | lone replays.r
  all p: Playthrough | lone playthrough.p
  all s: GameSession | (some s.activeRec) iff s.status in (Running + Paused)
  no GameSession.activeRec & closedOf.GameSession
  Clone.replays in closedOf.GameSession
  all s: GameSession | (some s.playthrough) iff s.status = Completed
  all s: GameSession |
    s.currentTick >= 0 and s.currentTick <= s.level.roundTickLimit and
    s.roundNumber >= 1 and s.roundNumber <= plus[s.level.cloneLimit, 1]
  all s: GameSession | s.status = Ready implies (s.currentTick = 0 and s not in GoalReached)
  all s: GameSession | #{ c: Clone | c.replays.closedOf = s } = minus[s.roundNumber, 1]
  all s: GameSession | s.status in (Ready + Running + Paused) implies
    #{ r: Recording | r.closedOf = s } = minus[s.roundNumber, 1]
  all s: GameSession | s.status in (RoundFinished + Completed + Failed) implies
    #{ r: Recording | r.closedOf = s } = s.roundNumber
  all s: GameSession | s.status = Completed implies s in GoalReached
  all s: GameSession | s.status = Failed implies
    (s not in GoalReached and s.roundNumber > s.level.cloneLimit)
}

-- Операції (переходи діаграми станів Лаб. 5 і схеми Z Лаб. 7)
pred startRound[s: GameSession, r: Recording] {
  s.status = Ready
  no activeRec.r and no r.closedOf
  status' = status ++ s -> Running
  activeRec' = activeRec + s -> r
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred advanceTick[s: GameSession] {
  s.status = Running
  s not in GoalReached
  s.currentTick < s.level.roundTickLimit
  currentTick' = currentTick ++ s -> plus[s.currentTick, 1]
  (GoalReached' = GoalReached + s or GoalReached' = GoalReached)
  status' = status
  roundNumber' = roundNumber
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred pause[s: GameSession] {
  s.status = Running
  status' = status ++ s -> Paused
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred resume[s: GameSession] {
  s.status = Paused
  status' = status ++ s -> Running
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred restartRound[s: GameSession] {
  s.status in (Running + Paused)
  status' = status ++ s -> Ready
  currentTick' = currentTick ++ s -> 0
  GoalReached' = GoalReached - s
  activeRec' = activeRec - s -> s.activeRec
  roundNumber' = roundNumber
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred finishRound[s: GameSession] {
  s.status = Running
  s in GoalReached or s.currentTick = s.level.roundTickLimit
  status' = status ++ s -> RoundFinished
  closedOf' = closedOf + s.activeRec -> s
  activeRec' = activeRec - s -> s.activeRec
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  replays' = replays
  playthrough' = playthrough
}

pred prepareNextRound[s: GameSession, c: Clone] {
  s.status = RoundFinished
  s not in GoalReached
  s.roundNumber <= s.level.cloneLimit
  no c.replays
  some r: Recording | r.closedOf = s and no replays.r and replays' = replays + c -> r
  status' = status ++ s -> Ready
  currentTick' = currentTick ++ s -> 0
  roundNumber' = roundNumber ++ s -> plus[s.roundNumber, 1]
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  playthrough' = playthrough
}

pred complete[s: GameSession, p: Playthrough] {
  s.status = RoundFinished
  s in GoalReached
  no playthrough.p
  status' = status ++ s -> Completed
  playthrough' = playthrough + s -> p
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
}

pred fail[s: GameSession] {
  s.status = RoundFinished
  s not in GoalReached
  s.roundNumber > s.level.cloneLimit
  status' = status ++ s -> Failed
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred stutter {
  status' = status
  currentTick' = currentTick
  roundNumber' = roundNumber
  GoalReached' = GoalReached
  activeRec' = activeRec
  closedOf' = closedOf
  replays' = replays
  playthrough' = playthrough
}

pred Step {
  stutter
  or (some s: GameSession, r: Recording | startRound[s, r])
  or (some s: GameSession | advanceTick[s] or pause[s] or resume[s]
        or restartRound[s] or finishRound[s] or fail[s])
  or (some s: GameSession, c: Clone | prepareNextRound[s, c])
  or (some s: GameSession, p: Playthrough | complete[s, p])
}

fact Transitions {
  always Step
}

-- В1. Безпека: збереження інваріанта SimulationState (Лаб. 7)
assert Safety {
  always Invariant
}
check Safety for 2 but 4 Int, 8 steps expect 0

-- В2. Досяжність усіх 6 станів SessionStatus
run ReachAllStatuses {
  all st: SessionStatus | eventually some s: GameSession | s.status = st
} for 2 but 4 Int, 11 steps expect 1

-- В3. Повний сценарій: перемога з використанням щонайменше одного клона
run CompleteWithClone {
  some s: GameSession | eventually (
    s.status = Completed and some c: Clone | c.replays.closedOf = s
  )
} for 2 but 4 Int, 9 steps expect 1

-- В4. Живучість без припущень справедливості
assert LivenessRaw {
  all s: GameSession | always (s.status = Running implies eventually s.status in (Completed + Failed))
}
check LivenessRaw for 2 but 4 Int, 8 steps expect 1

-- В5. Живучість за припущень справедливості оточення
pred Fairness {
  all s: GameSession | always ((s.status in (Running + Paused)) implies eventually (s.status not in (Running + Paused)))
  all s: GameSession | always (s.status = RoundFinished implies eventually s.status != RoundFinished)
  all s: GameSession | always ((s.status = Ready and (once (s.status = Running))) implies eventually s.status = Running)
}

assert LivenessWithFairness {
  Fairness implies
    (all s: GameSession | always (s.status = Running implies eventually s.status in (Completed + Failed)))
}
check LivenessWithFairness for 2 but 4 Int, 8 steps expect 1

-- В6. Живучість із бізнес-правилом обмежених перезапусків
pred BoundedRestarts {
  all s: GameSession | always (s.status = Running implies eventually s.status = RoundFinished)
}

assert LivenessWithRule {
  (Fairness and BoundedRestarts) implies
    (all s: GameSession | always (s.status = Running implies eventually s.status in (Completed + Failed)))
}
check LivenessWithRule for 2 but 4 Int, 8 steps expect 0
```

### 3.4. Аналіз безпеки, досяжності, живучості та мутаційний експеримент

**Безпека (`Safety`) і досяжність (`ReachAllStatuses`, `CompleteWithClone`).** Перевірка `Safety` узагальнює обовʼязки доведення Лаб. 7 (ОД1–ОД3) на всі 9 операцій та довільні переплітання кількох сеансів. Оскільки жодна з операцій не створює порожньої моделі, команди `ReachAllStatuses` (2 сеанси: `GameSession$1` досягає `Completed`, а `GameSession$0` через `Paused` доходить до `Failed` за 11 станів) та `CompleteWithClone` (сеанс проходить 2 раунди з клоном `Clone$0` за 9 станів) підтверджують відсутність «мертвих» станів і порожньої істини.

**Аналіз живучості (`LivenessRaw`, `LivenessWithFairness`, `LivenessWithRule`).**
1. Без припущень щодо оточення твердження `LivenessRaw` має тривіальний контрприклад: сеанс переходить у `Running`, після чого траса виконує нескінченний крок `stutter` (або нескінченно залишається в `Paused`).
2. Додано предикат `Fairness`, що фіксує три реалістичні припущення про оточення:
   - **Ф1** (`always ((s.status in (Running + Paused)) implies eventually (s.status not in (Running + Paused)))`): гравець не тримає сеанс на паузі нескінченно й не чергує `pause`/`resume` без кінця, а системний таймер доводить раунд до виходу з активного виконання (`RoundFinished` або `Ready`).
   - **Ф2** (`always (s.status = RoundFinished implies eventually s.status != RoundFinished)`): після завершення раунду система виконує перехід вибору результату (`prepareNextRound`, `complete` або `fail`).
   - **Ф3** (`always ((s.status = Ready and (once (s.status = Running))) implies eventually s.status = Running)`): якщо гравець уже розпочинав сеанс і повернувся у `Ready` (після `prepareNextRound` або `restartRound`), він знову запускає раунд замість бездіяльності.
3. За `Fairness` цикли всередині `{Running, Paused}` неможливі, а перехід `RoundFinished` → `Ready` (`prepareNextRound`) збільшує `roundNumber` і може виконатися не більше `cloneLimit` разів. Однак аналіз виявляє нетривіальну трасу-«ласо» для `LivenessWithFairness`: сеанс безкінечно циклічно перезапускає поточний раунд (`startRound` → `restartRound` → `startRound` → …), задовольняючи всі припущення Ф1–Ф3 і ніколи не завершуючись у `Completed` або `Failed`. Така сама прогалина наявна на діаграмі діяльності [lab04_activity.puml](../lab04/lab04_activity.puml), де цикл із перезапуском не обмежено.
4. Додавання бізнес-правила `BoundedRestarts` (`always (s.status = Running implies eventually s.status = RoundFinished)` — після скінченної кількості перезапусків раунд доводиться до `RoundFinished`) виключає нескінченні перезапуски. Тоді `roundNumber` не може зростати безмежно через інваріант `roundNumber <= cloneLimit + 1`, отже будь-який активний сеанс гарантовано досягає `Completed` або `Failed` (`LivenessWithRule`, `expect 0`).

Файл діаграми контрприкладу живучості: [lab08_counterexample_liveness.puml](lab08_counterexample_liveness.puml).

```plantuml
@startuml
' Контрприклад до перевірки LivenessWithFairness (Лаб. 8, В5)
' Траса-«ласо»: стан 0 — передісторія, стани 1–2 повторюються нескінченно
title check LivenessWithFairness — траса-контрприклад (ласо)
skinparam defaultFontName "DejaVu Sans"
hide empty description
skinparam state {
  BackgroundColor #F5F9FF
  BorderColor #2F6DB5
}

state "Стан 0" as S0 : GameSession0.status = Ready\nroundNumber = 1, currentTick = 0\nactiveRec = ∅
state "Стан 1 (початок циклу)" as S1 #FFF4D6 : GameSession0.status = Running\nroundNumber = 1, currentTick = 0\nactiveRec = Recording0
state "Стан 2" as S2 #FFF4D6 : GameSession0.status = Ready\nroundNumber = 1, currentTick = 0\nactiveRec = ∅

[*] --> S0
S0 --> S1 : startRound[GameSession0, Recording0]
S1 -[#C0392B,bold]-> S2 : <color:#C0392B>**restartRound[GameSession0]**</color>
S2 -[#C0392B,bold]-> S1 : <color:#C0392B>**startRound[GameSession0, Recording0]** — повтор без кінця</color>

note bottom of S2
  Усі припущення справедливості виконуються:
  сеанс не зависає в Running/Paused і щоразу знову
  стартує з Ready, але ніколи не досягає Completed або Failed.
end note
@enduml
```

**Мутаційний експеримент.** Для перевірки чутливості інваріанта `Safety` проведено реальну мутацію операції `prepareNextRound[s: GameSession, c: Clone]` у [lab08_model_dynamic.als](lab08_model_dynamic.als): тимчасово закоментовано охоронну умову `s.roundNumber <= s.level.cloneLimit` та запущено команду `java -jar /tmp/alloy.jar exec -c Safety -f -o /tmp/alloy_out/mutation lab08/lab08_model_dynamic.als` у Alloy Analyzer 6.2.0 (SAT4J). Перевірка одразу завершилася виявленням контрприкладу (`00. check Safety 0 1/1 SAT expects=0`, тривалість розвʼязання `836 ms`, довжина траси `5` станів, цикл у стані `4`):

```text
00. check Safety                   0         1/1     SAT expects=0
Error
  0. 'Check Safety for 2 but 4 int 8 steps expect 0' was satisfied against expectation
```

Реальна траса-контрприклад із `receipt.json` для `GameSession$1` на рівні `Level$0` (`cloneLimit = 0`, `roundTickLimit = 1`, водночас `GameSession$0` залишається в `Ready` на `Level$1`):

| Стан | Операція | Стан `GameSession$1` після переходу |
|---|---|---|
| 0 (Init) | — | `status = Ready$0`, `roundNumber = 1`, `currentTick = 0`, `activeRec = ∅` |
| 1 | `startRound[GameSession$1, Recording$0]` | `status = Running$0`, `roundNumber = 1`, `currentTick = 0`, `activeRec = {Recording$0}` |
| 2 | `advanceTick[GameSession$1]` | `status = Running$0`, `roundNumber = 1`, `currentTick = 1`, `activeRec = {Recording$0}` |
| 3 | `finishRound[GameSession$1]` | `status = RoundFinished$0`, `roundNumber = 1`, `currentTick = 1`, `activeRec = ∅` |
| 4 (loop 4) | `prepareNextRound[GameSession$1, Clone$0]` | `status = Ready$0`, `currentTick = 0`, **`roundNumber = 2 > cloneLimit + 1 = 1`** (порушення `Invariant`) |

Після фіксації траси охоронну умову `s.roundNumber <= s.level.cloneLimit` негайно відновлено, і повторний запуск `check Safety` підтвердив повернення моделі до валідного стану (`00. check Safety 0 UNSAT`). Експеримент підтверджує висновок обовʼязку доведення ОД4 з Лаб. 7 і доводить, що перевірка `Safety` реально контролює коректність охоронних умов переходів.

### 3.5. Таблиця результатів перевірок

Усі 14 команд статичної й динамічної моделей виконано в Alloy Analyzer 6.2.0 (розвʼязувач SAT4J, `bitwidth = 4`); сумарний час послідовного прогону обох файлів становив `34 s`. Усі фактичні результати (`SAT` / `UNSAT`) повністю збіглися з очікуваннями `expect`.

Реальний консольний вивід Alloy Analyzer 6.2.0 для Частини А (`lab08_model_static.als`):

```text
00. run   MultiCloneSession        0         1/1     SAT
01. run   RegisteredCanPlayAndPublish     0         1/1     SAT
02. run   ActorSubtypesOverlap     0       UNSAT
03. check CloneUniqueToSession     0       UNSAT
04. check PlayerCharNotShared      0       UNSAT
05. check PlaythroughNotShared     0       UNSAT
06. check CloneReplaysOwnSessionRecording     0         1/1     SAT
07. check PlaythroughRefersToOwnRecordings     0         1/1     SAT
Warning
  0. line 116, column 15 (116,15), filename=/home/maksym/mapz/lab08/lab08_model_static.als & is irrelevant because the two subexpressions are always disjoint.
Left type = {this/Player}
Right type = {this/RegisteredPlayer}
```

Реальний консольний вивід Alloy Analyzer 6.2.0 для Частини Б (`lab08_model_dynamic.als`):

```text
00. check Safety                   0       UNSAT
01. run   ReachAllStatuses         0         1/1     SAT
02. run   CompleteWithClone        0         1/1     SAT
03. check LivenessRaw              0         1/1     SAT
04. check LivenessWithFairness     0         1/1     SAT
05. check LivenessWithRule         0       UNSAT
```

| № | Частина | Команда | Вид перевірки | Межа | Фактичний результат (Alloy 6.2.0) | Висновок |
|---|---|---|---|---|---|---|
| 1 | А | `run MultiCloneSession` | Здійсненність | `4` | `SAT` (`1/1`, `210 ms`, `expect 1`) | Факти статичної моделі несуперечливі |
| 2 | А | `run RegisteredCanPlayAndPublish` | Здійсненність | `4` | `SAT` (`1/1`, `65 ms`, `expect 1`) | Повний шлях від сеансу до публікації можливий |
| 3 | А | `run ActorSubtypesOverlap` | Валідація ієрархії | `3` | `UNSAT` (`expect 0`) | `Player` і `RegisteredPlayer` не перетинаються |
| 4 | А | `check CloneUniqueToSession` | Структурна | `5` | `UNSAT` (`expect 0`) | Композиція клонів задана коректно |
| 5 | А | `check PlayerCharNotShared` | Структурна | `5` | `UNSAT` (`expect 0`) | Композиція `PlayerCharacter` задана коректно |
| 6 | А | `check PlaythroughNotShared` | Структурна | `5` | `UNSAT` (`expect 0`) | `Playthrough` належить щонайбільше одному сеансу |
| 7 | А | `check CloneReplaysOwnSessionRecording` | Структурна | `3` | **`SAT` (`1/1`, `23 ms`, `expect 1`)** | Клон може посилатися на чужий запис (дефект Лаб. 2) |
| 8 | А | `check PlaythroughRefersToOwnRecordings` | Структурна | `3` | **`SAT` (`1/1`, `27 ms`, `expect 1`)** | `Playthrough` може посилатися на чужі записи (дефект Лаб. 2) |
| 9 | Б | `check Safety` | Безпека | `2 but 4 Int, 8 steps` | `UNSAT` (`expect 0`) | Усі 9 операцій зберігають інваріант Лаб. 7 |
| 10 | Б | `run ReachAllStatuses` | Досяжність | `2 but 4 Int, 11 steps` | `SAT` (`1/1`, `2649 ms`, `expect 1`) | Усі 6 станів `SessionStatus` досяжні |
| 11 | Б | `run CompleteWithClone` | Здійсненність сценарію | `2 but 4 Int, 9 steps` | `SAT` (`1/1`, `1444 ms`, `expect 1`) | Можливе повне проходження рівня з клоном |
| 12 | Б | `check LivenessRaw` | Живучість | `2 but 4 Int, 8 steps` | **`SAT` (`1/1`, `41 ms`, `expect 1`)** | Можливе нескінченне `stutter` або пауза |
| 13 | Б | `check LivenessWithFairness` | Живучість (Ф1–Ф3) | `2 but 4 Int, 8 steps` | **`SAT` (`1/1`, `69 ms`, `expect 1`)** | Нескінченний цикл `restartRound()` (ласо, 2 стани) |
| 14 | Б | `check LivenessWithRule` | Живучість із правилом | `2 but 4 Int, 8 steps` | `UNSAT` (`expect 0`) | За умови `BoundedRestarts` сеанс завжди завершується |

### 3.6. Таблиця узгодженості моделей

| № | Розбіжність | Де виявлено | Тип | Спосіб усунення |
|---|---|---|---|---|
| Р1 | Діаграма класів не обмежує трикутники `GameSession`–`Clone`–`Recording` та `GameSession`–`Playthrough`–`Recording`, допускаючи перехресні посилання між різними сеансами | Частина А (`CloneReplaysOwnSessionRecording`, `PlaythroughRefersToOwnRecordings`), Лаб. 2 | Дефект моделі (Лаб. 2) | Додати OCL-інваріанти до `GameSession` щодо належності записів клонів і проходження множині `self.recordings` |
| Р2 | У Лаб. 1 `RegisteredPlayer --|> Player`, а в Лаб. 2 відсутній звʼязок між `UserAccount` і `GameSession`; при моделюванні через `abstract sig Actor` підтипи `Player` і `RegisteredPlayer` є неперетинними | Частина А (`ActorSubtypesOverlap`), Лаб. 1, Лаб. 2 | Питання до замовника / дефект Лаб. 2 | Уточнити модель авторизації в сеансі та додати асоціацію `GameSession "0..*" -- "0..1" UserAccount` або успадкування ролей |
| Р3 | Цикл перезапуску раунду (`restartRound()`) на діаграмах Лаб. 4 і Лаб. 5 не обмежений за кількістю повторів, тому завершення активного сеансу не гарантується без додаткового бізнес-правила | Частина Б (`LivenessWithFairness`), Лаб. 4, Лаб. 5 | Питання до замовника / дефект вимог | Погодити з замовником обмеження перезапусків або політику сесії та оновити специфікацію UC4, Лаб. 4 і Лаб. 5 |
| Р4 | На діаграмі діяльності Лаб. 4 умову циклу раундів подано як `roundNumber <= cloneLimit`, що без контексту інкременту суперечить діапазону `1..cloneLimit + 1` (коли раунд 1 проходить без клонів) | Лаб. 4 проти Лаб. 7 і Лаб. 8 (`Invariant`) | Дефект моделі (Лаб. 4) | Уточнити формулювання умови на діаграмі діяльності як перевірку можливості створення нового клона перед `roundNumber++` |
| Р5 | У сценарії А Лаб. 6 обʼєкт `Recording` створюється в `start()` і знищується (`<<destroy>>`) у `restartRound()`, тоді як у Лаб. 7 і Лаб. 8 записи моделюються через пул наявних атомів і відношення `activeRec`/`closedOf` | Лаб. 6 проти Лаб. 7, Лаб. 8 | Свідоме спрощення (Лаб. 7, 8) | Зберегти динамічне створення та знищення екземплярів `Recording` під час обʼєктно-орієнтованої реалізації в Лаб. 11 |
| Р6 | Ліміти рівня у Лаб. 7 задано як `1..3600` та `0..10`, але в динамічній моделі Лаб. 8 звужено до `1..5` і `0..3` у межах `4 Int` (`-8..7`) | Лаб. 7 проти Лаб. 8 (`LevelBounds`) | Свідоме спрощення (Лаб. 8) | Перевірку повних інтервалів `1..3600` та `0..10` забезпечити валідацією в конструкторі `Level` у коді Java (Лаб. 11) |

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| Актори `Player`, `RegisteredPlayer` та варіанти використання UC1–UC8 | lab01 | Залучено до статичної моделі (`Actor`); виявлено розбіжність між успадкуванням у Лаб. 1 і неперетинністю підсигнатур |
| Класи `GameSession`, `Level`, `PlayerCharacter`, `Clone`, `Recording`, `TimedCommand`, `Playthrough`, `UserAccount`, `SessionStatus` | lab02, `glossary.md` | Імена класів, полів і переліку перенесено без змін; виявлено відсутність OCL-інваріантів трикутника `Clone`/`Playthrough`–`Recording` |
| Діаграма обʼєктів (`session1`, `level1`, `clone1`, `recording1`) | lab03 | Конкретний знімок відповідає допустимому екземпляру статичної моделі та перехідному стану динамічної моделі |
| Цикл раундів і цикл перезапусків | lab04 | Необмежений повтор `restartRound()` підтверджено як джерело порушення живучості (`LivenessWithFairness`) |
| Стани та переходи `GameSession` | lab05 | Усі 6 станів та всі 9 переходів реалізовано як операції Alloy 6 із повними умовами рамки |
| Сценарій А (`start()`, `advanceTick()`, `restartRound()`, `finishRound()`, `prepareNextRound()`, `complete()`, `fail()`) | lab06 | Порядок викликів узгоджено з передумовами операцій; життєвий цикл `Recording` спрощено до перенесення між `activeRec` і `closedOf` |
| Схема `SimulationState` та операції Z | lab07 | Усі 14 умов інваріанта перенесено до `Invariant`, а межі лімітів масштабовано під `4 Int` для перевірки в Alloy |

## 5. Використання ШІ
Я використав ШІ для перекладу структури діаграми класів у сигнатури Alloy, формування каркаса операцій Alloy 6 з умовами рамки та підготовки початкових діаграм контрприкладів у PlantUML. Під час ручної перевірки сформованих файлів я вніс такі уточнення:

- у динамічній моделі початковий варіант арифметики лічильників використовував `+` і `-` замість функцій `plus` та `minus`, що в Alloy означає операції над множинами, а не над цілими числами `Int`; я замінив ці вирази на `plus[..., 1]` і `minus[..., 1]` та додав межу `4 Int`;
- у першій версії бізнес-правила `BoundedRestarts` умова мала вигляд `always eventually Running implies eventually RoundFinished`, що не забороняло нескінченних перезапусків у другому раунді після одноразового завершення першого раунду; я посилив правило до `always (s.status = Running implies eventually s.status = RoundFinished)`.

Синтаксис обох PlantUML-діаграм я перевірив локально командою `plantuml -checkonly`, точність ідентифікаторів звірив зі словником моделі, а всі 14 команд і мутаційний експеримент верифікував у Alloy Analyzer 6.2.0.

## 6. Висновки
Створено статичну й динамічну формальні моделі фрагмента системи «Clone Army» мовою Alloy 6 та повністю верифіковано їх у Alloy Analyzer 6.2.0 (SAT4J). Статична модель охоплює 11 сигнатур із усіма чотирма множинностями, зворотніми множинностями композицій і бізнес-правилами; аналіз тверджень виявив два дефекти діаграми класів Лаб. 2 щодо звʼязків `Clone` і `Playthrough` із записами інших сеансів, а також розбіжність у моделюванні ієрархії `Actor`. Динамічна модель перенесла всі 9 переходів `GameSession` (Лаб. 5) і 14 умов інваріанта `SimulationState` (Лаб. 7), що дало змогу формалізувати й підтвердити перевірку безпеки (`Safety` — `UNSAT`), досяжність усіх станів (`ReachAllStatuses`, `CompleteWithClone` — `SAT`), три припущення справедливості для живучості з правилом `BoundedRestarts` (`LivenessWithRule` — `UNSAT`), а також підтвердити чутливість інваріанта реальним мутаційним експериментом (`836 ms`, траса з 5 станів).
