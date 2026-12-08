# Лабораторна робота №6. Побудова діаграм послідовності для ключових сценаріїв системи

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Змоделювати взаємодію акторів і обʼєктів предметної області для ключових сценаріїв системи за допомогою діаграм послідовності, застосувати комбіновані фрагменти й перевірити узгодженість повідомлень із моделлю класів та діаграмою станів.

## 2. Вихідні дані
Варіанти використання UC1–UC4, UC6–UC8 та актори `Player`, `RegisteredPlayer` ([lab01](../lab01/lab01_report.md)); класи, переліки й сигнатури операцій з [lab02_classes.puml](../lab02/lab02_classes.puml) і [словника моделі](../glossary.md); імена екземплярів і межі компонентів із [lab03](../lab03/lab03_report.md); логіка кроків UC1 з [lab04](../lab04/lab04_report.md); життєвий цикл `GameSession` із [lab05_session_state.puml](../lab05/lab05_session_state.puml).

## 3. Виконання роботи

### 3.1. Вибір сценаріїв та учасників
Обрано два сценарії, які доповнюють один одного: сценарій ігрової симуляції в реальному часі (UC1–UC4) та сценарій серверної перевірки й публікації проходження (UC8, UC6, UC7).

| Аспект | Сценарій А: проходження рівня з клоном і записом команд | Сценарій Б: публікація проходження та перевірка детермінованості |
|---|---|---|
| Ініціатор і межі | Актор `Player`; від запуску першого раунду до завершення сеансу (`playthrough1`, `failed`) або перезапуску (`ready`) | Актор `RegisteredPlayer`; від опційного входу (`signIn`) та запиту публікації (`publish`) до повернення результату |
| Учасники | `Player`, `session1 : GameSession`, `level1 : Level`, `player1 : PlayerCharacter`, `recording1 : Recording`, `clone1 : Clone`, `recording2 : Recording`, `playthrough1 : Playthrough` | `RegisteredPlayer`, `account1 : UserAccount`, `playthrough1 : Playthrough`, `level1 : Level`, `recording1 : Recording`, `cmd1 : TimedCommand` |
| Комбіновані фрагменти та `ref` | `ref` (такти 1-го раунду), `par` (скидання позицій), `loop` (такти 2-го раунду), `opt` (ввід гравця, дії клона, пауза), `alt` (результат раунду) | `opt` (автентифікація, команда на поточному такті), `ref` (потік UC7), `loop` (повторний прогін тактів), `alt` (результат перевірки контрольної суми й доступність сервера) |
| Створення та знищення | `clone1 : Clone` (`<<create>>`), `recording2 : Recording` (`<<create>>` та `<<destroy>>` при перезапуску), `playthrough1 : Playthrough` (`<<create>>`) | Тимчасових обʼєктів не створюється; використовується наявний `recording1` і його `cmd1` |

### 3.2. Діаграма послідовності, сценарій А
Файл: [lab06_sequence_a.puml](lab06_sequence_a.puml)

