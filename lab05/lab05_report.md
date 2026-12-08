# Лабораторна робота №5. Побудова діаграми станів обʼєкта

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача (див. [lab01](../lab01/lab01_report.md))

## 1. Мета
Змоделювати життєвий цикл ігрового сеансу станами та переходами, закодувати бізнес-правила структурою діаграми та визначити операції, яких бракувало моделі класів.

## 2. Вихідні дані
Клас `GameSession` і перелік `SessionStatus` з [lab02_classes.puml](../lab02/lab02_classes.puml); варіанти використання UC1 та UC4 ([lab01](../lab01/lab01_report.md)); діаграма діяльності [lab04_activity.puml](../lab04/lab04_activity.puml), де залишилося відкрите питання про операції переходу з `RoundFinished` до `Ready` та `Failed`.

## 3. Виконання роботи

### 3.1. Вибір класу
Обрано `GameSession`. Це єдиний клас моделі, життєвий цикл якого має розгалуження за подіями та повторюється в межах одного сеансу (раунд за раундом). Інші кандидати простіші: `Recording` має лише два стани (відкритий і закритий), а `Playthrough` змінює стан лише під час публікації та модерації, тобто поза грою.

### 3.2. Відбір станів і подій

| Елемент моделі | Що з нього випливає |
|---|---|
| `status: SessionStatus` на початок роботи (`Ready`, `Running`, `RoundFinished`, `Completed`, `Failed`) | пʼять станів верхнього рівня; шостий, `Paused`, додано за потреби історії (нижче) |
| `currentTick`, `Level.roundTickLimit` | усередині `Running` є два послідовні підстани: такти тривають (`Simulating`) або ліміт досягнуто (`LimitReached`) |
| `PlayerCharacter.inputEnabled` | дії входу й виходу зі стану `Running`: ввід приймається лише під час симуляції |
| `Level.isGoal(x, y)` та позиція персонажа | умова `goalReached` в охоронних умовах |
| `roundNumber`, `Level.cloneLimit` | охоронні умови вибору між новим раундом і поразкою |
| `start()`, `advanceTick()`, `restartRound()`, `finishRound()`, `complete()` | події наявних переходів |
| відкрите питання з lab04 | потрібні події `prepareNextRound()` (`RoundFinished` → `Ready`) та `fail()` (`RoundFinished` → `Failed`) |
| потреба призупиняти симуляцію й повертатися до тієї самої точки | потрібні події `pause()` та `resume()`, стан `Paused` і псевдостан історії |

Усі нові події є операціями `GameSession`, тому їх додано до моделі класів (розділ 4). Підстани `Simulating` і `LimitReached` значеннями `SessionStatus` не є: їх визначають `currentTick` і `Level.roundTickLimit`.

### 3.3. Діаграма станів
Файл: [lab05_session_state.puml](lab05_session_state.puml)

```plantuml
@startuml
skinparam nodesep 60
skinparam ranksep 55
hide empty description

[*] --> Ready

state Ready
Ready : entry / currentTick = 0; entity.resetTo(startX, startY)

state Paused
state RoundFinished
state Completed
state Failed

state Running {
  [*] --> Simulating
  state Simulating
  state LimitReached
  Simulating : advanceTick() [!goalReached and\ncurrentTick + 1 < roundTickLimit] / currentTick++
  Simulating --> LimitReached : advanceTick() [!goalReached and\ncurrentTick + 1 = roundTickLimit] / currentTick++
  Paused --> [H] : resume()
}
Running : entry / player.inputEnabled = true
Running : exit / player.inputEnabled = false

Ready -down-> Running : start()
Running -right-> Paused : pause()
Running -up-> Ready : restartRound() /\ndiscard unfinished Recording
Paused -up-> Ready : restartRound() /\ndiscard unfinished Recording
Running -down-> RoundFinished : finishRound() [goalReached or\ncurrentTick = roundTickLimit] /\nrecording.close()
RoundFinished -left-> Ready : prepareNextRound() [!goalReached and\nroundNumber <= cloneLimit] /\nroundNumber++; create Clone
RoundFinished -down-> Completed : complete() [goalReached] /\ncreate Playthrough
RoundFinished -down-> Failed : fail() [!goalReached and\nroundNumber > cloneLimit]
Completed -down-> [*]
Failed -down-> [*]

note right of Completed
  goalReached = level.isGoal(player.x, player.y)
end note
@enduml
```

Умову `goalReached` визначено приміткою на діаграмі: `level.isGoal(player.x, player.y)`. Перехід оформлено за форматом `подія [умова] / дія`.

