# Лабораторна робота №2. Побудова діаграми класів предметної області

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Побудувати модель класів предметної області з атрибутами, операціями, відношеннями та множинностями.

## 2. Вихідні дані
Актори, варіанти використання UC1–UC10 та специфікації UC1, UC5, UC8 з лабораторної роботи №1.

## 3. Виконання роботи

### 3.1. Перелік класів

| Тип | Вид | Призначення |
|---|---|---|
| `Verifiable` | інтерфейс | обчислення та перевірка контрольної суми стану |
| `SimulationEntity` | абстрактний клас | спільний стан і поведінка рухомих учасників симуляції |
| `PlayerCharacter` | клас | персонаж, яким керує гравець |
| `Clone` | клас | персонаж, що повторює записаний раунд |
| `GameSession` | клас | проходження рівня в процесі: такти й раунди |
| `Level` | клас | карта, версія та обмеження рівня |
| `Recording` | клас | запис команд одного раунду |
| `TimedCommand` | клас | дія з номером такту та порядком усередині такту |
| `Playthrough` | клас | завершене проходження для повтору та публікації |
| `UserAccount` | клас | обліковий запис і роль користувача |

Переліки `SessionStatus`, `CommandType`, `PublicationStatus` та `UserRole` задають допустимі значення атрибутів. `SessionStatus` має значення `Ready`, `Running`, `Paused`, `RoundFinished`, `Completed`, `Failed`. Координати й час подано цілими числами (позиція та номер такту), щоб результат симуляції не залежав від округлення чи системного годинника.

### 3.2. Діаграма класів
Файл: [lab02_classes.puml](lab02_classes.puml)

```plantuml
@startuml
skinparam classAttributeIconSize 0
skinparam nodesep 110
skinparam ranksep 90

enum SessionStatus {
  Ready
  Running
  Paused
  RoundFinished
  Completed
  Failed
}

enum CommandType {
  MoveLeft
  MoveRight
  Jump
  Interact
}

enum PublicationStatus {
  Local
  Published
  Rejected
  Hidden
}

enum UserRole {
  RegisteredPlayer
  LevelDesigner
  Administrator
}

interface Verifiable {
  +computeChecksum(): String
  +verifyChecksum(expected: String): boolean
}

abstract class SimulationEntity {
  #entityId: int
  #x: int
  #y: int
  +applyCommand(command: TimedCommand): void
  +resetTo(startX: int, startY: int): void
  +{abstract} step(tick: int): void
}

class PlayerCharacter {
  -pendingAction: CommandType
  -lastInputTick: int
  -inputEnabled: boolean
  +readInput(action: CommandType, tick: int): TimedCommand
  +step(tick: int): void
}

class Clone {
  -roundNumber: int
  -nextCommandIndex: int
  -finished: boolean
  +step(tick: int): void
  +hasFinished(): boolean
}

class GameSession {
  -sessionId: UUID
  -status: SessionStatus
  -currentTick: int
  -roundNumber: int
  +start(): void
  +advanceTick(): void
  +pause(): void
  +resume(): void
  +restartRound(): void
  +finishRound(): Recording
  +complete(): Playthrough
  +prepareNextRound(): void
  +fail(): void
  +computeChecksum(): String
  +verifyChecksum(expected: String): boolean
}

class Level {
  -levelId: UUID
  -version: int
  -tiles: List<String>
  -roundTickLimit: int
  -cloneLimit: int
  +placeTile(x: int, y: int, tile: String): void
  +isGoal(x: int, y: int): boolean
}

class Recording {
  -recordingId: UUID
  -roundNumber: int
  -closed: boolean
  +addCommand(tick: int, action: CommandType): void
  +commandsAt(tick: int): List<TimedCommand>
  ~close(): void
}

class TimedCommand {
  -tick: int
  -order: int
  -action: CommandType
  +getTick(): int
  +getAction(): CommandType
  +isExecutedAt(tick: int): boolean
}

class Playthrough {
  -playthroughId: UUID
  -levelVersion: int
  -finalChecksum: String
  -status: PublicationStatus
  -publishedAt: Instant
  +replay(level: Level): String
  +publish(author: UserAccount): boolean
  +hide(moderator: UserAccount): void
  +computeChecksum(): String
  +verifyChecksum(expected: String): boolean
}

class UserAccount {
  -userId: UUID
  -externalSubjectId: String
  -displayName: String
  -role: UserRole
  +signIn(token: String): boolean
  +canEditLevels(): boolean
  +canModerate(): boolean
}

SimulationEntity <|-- PlayerCharacter
SimulationEntity <|-- Clone
Verifiable <|.. GameSession
Verifiable <|.. Playthrough

GameSession "1" *-- "1" PlayerCharacter
GameSession "1" *-- "0..*" Clone
Recording "1" *-- "0..*" TimedCommand
GameSession "0..1" o-- "0..*" Recording

GameSession "0..*" -- "1" Level : runs on >
Clone "0..1" -- "1" Recording : replays >
Playthrough "0..1" -- "1..*" Recording : refers to >
Playthrough "0..*" -- "1" Level : completes >
GameSession "0..1" -- "0..1" Playthrough : produces >
UserAccount "0..1" -- "0..*" Playthrough : publishes >
UserAccount "0..1" -- "0..*" Level : designs >

GameSession ..> SessionStatus
PlayerCharacter ..> CommandType
Recording ..> CommandType
TimedCommand ..> CommandType
Playthrough ..> PublicationStatus
UserAccount ..> UserRole
@enduml
```