```plantuml
@startuml
title Сценарій А: проходження рівня з клоном і записом команд (UC1–UC4)
skinparam sequenceMessageAlign center

actor "Player" as Player
participant "session1 : GameSession" as Session
participant "level1 : Level" as Level
participant "player1 : PlayerCharacter" as Char
participant "recording1 : Recording" as Rec1
participant "clone1 : Clone" as Clone1
participant "recording2 : Recording" as Rec2
participant "playthrough1 : Playthrough" as Play

Player -> Session : start()
activate Session
ref over Session, Char, Rec1 : Виконання тактів раунду 1 до ліміту часу (UC1, UC2)
Session -> Session : finishRound()
Session -> Rec1 : close()
activate Rec1
Rec1 --> Session : void
deactivate Rec1
Session -> Session : prepareNextRound()
create Clone1
Session -> Clone1 : <<create>>
par
  Session -> Char : resetTo(startX, startY)
  activate Char
  Char --> Session : void
  deactivate Char
else
  Session -> Clone1 : resetTo(startX, startY)
  activate Clone1
  Clone1 --> Session : void
  deactivate Clone1
end
Session --> Player : ready
deactivate Session

Player -> Session : start()
activate Session
create Rec2
Session -> Rec2 : <<create>>
loop !goalReached and currentTick < roundTickLimit
  Session -> Session : advanceTick()
  opt гравець подає команду керування (UC2)
    Session -> Char : readInput(action, currentTick)
    activate Char
    Char --> Session : command : TimedCommand
    deactivate Char
    Session -> Rec2 : addCommand(currentTick, action)
    activate Rec2
    Rec2 --> Session : void
    deactivate Rec2
  end
  Session -> Rec1 : commandsAt(currentTick)
  activate Rec1
  Rec1 --> Session : cloneCommands : List<TimedCommand>
  deactivate Rec1
  Session -> Clone1 : hasFinished()
  activate Clone1
  Clone1 --> Session : finished : boolean
  deactivate Clone1
  opt !finished (UC3)
    Session -> Clone1 : applyCommand(command)
    activate Clone1
    Clone1 --> Session : void
    deactivate Clone1
    Session -> Clone1 : step(currentTick)
    activate Clone1
    Clone1 --> Session : void
    deactivate Clone1
  end
  Session -> Char : step(currentTick)
  activate Char
  Char --> Session : void
  deactivate Char
  Session -> Level : isGoal(x, y)
  activate Level
  Level --> Session : goalReached : boolean
  deactivate Level
  opt гравець призупиняє симуляцію
    Player ->> Session : pause()
    Player ->> Session : resume()
  end
end

alt goalReached == true
  Session -> Session : finishRound()
  Session -> Rec2 : close()
  activate Rec2
  Rec2 --> Session : void
  deactivate Rec2
  Session -> Session : complete()
  create Play
  Session -> Play : <<create>>
  Session --> Player : playthrough1
else !goalReached and roundNumber > cloneLimit
  Session -> Session : finishRound()
  Session -> Rec2 : close()
  activate Rec2
  Rec2 --> Session : void
  deactivate Rec2
  Session -> Session : fail()
  Session --> Player : failed
else гравець перезапускає раунд (UC4)
  Player ->> Session : restartRound()
  Session -> Rec2 : <<destroy>>
  destroy Rec2
  Session --> Player : ready
end
deactivate Session
@enduml
```

**Як читати діаграму.** Актор `Player` запускає перший раунд викликом `start()`. Основний потік тактів першого раунду винесено у фрагмент `ref`, щоб уникнути дублювання циклу. Після вичерпання ліміту часу `session1` самовикликом `finishRound()` закриває `recording1` через пакетну операцію `close()`, а далі самовикликом `prepareNextRound()` створює `clone1`. Скидання координат `player1` і `clone1` за допомогою `resetTo(startX, startY)` незалежне для двох сутностей, тому його подано у фрагменті `par`.

У другому раунді `session1` створює новий обʼєкт `recording2` і входить у цикл тактів. Спочатку виконується самовиклик `advanceTick()`, оскільки ця операція допустима лише до досягнення цілі. За наявності вводу `player1` читає команду через `readInput`, а `recording2` фіксує її викликом `addCommand`. Далі `recording1` повертає команди клона (`commandsAt`), якщо `clone1.hasFinished()` повертає `false`, клон застосовує команду (`applyCommand`) і робить крок (`step`). Після кроку `player1` і перевірки `level1.isGoal(x, y)` гравець може асинхронно призупинити й відновити гру (`pause()`, `resume()`). Наприкінці фрагмент `alt` розрізняє три результати: перемогу (`complete()` створює `playthrough1`), поразку за перевищення ліміту клонів (`fail()`) або асинхронну команду перезапуску `restartRound()`, яка знищує незавершений `recording2`.

### 3.3. Діаграма послідовності, сценарій Б
Файл: [lab06_sequence_b.puml](lab06_sequence_b.puml)

