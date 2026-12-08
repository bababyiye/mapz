# Лабораторна робота №3. Побудова діаграм обʼєктів, компонентів та розгортання

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Перевірити модель класів на конкретному стані системи, виділити архітектурні компоненти та визначити їх фізичне розміщення.

## 2. Вихідні дані
Класи та відношення з [lab02_classes.puml](../lab02/lab02_classes.puml), актори й варіанти використання UC1–UC10 з лабораторної роботи №1, [словник моделі](../glossary.md).

## 3. Виконання роботи

### 3.1. Діаграма обʼєктів
Файл: [lab03_objects.puml](lab03_objects.puml)

```plantuml
@startuml
object "<u>level1 : Level</u>" as level1 {
  levelId = "3f1c2a90-5b7e-4c1d-9a21-6d0e8f4b1a01"
  version = 2
  tiles = ["#########", "#S.....G#", "#########"]
  roundTickLimit = 600
  cloneLimit = 3
}

object "<u>session1 : GameSession</u>" as session1 {
  sessionId = "9b4e7d12-0c3a-4f6b-8e55-2a7c1d9f3b02"
  status = Running
  currentTick = 45
  roundNumber = 2
}

object "<u>player1 : PlayerCharacter</u>" as player1 {
  entityId = 1
  x = 3
  y = 1
  pendingAction = MoveRight
  lastInputTick = 44
  inputEnabled = true
}

object "<u>clone1 : Clone</u>" as clone1 {
  entityId = 2
  x = 4
  y = 1
  roundNumber = 1
  nextCommandIndex = 3
  finished = false
}

object "<u>recording1 : Recording</u>" as recording1 {
  recordingId = "c7a05e3d-91f4-4b28-b6d7-5e2f8a4c6d03"
  roundNumber = 1
  closed = true
}

session1 -- level1 : runs on
session1 *-- player1
session1 *-- clone1
session1 o-- recording1
clone1 -- recording1 : replays
@enduml
```

Знімок відповідає 45-му такту другого раунду. Персонаж гравця рухається картою, а один клон повторює закритий запис першого раунду. Показано фрагмент діаграми класів із `GameSession`, `Level`, `PlayerCharacter`, `Clone` і `Recording`.

| Лінк | Відношення в Lab 02 | Перевірка множинності |
|---|---|---|
| `session1` — `level1` | асоціація `runs on` | сеанс має рівно один рівень |
| `session1` — `player1` | композиція | сеанс має рівно одного персонажа |
| `session1` — `clone1` | композиція | один клон не перевищує `cloneLimit = 3` |
| `session1` — `recording1` | агрегація | запис належить одному сеансу |
| `clone1` — `recording1` | асоціація `replays` | клон відтворює рівно один запис |

Атрибути `entityId`, `x`, `y` успадковані від `SimulationEntity`. Значення `clone1.roundNumber` дорівнює `recording1.roundNumber`. Екземпляри `TimedCommand` на знімку не показано.

### 3.2. Діаграма компонентів
Файл: [lab03_components.puml](lab03_components.puml)

```plantuml
@startuml
skinparam componentStyle uml2
skinparam nodesep 130
skinparam ranksep 70

component "DesktopClient" as Client
component "SimulationCore" as Core
component "LevelManagement" as Levels
component "PublicationService" as Publication
component "AccountService" as Account
component "PlaythroughStore" as Store
component "AuthService" as Auth <<external>>

() "ISimulation" as ISimulation
() "IReplay" as IReplay
() "ILevelCatalog" as ILevelCatalog
() "IPublication" as IPublication
() "IAccount" as IAccount
() "IPlaythroughStore" as IStore
() "IAuth" as IAuth

ISimulation -- Core
IReplay -- Core
ILevelCatalog -- Levels
IPublication -- Publication
IAccount -- Account
IStore -- Store
IAuth -- Auth

Client -( ISimulation
Client -( IReplay
Client -( ILevelCatalog
Client -( IPublication
Client -( IAccount
Core -( ILevelCatalog
Publication -( IReplay
Publication -( ILevelCatalog
Publication -( IAccount
Publication -( IStore
Account -( IAuth
Client -( IAuth
@enduml
```

| Компонент | Класи Lab 02 | Надає | Потребує |
|---|---|---|---|
| `DesktopClient` | — (інтерфейс користувача) | — | `ISimulation`, `IReplay`, `ILevelCatalog`, `IPublication`, `IAccount`, `IAuth` |
| `SimulationCore` | `GameSession`, `SimulationEntity`, `PlayerCharacter`, `Clone`, `Recording`, `TimedCommand`, `Playthrough` (створення та повтор), `Verifiable` | `ISimulation`, `IReplay` | `ILevelCatalog` |
| `LevelManagement` | `Level` | `ILevelCatalog` | — |
| `PublicationService` | `Playthrough` (публікація та модерація) | `IPublication` | `IReplay`, `ILevelCatalog`, `IAccount`, `IPlaythroughStore` |
| `AccountService` | `UserAccount` | `IAccount` | `IAuth` |
| `PlaythroughStore` | збереження `Playthrough` і `Recording` | `IPlaythroughStore` | — |
| `AuthService` | зовнішня система | `IAuth` | — |

| Інтерфейс компонента | Зміст |
|---|---|
| `ISimulation` | `start`, `advanceTick`, `pause`, `resume`, `restartRound`, `finishRound`, `complete`, `prepareNextRound`, `fail`, `readInput` |
| `IReplay` | `replay`, `computeChecksum`, `verifyChecksum` |
| `ILevelCatalog` | доступ до `Level`, `placeTile`, `isGoal` |
| `IPublication` | `publish`, `hide` |
| `IAccount` | `signIn`, `canEditLevels`, `canModerate` |
| `IPlaythroughStore` | збереження та читання проходжень і записів |
| `IAuth` | отримання та підтвердження токена |