### 3.4. Пояснення рішень
- **Складений стан `Running`** містить підстани `Simulating` та `LimitReached`. Другий стан кодує межу часу раунду: після останнього такту `advanceTick()` більше не приймається, а вийти зі стану можна лише через `finishRound()`, `pause()` або `restartRound()`.
- **Внутрішній перехід** `advanceTick()` у `Simulating` не змінює стан і не запускає дій входу та виходу: інакше кожен такт вмикав би й вимикав ввід гравця.
- **Дії входу й виходу `Running`** вмикають і вимикають `inputEnabled`. `pause()` виводить зі стану `Running`, тому виконується дія виходу й ввід вимикається; `resume()` входить у `Running` знову (через історію), тому дія входу вмикає ввід.
- **Історія `[H]`** стоїть усередині `Running`, її використовує лише `resume()`. Без історії відновлення завжди починалося б із `Simulating`, що суперечить стану після паузи на останньому такті (`currentTick = roundTickLimit`): жодна з умов `advanceTick()` не виконувалась би. З історією відновлення повертає в `LimitReached`, якщо пауза була там.
- **Перезапуск** (`restartRound()`) виходить із `Running` та `Paused` до `Ready` і не збільшує `roundNumber`. Дія входу `Ready` скидає `currentTick` та позиції учасників (`resetTo`), тому однакова для перезапуску й нового раунду. Історія при цьому не використовується: наступний `start()` завжди входить через початковий перехід у `Simulating`.
- **Закриття запису** виконує перехід `finishRound()` дією `recording.close()`. Охоронна умова `goalReached or currentTick = roundTickLimit` перекриває обидва випадки завершення раунду: ціль досягнуто або час вичерпано. У `LimitReached` умова виконується завжди, у `Simulating` лише за досягнутої цілі.
- **Вибір після `RoundFinished`** задано трьома взаємовиключними охоронними умовами, які разом охоплюють усі варіанти: `complete()` за досягнутої цілі, `prepareNextRound()` за недосягнутої цілі та `roundNumber <= cloneLimit`, `fail()` за недосягнутої цілі та `roundNumber > cloneLimit`. Якщо ціль досягнуто на останньому такті, `goalReached` має пріоритет над вичерпанням часу (як у lab04).
- **Кінцевий псевдостан** після `Completed` та `Failed`: сеанс більше не приймає подій, а значення `status` залишається результатом сеансу.

### 3.5. Таблиця станів і переходів

| № | З якого стану | Подія [умова] | До якого стану | Дія |
|---|---|---|---|---|
| 1 | початковий | створення сеансу | `Ready` | вхід: `currentTick = 0`, `resetTo(startX, startY)` |
| 2 | `Ready` | `start()` | `Running` → `Simulating` | вхід: `inputEnabled = true` |
| 3 | `Simulating` | `advanceTick() [!goalReached and currentTick + 1 < roundTickLimit]` | `Simulating` (внутрішній) | `currentTick++` |
| 4 | `Simulating` | `advanceTick() [!goalReached and currentTick + 1 = roundTickLimit]` | `LimitReached` | `currentTick++` |
| 5 | `Running` (будь-який підстан) | `pause()` | `Paused` | вихід: `inputEnabled = false`; запамʼятовується підстан |
| 6 | `Paused` | `resume()` | `Running` → останній підстан (`[H]`) | вхід: `inputEnabled = true` |
| 7 | `Running` | `restartRound()` | `Ready` | відкинути незавершений запис |
| 8 | `Paused` | `restartRound()` | `Ready` | відкинути незавершений запис |
| 9 | `Running` | `finishRound() [goalReached or currentTick = roundTickLimit]` | `RoundFinished` | `recording.close()`; вихід: `inputEnabled = false` |
| 10 | `RoundFinished` | `complete() [goalReached]` | `Completed` | створити `Playthrough` |
| 11 | `RoundFinished` | `prepareNextRound() [!goalReached and roundNumber <= cloneLimit]` | `Ready` | `roundNumber++`, створити `Clone` |
| 12 | `RoundFinished` | `fail() [!goalReached and roundNumber > cloneLimit]` | `Failed` | немає |
| 13 | `Completed` | завершення | кінцевий псевдостан | немає |
| 14 | `Failed` | завершення | кінцевий псевдостан | немає |

Реакція на кожну подію з кожного стану (прочерк означає, що подія в цьому стані не обробляється):

| Стан | `start` | `advanceTick` | `pause` | `resume` | `restartRound` | `finishRound` | `complete` | `prepareNextRound` | `fail` |
|---|---|---|---|---|---|---|---|---|---|
| `Ready` | `Simulating` | — | — | — | — | — | — | — | — |
| `Simulating` | — | `Simulating` або `LimitReached` | `Paused` | — | `Ready` | `RoundFinished` (за `goalReached`) | — | — | — |
| `LimitReached` | — | — | `Paused` | — | `Ready` | `RoundFinished` | — | — | — |
| `Paused` | — | — | — | `Simulating` або `LimitReached` | `Ready` | — | — | — | — |
| `RoundFinished` | — | — | — | — | — | — | `Completed` (за `goalReached`) | `Ready` (за умовою) | `Failed` (за умовою) |
| `Completed`, `Failed` | — | — | — | — | — | — | — | — | — |