```plantuml
@startuml
title Сценарій Б: публікація проходження та перевірка детермінованості (UC8, UC6, UC7)
skinparam sequenceMessageAlign center

actor "RegisteredPlayer" as User
participant "account1 : UserAccount" as Account
participant "playthrough1 : Playthrough" as Play
participant "level1 : Level" as Level
participant "recording1 : Recording" as Rec
participant "cmd1 : TimedCommand" as Cmd

opt користувач ще не автентифікований (UC7)
  User -> Account : signIn(token)
  activate Account
  ref over User, Account : Підтвердження токена через AuthService (UC7)
  Account --> User : signedIn : boolean
  deactivate Account
end

User -> Play : publish(account1)
activate Play
Play -> Play : replay(level1)
activate Play
loop для кожного такту tick <= roundTickLimit
  Play -> Rec : commandsAt(tick)
  activate Rec
  Rec --> Play : commands : List<TimedCommand>
  deactivate Rec
  opt у списку є команда на поточний такт
    Play -> Cmd : isExecutedAt(tick)
    activate Cmd
    Cmd --> Play : executed : boolean
    deactivate Cmd
    Play -> Cmd : getAction()
    activate Cmd
    Cmd --> Play : action : CommandType
    deactivate Cmd
  end
  Play -> Level : isGoal(x, y)
  activate Level
  Level --> Play : goalReached : boolean
  deactivate Level
end
Play -> Play : computeChecksum()
Play --> Play : replayedChecksum : String
deactivate Play

Play -> Play : verifyChecksum(replayedChecksum)
alt verifyChecksum == true і сервер доступний
  Play --> User : true (status = Published)
else verifyChecksum == false
  Play --> User : false (status = Rejected)
else сервер недоступний
  Play --> User : false (status = Local)
end
deactivate Play
@enduml
```

**Як читати діаграму.** За потреби актор `RegisteredPlayer` виконує вхід через `account1.signIn(token)` (зовнішня перевірка токена в `AuthService` винесена в `ref`). Далі користувач ініціює публікацію викликом `playthrough1.publish(account1)`. Для перевірки детермінованості (UC6) обʼєкт `playthrough1` самовикликом запускає `replay(level1)` із вкладеною активацією: на кожному такті циклу з `recording1` зчитуються команди (`commandsAt`), для кожної `cmd1` перевіряється належність такту (`isExecutedAt`) та отримується дія (`getAction`), а `level1.isGoal(x, y)` фіксує досягнення цілі. Завершує повтор самовиклик `computeChecksum()`, після чого `verifyChecksum(replayedChecksum)` звіряє контрольну суму. Фрагмент `alt` відображає три можливі наслідки: успішну публікацію (`Published`), відхилення через розбіжність сум (`Rejected`) або збереження локального статусу (`Local`) за недоступності сервера.

### 3.4. Таблиця простежуваності до діаграми класів

| Повідомлення на діаграмі | Сценарій | Клас-отримувач | Операція в `lab02_classes.puml` і `glossary.md` | Висновок |
|---|---|---|---|---|
| `start()` | А | `GameSession` | `+start(): void` | збігається |
| `finishRound()` | А | `GameSession` | `+finishRound(): Recording` | збігається |
| `close()` | А | `Recording` | `~close(): void` | збігається (пакетна видимість, викликає лише `GameSession`) |
| `prepareNextRound()` | А | `GameSession` | `+prepareNextRound(): void` | збігається |
| `<<create>>` (`clone1`) | А | `Clone` | конструктор класу `Clone` | стандартне створення |
| `resetTo(startX, startY)` | А | `PlayerCharacter` | `+resetTo(startX: int, startY: int): void` (від `SimulationEntity`) | збігається |
| `resetTo(startX, startY)` | А | `Clone` | `+resetTo(startX: int, startY: int): void` (від `SimulationEntity`) | збігається |
| `<<create>>` (`recording2`) | А | `Recording` | конструктор класу `Recording` | стандартне створення |
| `advanceTick()` | А | `GameSession` | `+advanceTick(): void` | збігається |
| `readInput(action, currentTick)` | А | `PlayerCharacter` | `+readInput(action: CommandType, tick: int): TimedCommand` | збігається |
| `addCommand(currentTick, action)` | А | `Recording` | `+addCommand(tick: int, action: CommandType): void` | збігається |
| `commandsAt(currentTick)` | А | `Recording` | `+commandsAt(tick: int): List<TimedCommand>` | збігається |
| `hasFinished()` | А | `Clone` | `+hasFinished(): boolean` | збігається |
| `applyCommand(command)` | А | `Clone` | `+applyCommand(command: TimedCommand): void` (від `SimulationEntity`) | збігається |
| `step(currentTick)` | А | `Clone` | `+step(tick: int): void` | збігається |
| `step(currentTick)` | А | `PlayerCharacter` | `+step(tick: int): void` | збігається |
| `isGoal(x, y)` | А | `Level` | `+isGoal(x: int, y: int): boolean` | збігається |
| `pause()` | А | `GameSession` | `+pause(): void` | збігається |
| `resume()` | А | `GameSession` | `+resume(): void` | збігається |
| `complete()` | А | `GameSession` | `+complete(): Playthrough` | збігається |
| `<<create>>` (`playthrough1`) | А | `Playthrough` | конструктор класу `Playthrough` | стандартне створення |
| `fail()` | А | `GameSession` | `+fail(): void` | збігається |
| `restartRound()` | А | `GameSession` | `+restartRound(): void` | збігається |
| `<<destroy>>` (`recording2`) | А | `Recording` | знищення незавершеного запису | стандартне знищення |
| `signIn(token)` | Б | `UserAccount` | `+signIn(token: String): boolean` | збігається |
| `publish(account1)` | Б | `Playthrough` | `+publish(author: UserAccount): boolean` | збігається |
| `replay(level1)` | Б | `Playthrough` | `+replay(level: Level): String` | збігається |
| `commandsAt(tick)` | Б | `Recording` | `+commandsAt(tick: int): List<TimedCommand>` | збігається |
| `isExecutedAt(tick)` | Б | `TimedCommand` | `+isExecutedAt(tick: int): boolean` | збігається |
| `getAction()` | Б | `TimedCommand` | `+getAction(): CommandType` | збігається |
| `isGoal(x, y)` | Б | `Level` | `+isGoal(x: int, y: int): boolean` | збігається |
| `computeChecksum()` | Б | `Playthrough` | `+computeChecksum(): String` (від `Verifiable`) | збігається |
| `verifyChecksum(replayedChecksum)` | Б | `Playthrough` | `+verifyChecksum(expected: String): boolean` (від `Verifiable`) | збігається |