Інтерфейси компонентів є архітектурними контрактами і не додають нових типів до діаграми класів. Операції `pause`, `resume`, `prepareNextRound` та `fail` додано до `ISimulation` разом з відповідними операціями `GameSession` у lab05. Клас `Playthrough` використовується двома компонентами: `SimulationCore` створює та відтворює проходження, а `PublicationService` керує його публікацією. Симуляцію відокремлено від клієнта, щоб клієнт і сервер перевіряли контрольну суму тим самим кодом.

### 3.3. Діаграма розгортання
Файл: [lab03_deployment.puml](lab03_deployment.puml)

```plantuml
@startuml
node "PlayerComputer" as PC <<device>> {
  node "Java 21 + JavaFX" as ClientRuntime <<executionEnvironment>> {
    artifact "desktop-client.jar" as ClientJar
    artifact "simulation-core.jar" as ClientCoreJar
    artifact "level-management.jar" as ClientLevelJar
  }
  artifact "levels/*.json" as LevelFiles
}

node "ApplicationServer" as AppServer <<device>> {
  node "Docker: Java 21" as ServerContainer <<executionEnvironment>> {
    artifact "record-server.jar" as ServerJar
    artifact "simulation-core.jar" as ServerCoreJar
    artifact "level-management.jar" as ServerLevelJar
  }
  artifact "levels/*.json" as ServerLevelFiles
}

node "DatabaseServer" as DbServer <<device>> {
  node "PostgreSQL" as Postgres <<executionEnvironment>> {
    artifact "playthrough-schema.sql" as Schema
  }
}

node "AuthProvider" as AuthNode <<external>> {
  artifact "auth-api" as AuthApi
}

PC -- AppServer : HTTPS (REST/JSON)
PC -- AuthNode : HTTPS
AppServer -- DbServer : JDBC over TCP/IP
AppServer -- AuthNode : HTTPS
@enduml
```

| Вузол | Артефакти | Реалізовані компоненти або дані |
|---|---|---|
| `PlayerComputer` | `desktop-client.jar` | `DesktopClient` |
| `PlayerComputer` | `simulation-core.jar`, `level-management.jar`, `levels/*.json` | `SimulationCore`, `LevelManagement`, дані рівнів |
| `ApplicationServer` | `record-server.jar` | `PublicationService`, `AccountService`, доступ до `PlaythroughStore` |
| `ApplicationServer` | `simulation-core.jar`, `level-management.jar`, `levels/*.json` | `SimulationCore`, `LevelManagement`, дані рівнів |
| `DatabaseServer` | `playthrough-schema.sql` | схема даних `PlaythroughStore` |
| `AuthProvider` | `auth-api` | `AuthService` |

| Шлях комунікації | Протокол | Призначення |
|---|---|---|
| `PlayerComputer` — `ApplicationServer` | HTTPS (REST/JSON) | обліковий запис, публікація, модерація |
| `PlayerComputer` — `AuthProvider` | HTTPS | отримання токена |
| `ApplicationServer` — `AuthProvider` | HTTPS | підтвердження токена |
| `ApplicationServer` — `DatabaseServer` | JDBC over TCP/IP | збереження проходжень |

Проходження рівня виконується локально й не залежить від мережі. Під час публікації (UC8) сервер повторює симуляцію, тому йому потрібні ті самі ядро та версія рівня. Прийнято припущення, що серверний каталог містить лише рівні, додані на сервер під час розгортання; передавання нових рівнів від автора в поточній моделі не описано. Для бази даних обрано PostgreSQL.

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| Класи та атрибути | lab02 | показано екземпляри з конкретними значеннями; модель класів не змінено |
| UC1, UC3 | lab01 | стан раунду з клоном подано на діаграмі обʼєктів |
| UC5, UC6, UC8 | lab01 | `SimulationCore` розміщено на клієнті та сервері |
| UC7, `AuthService` | lab01 | виділено `AccountService` та зовнішній вузол `AuthProvider` |
| UC9 | lab01 | виділено `LevelManagement`; поширення нових рівнів на сервер залишено відкритим питанням |
| `GameSession` | lab02, lab05 | `ISimulation` доповнено операціями `pause`, `resume`, `prepareNextRound`, `fail`; знімок `session1` лишається коректним (`status = Running`) |

## 5. Використання ШІ
Я використав ШІ для чернеток трьох діаграм і тексту звіту. Після перегляду відрендерених діаграм я виявив і виправив такі недоліки:

- на серверний вузол додав артефакт `levels/*.json`, без якого сервер не мав би даних для повторної симуляції;
- з карти `tiles` прибрав зайвий символ, не узгоджений з координатами персонажа;
- залежність клієнта від `AuthService` замінив на потрібний інтерфейс `IAuth`;
- збільшив відступи між компонентами, бо лінії звʼязків накладалися.

Вибір PostgreSQL та опис прогалини з доставкою рівнів на сервер я прийняв без змін.

## 6. Висновки
Знімок обʼєктів показав, що модель Lab 02 допускає одночасне керування персонажем і відтворення запису клоном без порушення множинностей. Система поділена на шість власних компонентів і одну зовнішню службу, розміщені на чотирьох основних вузлах. Виявлено прогалину: модель не описує, як рівень автора потрапляє на сервер перевірки.

Стороннім особам архітектуру найкраще пояснює діаграма розгортання: вона показує, що працює на компʼютері гравця, що на сервері та якими каналами вони повʼязані. Для нового розробника її доцільно доповнювати діаграмою компонентів, оскільки лише вона розкриває контракти між модулями.