Операцію `step` оголошено абстрактною: персонаж гравця бере дію з вводу, а клон із запису. `Verifiable` реалізують `GameSession` і `Playthrough`, не повʼязані спадкуванням. Операція `close` має пакетну видимість, бо запис закривають лише класи симуляції. Пунктирні залежності `..>` показують, які переліки використовують класи: `GameSession` — `SessionStatus`, `PlayerCharacter`, `Recording` і `TimedCommand` — `CommandType`, `Playthrough` — `PublicationStatus`, `UserAccount` — `UserRole`. Операція `TimedCommand.isExecutedAt` перевіряє, чи належить команда заданому такту, і використовується під час вибірки команд запису. Операції `pause`, `resume`, `prepareNextRound`, `fail` та значення `Paused` переліку `SessionStatus` додано під час побудови діаграми станів ([lab05](../lab05/lab05_report.md)).

### 3.3. Обґрунтування відношень «ціле-частина»

| Відношення | Тип | Чи існує частина без цілого |
|---|---|---|
| `GameSession` — `PlayerCharacter` | композиція | ні: персонаж є станом конкретного сеансу та знищується разом із ним |
| `GameSession` — `Clone` | композиція | ні: клон створюється сеансом для повтору раунду і поза сеансом не використовується |
| `Recording` — `TimedCommand` | композиція | ні: номер такту й порядок мають зміст лише в межах свого запису |
| `GameSession` — `Recording` | агрегація | так: після завершення сеансу записи потрібні для повтору та публікації |

Відношення `Playthrough` — `Recording` є асоціацією: проходження посилається на записи, створені сеансом. Рівень також повʼязаний асоціацією, оскільки один `Level` використовують багато сеансів і проходжень.

Прийнято такі обмеження множинностей: локальне проходження не має автора (`0..1`), вбудований рівень також може не мати автора, а завершене проходження містить щонайменше один запис.

### 3.4. Відповідність варіантам використання

| Варіант використання | Класи та операції |
|---|---|
| UC1 Пройти рівень | `GameSession.start()`, `advanceTick()`, `finishRound()`, `complete()`, `prepareNextRound()`, `fail()`; `Level.isGoal()` |
| UC2 Записати часові команди | `PlayerCharacter.readInput()`, `Recording.addCommand()`, `TimedCommand` |
| UC3 Відтворити дії клонів | `Clone.step()`, `Recording.commandsAt()`, `TimedCommand.isExecutedAt()` |
| UC4 Перезапустити раунд | `GameSession.restartRound()`, `SimulationEntity.resetTo()` |
| Призупинення раунду (немає в UC1–UC10) | `GameSession.pause()`, `resume()`, значення `SessionStatus.Paused` |
| UC5 Переглянути повтор | `Playthrough.replay()` |
| UC6 Перевірити детермінованість | `Verifiable.computeChecksum()`, `verifyChecksum()` |
| UC7 Увійти в обліковий запис | `UserAccount.signIn()` |
| UC8 Опублікувати проходження | `Playthrough.publish()`, `PublicationStatus` |
| UC9 Редагувати рівень | `UserAccount.canEditLevels()`, `Level.placeTile()` |
| UC10 Модерувати публікації | `UserAccount.canModerate()`, `Playthrough.hide()` |

Призупинення раунду не передбачено жодним варіантом використання lab01: `pause()`, `resume()` і `Paused` додано в lab05 для історії `[H]` діаграми станів. Сервіс автентифікації є зовнішньою системою, тому окремого класу не має: у моделі збережено лише ідентифікатор `externalSubjectId`.

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| Актор `Player` | lab01 | під час гри представлений класом `PlayerCharacter` |
| Актори `RegisteredPlayer`, `LevelDesigner`, `Administrator` | lab01 | стали значеннями `UserRole` одного класу `UserAccount` |
| Записи та клони | lab01, UC1–UC3 | `Recording`, `TimedCommand`, `Clone` |
| Контрольна сума | lab01, UC5, UC6, UC8 | інтерфейс `Verifiable`, атрибут `finalChecksum` |
| Ліміт часу та клонів | lab01, UC1 | `roundTickLimit`, `cloneLimit` |

## 5. Використання ШІ
Я використав ШІ для чернетки структури класів, коду PlantUML і словника моделі. Після перевірки я побачив, що клас `TimedCommand` має лише два гетери й не описує вибірку команд за тактом, тому розширив його операцією `isExecutedAt(tick: int): boolean`. Також додав на діаграму явні залежності класів від переліків (наприклад, `Recording ..> CommandType`), щоб було видно, де використовується кожен перелік.

Операції `pause()`, `resume()`, `prepareNextRound()`, `fail()` та значення `Paused` я додав у модель пізніше, під час lab05 (див. п. 3.2).

## 6. Висновки
Модель містить інтерфейс, абстрактний клас і вісім конкретних класів, які покривають усі десять варіантів використання. Незавершене проходження (`GameSession`) відокремлено від завершеного (`Playthrough`), оскільки вони мають різний життєвий цикл. Ролі акторів змодельовано переліком, а не ієрархією класів, бо вони відрізняються лише правами доступу.