Усі повідомлення на діаграмах точно відповідають операціям із [lab02_classes.puml](../lab02/lab02_classes.puml); додаткових операцій або керівних класів модель класів не потребувала.

### 3.5. Звірка з діаграмою станів (Lab 05)
Перевірено послідовність реакцій `session1 : GameSession` у сценарії А відносно [lab05_session_state.puml](../lab05/lab05_session_state.puml).

| Подія або виклик у сценарії А | Перехід на діаграмі станів Lab 05 | Результат звірки |
|---|---|---|
| `start()` (раунд 1) | `Ready` → `Running / Simulating` | узгоджено |
| `finishRound()` після `ref` (ліміт часу) | `LimitReached` → `RoundFinished` / `recording.close()` | узгоджено; умова `currentTick = roundTickLimit` виконана |
| `prepareNextRound()` | `RoundFinished` → `Ready` / `roundNumber++; create Clone`; вхід у `Ready`: `resetTo` | узгоджено; у сценарії А уточнено паралельний виклик `resetTo` для `player1` та `clone1` |
| `start()` (раунд 2) | `Ready` → `Running / Simulating` | узгоджено |
| `advanceTick()` на початку такту в `loop` | `Simulating` → `Simulating` або `LimitReached` (`[!goalReached]`) | узгоджено; розташування до `isGoal()` гарантує, що `advanceTick()` не викликається при `goalReached = true` |
| `pause()` та `resume()` у `opt` | `Running` → `Paused` → `[H]` усередині `Running` | узгоджено; повернення через історію коректне і в `Simulating`, і в `LimitReached` |
| `finishRound()` + `complete()` (гілка 1 `alt`) | `Running` → `RoundFinished` → `Completed` / `create Playthrough` | узгоджено |
| `finishRound()` + `fail()` (гілка 2 `alt`) | `Running` → `RoundFinished` → `Failed` | узгоджено |
| `restartRound()` (гілка 3 `alt`) | `Running` → `Ready` / `discard unfinished Recording` | узгоджено; на діаграмі станів `Recording` створюється неявно, а в сценарії А явно показано `<<create>>` та `<<destroy>>` |

Розбіжностей, які порушували б переходи чи охоронні умови `lab05_session_state.puml`, не виявлено. Сценарій Б описує `Playthrough` (переходи `PublicationStatus`), життєвий цикл якого в Lab 05 окремо не моделювався.

### 3.6. Елементи комплекту діаграм