### 3.6. Проходження двох послідовностей подій
Для наочності прийнято `roundTickLimit = 3`, `cloneLimit = 1`, початкове `roundNumber = 1`.

**Послідовність А: пауза на останньому такті, клон і успіх у другому раунді.**

| Крок | Подія | Стан після події | `currentTick`, `roundNumber` |
|---|---|---|---|
| 0 | створення сеансу | `Ready` | 0, 1 |
| 1 | `start()` | `Running` / `Simulating` | 0, 1 |
| 2 | `advanceTick()` (0 + 1 < 3) | `Simulating` | 1, 1 |
| 3 | `advanceTick()` (1 + 1 < 3) | `Simulating` | 2, 1 |
| 4 | `advanceTick()` (2 + 1 = 3) | `Running` / `LimitReached` | 3, 1 |
| 5 | `pause()` | `Paused` (історія: `LimitReached`) | 3, 1 |
| 6 | `resume()` | `Running` / `LimitReached` | 3, 1 |
| 7 | `finishRound()` (`currentTick = roundTickLimit`) | `RoundFinished`, запис закрито | 3, 1 |
| 8 | `prepareNextRound()` (ціль не досягнуто, 1 ≤ 1) | `Ready`, створено клона | 0, 2 |
| 9 | `start()` | `Running` / `Simulating` | 0, 2 |
| 10 | `advanceTick()` (персонаж досягає цілі) | `Simulating` | 1, 2 |
| 11 | `finishRound()` (`goalReached`) | `RoundFinished` | 1, 2 |
| 12 | `complete()` | `Completed` | 1, 2 |
| 13 | завершення | кінцевий псевдостан | |

**Послідовність Б: перезапуск із паузи та поразка.**

| Крок | Подія | Стан після події | `currentTick`, `roundNumber` |
|---|---|---|---|
| 0 | створення сеансу | `Ready` | 0, 1 |
| 1 | `start()` | `Running` / `Simulating` | 0, 1 |
| 2 | `advanceTick()` | `Simulating` | 1, 1 |
| 3 | `pause()` | `Paused` (історія: `Simulating`) | 1, 1 |
| 4 | `restartRound()` | `Ready`, запис відкинуто | 0, 1 |
| 5 | `start()` | `Running` / `Simulating` (початковий перехід, не історія) | 0, 1 |
| 6 | `advanceTick()` ×3 | `Running` / `LimitReached` | 3, 1 |
| 7 | `finishRound()` | `RoundFinished` | 3, 1 |
| 8 | `prepareNextRound()` (1 ≤ 1) | `Ready`, створено клона | 0, 2 |
| 9 | `start()` | `Running` / `Simulating` | 0, 2 |
| 10 | `advanceTick()` ×3 | `Running` / `LimitReached` | 3, 2 |
| 11 | `finishRound()` | `RoundFinished` | 3, 2 |
| 12 | `fail()` (2 > 1) | `Failed` | 3, 2 |
| 13 | завершення | кінцевий псевдостан | |

Реакція на кожну подію в кожному стані однозначна: умови переходів 3 і 4 взаємовиключні (випадок `goalReached` для `advanceTick()` свідомо не оброблено, п. 3.7), а умови переходів 10, 11 і 12 взаємовиключні й разом охоплюють усі варіанти.

### 3.7. Навмисно відсутні переходи

| Відсутній перехід | Бізнес-правило |
|---|---|
| `Running` → `Completed` або `Failed` без `RoundFinished` | результат сеансу визначається лише після закриття запису раунду: `Playthrough` посилається на закриті записи (множинність `1..*` у lab02) |
| `restartRound()` зі `RoundFinished`, `Completed`, `Failed` | перезапуск (UC4) відкидає лише **незавершений** запис. Закритий запис раунду вже може бути основою для клона, а завершений сеанс має фіксовану контрольну суму |
| `advanceTick()` у `LimitReached`, `Paused`, `RoundFinished` | кількість тактів раунду обмежена `roundTickLimit`; у паузі та після завершення час не йде, інакше порушується детермінованість |
| `advanceTick()` у `Simulating` за `goalReached` | після досягнення цілі раунд може лише завершитися (`finishRound()`) |
| `pause()` у `Ready` і `RoundFinished` | немає симуляції, яку можна призупинити |
| вихід із `Completed` та `Failed` | завершений сеанс незмінний; для нової спроби створюють новий `GameSession` |