| Елемент | Сценарій А | Сценарій Б |
|---|---|---|
| Лінії життя з актором | 8 (з актором `Player`) | 6 (з актором `RegisteredPlayer`) |
| Синхронні повідомлення й повернення | `start()`, `readInput()`, `commandsAt()`, `hasFinished()`, `isGoal()`, `resetTo()`, `close()` та інші | `signIn()`, `publish()`, `commandsAt()`, `isExecutedAt()`, `getAction()`, `isGoal()` |
| Асинхронні повідомлення (`->>`) | `pause()`, `resume()`, `restartRound()` | не використовуються |
| Самовиклики | `finishRound()`, `prepareNextRound()`, `advanceTick()`, `complete()`, `fail()` | `replay(level1)`, `computeChecksum()`, `verifyChecksum(replayedChecksum)` |
| Створення та знищення обʼєкта | `clone1`, `playthrough1` (`<<create>>`), `recording2` (`<<create>>` і `<<destroy>>`) | не використовуються |
| Комбіновані фрагменти | `loop`, `opt`, `par`, `alt` з охоронними умовами | `opt`, `loop`, `alt` з охоронними умовами |
| Посилання `ref` | такти 1-го раунду (`UC1, UC2`) | підтвердження токена через `AuthService` (`UC7`) |
| Активації | для `session1`, `player1`, `clone1`, `recording1`, `recording2`, `level1` | для `account1`, `playthrough1` (з вкладеною активацією), `recording1`, `cmd1`, `level1` |

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| UC1–UC4, UC6–UC8, актори `Player`, `RegisteredPlayer` | lab01 | деталізовано послідовністю викликів між обʼєктами; пауза в сценарії А доповнює UC1 із Lab 05 |
| Усі класи та сигнатури методів | lab02, `glossary.md` | без змін; усі повідомлення обох діаграм відповідають наявним операціям |
| Обʼєкти `session1`, `level1`, `player1`, `clone1`, `recording1` | lab03 | використано ті самі ідентифікатори екземплярів; підтверджено пакетний виклик `Recording.close()` з `GameSession` у межах `SimulationCore` |
| Доставка рівня автора на сервер перевірки | lab03 | питання залишається відкритим: у сценарії Б `playthrough1.replay(level1)` припускає, що `level1` уже наявний у `LevelManagement` на сервері |
| Потік UC1 та сигнал перезапуску | lab04 | цикл тактів, пріоритет `goalReached` і `restartRound()` збережено; дії переведено у виклики методів |
| Життєвий цикл `GameSession`, `pause()`, `resume()`, `prepareNextRound()`, `fail()` | lab05 | послідовність подій і охоронні умови сценарію А повністю узгоджено зі станами `Ready`, `Running`, `Paused`, `RoundFinished`, `Completed`, `Failed`; виявлено неявне створення `Recording` у Lab 05 |

## 5. Використання ШІ
Я використав ШІ для підготовки початкових чернеток двох діаграм послідовності, таблиці простежуваності та тексту звіту. Після перевірки чернеток відносно моделі класів, діаграми станів і рендеру в PlantUML я вніс такі виправлення:

- у першій версії сценарію А самовиклик `advanceTick()` стояв після `isGoal(x, y)` всередині циклу, через що після досягнення цілі виконувався зайвий крок усупереч охоронній умові `[!goalReached]` з Lab 05; я переніс `advanceTick()` на початок ітерації циклу;
- гілку `restartRound()` зі знищенням `recording2` спершу було поставлено першою в `alt`, через що позначка знищення на лінії життя опинялася вище за виклики `close()` в інших гілках; я перемістив гілку перезапуску в кінець блоку `alt`.

Точність усіх імен класів, обʼєктів і сигнатур операцій я звірив зі словником моделі та діаграмою класів, а коректність синтаксису перевірив через `plantuml -checkonly`.

## 6. Висновки
Спроєктовано дві взаємодоповнювальні діаграми послідовності: ігрову сесію з клоном, паузою та перезапуском (сценарій А) і серверну публікацію з повторною симуляцією й перевіркою контрольної суми (сценарій Б). Усі 33 позиції таблиці простежуваності (29 викликів операцій, 3 створення обʼєктів і знищення `recording2`) відповідають `lab02_classes.puml` і `glossary.md` без потреби розширювати модель класів. Звірка з діаграмою станів `GameSession` підтвердила коректність переходів і показала важливість порядку викликів `advanceTick()` та `isGoal()` у циклі тактів, а також уточнила момент створення й знищення обʼєкта `Recording`.