### 3.8. Що відображено на діаграмі

| Елемент | Реалізація |
|---|---|
| стани | вісім: `Ready`, `Simulating`, `LimitReached`, `Paused`, `RoundFinished`, `Completed`, `Failed` та складений `Running` |
| складений стан | `Running`: `Simulating` → `LimitReached` |
| історія | `[H]` у `Running`, подія `pause()` призупиняє, `resume()` відновлює |
| охоронні умови | переходи 3, 4, 9, 10, 11, 12 |
| дії входу та виходу | `Ready` (вхід), `Running` (вхід і вихід) |
| внутрішній перехід | `advanceTick()` у `Simulating` |
| кінцевий псевдостан | після `Completed` та `Failed` |
| відсутні переходи | пояснено в п. 3.7 |

### 3.9. Узгодженість подій із методами `GameSession`

| Подія діаграми | Операція в `lab02_classes.puml` |
|---|---|
| `start()` | `start()` |
| `advanceTick()` | `advanceTick()` |
| `pause()` | `pause()` (додано) |
| `resume()` | `resume()` (додано) |
| `restartRound()` | `restartRound()` |
| `finishRound()` | `finishRound()` |
| `complete()` | `complete()` |
| `prepareNextRound()` | `prepareNextRound()` (додано) |
| `fail()` | `fail()` (додано) |

Операції `computeChecksum()` та `verifyChecksum()` не змінюють стан, тому на діаграмі їх не показано. Дії переходів використовують наявні операції та атрибути: `SimulationEntity.resetTo()`, `PlayerCharacter.inputEnabled`, `Recording.close()`, `Level.isGoal()`, `Level.cloneLimit`, `Level.roundTickLimit`.

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| `SessionStatus` | lab02, lab04 | додано значення `Paused`; решту значень збережено |
| `GameSession` | lab02 | додано операції `pause()`, `resume()`, `prepareNextRound()`, `fail()`; оновлено `lab02_classes.puml`, блок коду та згадку в `lab02_report.md`, `glossary.md` |
| відкрите питання про `RoundFinished` → `Ready` / `Failed` | lab04 | розвʼязано операціями `prepareNextRound()` та `fail()` з охоронними умовами за `cloneLimit` |
| `restartRound()`, `finishRound()`, `complete()` | lab02, lab04 | узгоджено з діаграмою діяльності: перезапуск не змінює `roundNumber`, закриття запису відбувається до вибору результату |
| `PlayerCharacter.inputEnabled` | lab02, lab03 | вперше повʼязано зі станом сеансу (дії входу й виходу `Running`) |
| `Level.roundTickLimit`, `Level.cloneLimit`, `Level.isGoal()` | lab02 | використано в охоронних умовах |
| UC1, UC4 | lab01 | пауза не передбачена жодним варіантом використання; `lab01` не змінено, тому пауза не описана в специфікаціях UC |
| знімок обʼєктів `session1` | lab03 | не змінюється: стан `Running` і значення `roundNumber = 2` допустимі |

## 5. Використання ШІ
Я використав ШІ для чернетки діаграми станів `GameSession` і тексту звіту. Стан `Paused` з історією `[H]`, а також операції `prepareNextRound()` і `fail()` були вже в чернетці: без паузи в моделі не було події, яка осмислено використовувала б псевдостан історії, а дві інші операції закривали відкрите питання lab04. Пауза не передбачена варіантами використання lab01, тому я зазначив це в розділі 4.

Під час перевірки в PlantUML 1.2020.02 я виявив і виправив такі недоліки чернетки:

- одинарне оголошення `[H]` у складеному стані не компілювалося, тому я записав історію як ціль переходу `Paused --> [H]` усередині блоку `Running`;
- у першому рендері переходи `start()` і `pause()` накладалися, а підписи було важко зіставити, тому я додав напрями стрілок і розбив довгі підписи на рядки.

## 6. Висновки
Життєвий цикл `GameSession` змодельовано вісьмома станами зі складеним станом `Running`, історією, діями входу й виходу, внутрішнім переходом та охоронними умовами; умови вибору результату раунду взаємовиключні й разом вичерпні. Побудова виявила прогалину моделі класів: без `prepareNextRound()` і `fail()` сеанс не міг вийти зі стану `RoundFinished` за правилами lab04, а без `pause()` і `resume()` історія не мала б сенсу. Ці операції та значення `Paused` додано до моделі класів і словника. Таблиця проходження показала, що пауза на останньому такті не дає зайвого такту, перезапуск не збільшує номер раунду, а поразка настає лише після вичерпання ліміту клонів.
