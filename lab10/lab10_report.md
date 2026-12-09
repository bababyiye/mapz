# Лабораторна робота №10. BPMN-модель бізнес-процесу та генерація тест-кейсів на основі моделей

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача «Clone Army» (див. [lab01](../lab01/lab01_report.md))

## 1. Мета

Побудувати стандартизовану BPMN 2.0 XML-модель наскрізного бізнес-процесу «Проходження рівня з часовими клонами та публікація результату» з пулами, доріжками, подіями повідомлень, межовим таймером, паралельним розгалуженням і циклами з гарантованим виходом (усуваючи розбіжності верифікації Лаб. №8), а також систематично вивести набір тест-кейсів на основі моделей (MBT) із пронумерованої діаграми станів `GameSession` та BPMN-моделі для подальшої автоматизації в Лаб. №11.

## 2. Вихідні дані

Використано акторів та варіанти використання UC1–UC4, UC6–UC8 із [lab01_usecase.puml](../lab01/lab01_usecase.puml), доменні класи й переліки з [lab02_classes.puml](../lab02/lab02_classes.puml) і [словника моделі](../glossary.md), діаграму діяльності UC1 з [lab04_activity.puml](../lab04/lab04_activity.puml), діаграму станів `GameSession` із [lab05_session_state.puml](../lab05/lab05_session_state.puml), сценарії взаємодії з [lab06](../lab06/lab06_report.md), формальні обмеження лічильників із [lab07_spec_z.txt](../lab07/lab07_spec_z.txt), перелік розбіжностей `Р1`–`Р6` із [lab08](../lab08/lab08_report.md) та архітектурні контейнери й цикломатичну складність `V(G) = 11` із [lab09](../lab09/lab09_report.md).

## 3. Виконання роботи

### Частина А. BPMN 2.0 модель бізнес-процесу

#### 3.1. Опис бізнес-процесу, пулів, доріжок, подій та шлюзів

Файл моделі: [lab10_process.bpmn](lab10_process.bpmn).

Модель формалізує наскрізний бізнес-процес «Проходження рівня з часовими клонами та публікація результату» від вибору рівня гравцем до серверної повторної симуляції й оновлення фінального статусу проходження. Модель відповідає нотації BPMN 2.0.2 та містить повний розділ графічного розміщення `bpmndi:BPMNDiagram` із взаємно неперетинними координатами всіх вузлів.

**Склад учасників (3 пули та 4 доріжки):**
1. **«Гравець (Player / RegisteredPlayer)» (`Participant_Player`)** — згорнутий пул зовнішнього актора, який ініціює сеанс вибором рівня й отримує підсумкові повідомлення про публікацію або поразку.
2. **«DesktopClient» (`Participant_DesktopClient`)** — розгорнутий пул клієнтського застосунку, поділений на дві доріжки:
   - `Lane_ClientUI` («Інтерфейс користувача та кеш»): прийом запиту старту, завантаження карти, приймання команд раунду й перезапуску, візуалізація досягнення цілі, надсилання проходження на сервер, очікування вердикту, оновлення локального статусу та інформування про поразку;
   - `Lane_SimulationCore` («Локальне ядро симуляції (SimulationCore)»): потактове виконання симуляції та кроків клонів, скидання й підготовка повторних раундів із контролем ліміту перезапусків, закриття запису `Recording`, перевірка ліміту клонів, обчислення контрольної суми та формування `Playthrough [Local]`.
3. **«ServerApplication» (`Participant_ServerApp`)** — розгорнутий пул серверного модульного моноліту (відповідає контейнеру Лаб. №9), поділений на дві доріжки:
   - `Lane_ApiCatalog` («API та каталог (ApiGatewayModule / LevelCatalogModule)»): прийом пакета публікації, перевірка токена й завантаження версії карти рівня, збереження підтвердженого `Playthrough [Published]`, надсилання вердикту клієнту;
   - `Lane_Verification` («Сервіс верифікації та публікації (PublicationModule / SimulationCore)»): повторна детермінована симуляція `replay(level)`, звіряння контрольної суми, переведення у `Rejected` або фіксація тайм-ауту (`Local`).

**Кількісні характеристики елементів BPMN-моделі:**
- **Завдання (`20` завдань `4` типів):** `serviceTask` (`12`), `task` (`4`), `userTask` (`2`), `sendTask` (`2`).
- **Події (`7` подій):** `2` початкові події-повідомлення (`id_SE_Client`, `id_SE_Server`), `3` кінцеві події (`id_EE_Published` і `id_EE_Server` із `messageEventDefinition` та `id_EE_Failed`), `1` проміжна подія-приймач повідомлення (`id_ICE_Verdict`: «Вердикт отримано») та `1` переривна межова подія-таймер (`id_TM_Verify` з `timerEventDefinition`, `PT5S`, `cancelActivity="true"`) на завданні `replay(level)` для обмеження часу серверної верифікації.
- **Шлюзи (`12` шлюзів):** пара паралельних шлюзів `parallelGateway` (`id_PG_Split` / `id_PG_Join`) для паралельного обчислення контрольної суми `computeChecksum()` та показу досягнення цілі гравцю; `10` ексклюзивних шлюзів `exclusiveGateway` (`6` розгалужень рішень і `4` вузли злиття), серед яких реалізовано три цикли з гарантованим виходом:
  1. внутрішній цикл тактів через шлюз «Ціль або `currentTick = roundTickLimit`?» (`currentTick` зростає на кожній ітерації до `roundTickLimit`);
  2. цикл перезапуску через шлюз «Ліміт перезапусків вичерпано?» (`restartCount < maxRestarts`), що гарантує вихід із циклу `restartRound()` у стан поразки після досягнення порогу `maxRestarts`;
  3. цикл раундів через шлюз «Можна створити клона (`roundNumber <= cloneLimit`)?» перед `roundNumber++`.
- **Потоки:** `43` потоки послідовності `sequenceFlow` (виключно всередині відповідних пулів) та `5` потоків повідомлень `messageFlow` (`m1`–`m5`, виключно між різними пулами).

Автоматична перевірка XML-структури моделі (`lab10_process.bpmn`) підтвердила унікальність усіх `207` ідентифікаторів `id`, повну симетричність посилань `incoming`/`outgoing`, відсутність міжпулових `sequenceFlow`, наявність усіх елементів у `bpmndi:BPMNDiagram` і відсутність накладань графічних фігур у межах доріжок.

#### 3.2. Таблиця узгодженості з діаграмою діяльності Лаб. 4 та усунення розбіжностей Лаб. 8

| № | Елемент діаграми діяльності (`lab04_activity.puml`) | Відображення у BPMN-моделі (`lab10_process.bpmn`) | Характер узгодження та усунені розбіжності Лаб. №8 |
|---|---|---|---|
| 1 | Доріжки «Гравець», «Клієнт застосунку», «Ядро симуляції» | Згорнутий пул `Participant_Player`; пул `Participant_DesktopClient` із доріжками `Lane_ClientUI` та `Lane_SimulationCore` | Розділено зовнішнього актора та внутрішні ролі клієнта; додано окремий пул `Participant_ServerApp` (`Lane_ApiCatalog`, `Lane_Verification`) |
| 2 | Початковий крок вибору рівня та завантаження карти (`Ready`) | Потік повідомлення `m1` → `id_SE_Client` → `id_XOR_MergeStart` → `id_T1` («Завантажити карту та початковий стан») | Узгоджено; запуск процесу оформлено як подію-повідомлення від пулу гравця |
| 3 | Внутрішній цикл тактів (команди гравця, клони, оновлення такту, перевірка цілі) | Вузол `id_T2` → цикл `id_XOR_MergeTick` → `id_T3` → `id_XOR_Restart` → `id_XOR_TickEnd` («Ціль або `currentTick = roundTickLimit`?») | Узгоджено семантику скінченного циклу тактів і пріоритету `goalReached` на останньому такті |
| 4 | Цикл перезапуску `restartRound()` без обмеження повторів | Гілка `id_XOR_Restart` (`так`) → `id_T4` («Відкинути незавершений запис») → шлюз `id_XOR_MaxRestarts` («Ліміт перезапусків вичерпано?») → `id_T5` (`restartCount++`) або `id_T_FailRestart` → `id_EE_Failed` | **Усунено розбіжність `Р3` (Лаб. №8):** додано лічильник `restartCount < maxRestarts` із гарантованим виходом, що усуває нескінченну трасу-«ласо» порушення живучості (`LivenessWithFairness`) |
| 5 | Зовнішній цикл раундів з умовою `roundNumber <= cloneLimit?` у кінці `repeat while` | Шлюз `id_XOR_Goal` (`ні`) → `id_XOR_Clones` («Можна створити клона (`roundNumber <= cloneLimit`)?») → `id_T7` («Створити клона (`roundNumber++`)») або `id_T8` («Позначити рівень непройденим (`Failed`)») | **Усунено розбіжність `Р4` (Лаб. №8):** перевірка `roundNumber <= cloneLimit` перенесена явно перед інкрементом `roundNumber++`, що узгоджує кількість раундів з інваріантом `1..cloneLimit + 1` (Лаб. №7–8) |
| 6 | Блок `fork` / `join`: обчислення контрольної суми та показ досягнення цілі | Паралельні шлюзи `id_PG_Split` → (`id_T9a` `computeChecksum()` ‖ `id_T9b` «Показати досягнення цілі») → `id_PG_Join` | Повністю узгоджено паралельне виконання та безумовну синхронізацію гілок перед формуванням `Playthrough` |
| 7 | Повідомлення про поразку (`Failed`) та завершення `stop` | `id_XOR_MergeFail` → `id_T10` (`sendTask`: «Повідомити гравця про поразку») → `id_EE_Failed` + потік `m5` до `Participant_Player` | Узгоджено обидва джерела поразки (вичерпання ліміту клонів і ліміту перезапусків) |
| 8 | Формування і локальне збереження `Playthrough [Local]` (кінець UC1 у Лаб. №4) | Продовження процесу після `id_T11`: `id_T12` (`m2`) → серверна перевірка `id_TS1`–`id_TS4` у `Participant_ServerApp` → `m3` → `id_ICE_Verdict` → `id_T13` → `id_EE_Published` (`m4`) | Розширено сценарієм Б Лаб. №6 (UC8, UC6): додано міжпулову взаємодію клієнта й сервера з проміжною подією очікування вердикту |
| 9 | Відсутній контроль тривалості повторної серверної верифікації | Переривний межовий таймер `id_TM_Verify` (`PT5S`) на завданні `id_TS2` (`replay(level)`) → `id_TS5` («Зафіксувати тайм-аут (статус `Local`)») | Додано механізм відмовостійкості згідно зі Сценарієм 4 Лаб. №9 (автономне збереження статусу `Local`) |

---

### Частина Б. Тест-кейси на основі моделей (MBT)

#### 3.3. Пронумерована діаграма станів `GameSession`

Файл моделі: [lab10_session_state_numbered.puml](lab10_session_state_numbered.puml).

Діаграма повністю зберігає структуру, ідентифікатори станів, дії входу/виходу, історію `[H]` та охоронні умови з [lab05_session_state.puml](../lab05/lab05_session_state.puml), доповнюючи їх ідентифікаторами керованих подіями переходів `T1`–`T10` та внутрішнього переходу `I1`. Початковий перехід `[*] --> Ready` і кінцеві переходи `Completed --> [*]` та `Failed --> [*]` залишено структурними без окремої події.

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
  Simulating : I1: advanceTick() [!goalReached and\ncurrentTick + 1 < roundTickLimit] / currentTick++
  Simulating --> LimitReached : T2: advanceTick() [!goalReached and\ncurrentTick + 1 = roundTickLimit] / currentTick++
  Paused --> [H] : T4: resume()
}
Running : entry / player.inputEnabled = true
Running : exit / player.inputEnabled = false

Ready -down-> Running : T1: start()
Running -right-> Paused : T3: pause()
Running -up-> Ready : T5: restartRound() /\ndiscard unfinished Recording
Paused -up-> Ready : T6: restartRound() /\ndiscard unfinished Recording
Running -down-> RoundFinished : T7: finishRound() [goalReached or\ncurrentTick = roundTickLimit] /\nrecording.close()
RoundFinished -left-> Ready : T8: prepareNextRound() [!goalReached and\nroundNumber <= cloneLimit] /\nroundNumber++; create Clone
RoundFinished -down-> Completed : T9: complete() [goalReached] /\ncreate Playthrough
RoundFinished -down-> Failed : T10: fail() [!goalReached and\nroundNumber > cloneLimit]
Completed -down-> [*]
Failed -down-> [*]

note right of Completed
  goalReached = level.isGoal(player.x, player.y)
end note
@enduml
```

Синтаксичну коректність файлу перевірено командою `plantuml -checkonly lab10/lab10_session_state_numbered.puml` (`exit = 0`).

#### 3.4. Повна матрична таблиця «стан × подія»

Матриця охоплює всі `7` конкретних станів життєвого циклу `GameSession` (`Ready`, `Simulating`, `LimitReached`, `Paused`, `RoundFinished`, `Completed`, `Failed`) та всі `9` подій класу `GameSession` (разом `63` клітинки). Порожні клітинки, позначені `—`, визначають **приховані шляхи (*sneak paths*)** — `50` заборонених комбінацій «стан × подія», за яких подія має бути відхилена без зміни стану та без виклику побічних дій. Для `Paused` додатково зазначено залежність повернення від запамʼятованої історії `[H]` (`Simulating` або `LimitReached`).

| Подія \ Стан | `Ready` | `Simulating` (у `Running`) | `LimitReached` (у `Running`) | `Paused` | `RoundFinished` | `Completed` | `Failed` |
|---|---|---|---|---|---|---|---|
| `start()` | **T1** → `Simulating` | — | — | — | — | — (`ТК-21`) | — |
| `advanceTick()` | — | **I1** `[!goalReached ∧ currentTick+1 < roundTickLimit]` → `Simulating` / **T2** `[!goalReached ∧ currentTick+1 = roundTickLimit]` → `LimitReached` | — (`ТК-14`) | — (`ТК-19`) | — | — | — |
| `pause()` | — | **T3** → `Paused` (`[H]=Simulating`) | **T3** → `Paused` (`[H]=LimitReached`) | — | — | — | — |
| `resume()` | — | — | — | **T4** → `[H]` (`Simulating` / `LimitReached`) | — | — | — |
| `restartRound()` | — | **T5** → `Ready` | **T5** → `Ready` | **T6** → `Ready` | — (`ТК-20`) | — | — |
| `finishRound()` | — (`ТК-18`) | **T7** `[goalReached]` → `RoundFinished` | **T7** `[currentTick = roundTickLimit]` → `RoundFinished` | — | — | — | — |
| `prepareNextRound()` | — | — | — | — | **T8** `[!goalReached ∧ roundNumber ≤ cloneLimit]` → `Ready` | — | — (`ТК-22`) |
| `complete()` | — | — | — | — | **T9** `[goalReached]` → `Completed` | — | — |
| `fail()` | — | — | — | — | **T10** `[!goalReached ∧ roundNumber > cloneLimit]` → `Failed` | — | — |

#### 3.5. Уточнення охоронних умов

Для побудови детермінованих граничних тестів охоронні умови діаграми станів [lab05_session_state.puml](../lab05/lab05_session_state.puml) уточнено до точних числових формул із урахуванням інваріантів Лаб. №7 (`lab07_spec_z.txt`):

1. **Охоронна умова межі тактів (`I1` та `T2` для `advanceTick()`):**
   - Межі параметрів: $roundTickLimit \in [1, 3600] \cap \mathbb{Z}$, $0 \le currentTick \le roundTickLimit$, $goalReached = level.isGoal(player.x, player.y)$.
   - Передумова прийняття `advanceTick()` у `Simulating`: $\neg goalReached \land (currentTick < roundTickLimit)$.
   - Розбиття на взаємовиключні гілки:
     - `I1` (залишення в `Simulating`): $\neg goalReached \land (currentTick + 1 < roundTickLimit)$, тобто $0 \le currentTick \le roundTickLimit - 2$.
     - `T2` (перехід у `LimitReached`): $\neg goalReached \land (currentTick + 1 = roundTickLimit)$, тобто $currentTick = roundTickLimit - 1$.
   - За $currentTick = roundTickLimit$ сеанс перебуває в `LimitReached`, і подальший виклик `advanceTick()` відхиляється (див. `TickLimitReachedError` у Лаб. №7).
   - **Обрана межа для граничних тестів (`roundTickLimit = 3`):**
     - на `1` менше межі: $currentTick = 1$ ($1 + 1 = 2 < 3 \Rightarrow$ виконується `I1`, `ТК-12`);
     - рівно на межі: $currentTick = 2$ ($2 + 1 = 3 = 3 \Rightarrow$ виконується `T2`, `ТК-13`);
     - на `1` більше межі: $currentTick = 3$ (стан `LimitReached`, виклик `advanceTick()` відхиляється, `ТК-14`).

2. **Охоронна умова завершення раунду (`T7` для `finishRound()`):**
   - $goalReached \lor (currentTick = roundTickLimit)$.
   - У підстані `LimitReached` рівність $currentTick = roundTickLimit$ виконується завжди; у підстані `Simulating` перехід дозволений лише за $goalReached = \text{true}$. Якщо ціль досягнуто на останньому кроці симуляції такту $currentTick = roundTickLimit$, то встановлюється $goalReached = \text{true}$, і в стані `RoundFinished` перемога (`T9`) має безумовний пріоритет над поразкою або створенням клона.

3. **Охоронна умова ліміту клонів (`T8` для `prepareNextRound()` і `T10` для `fail()`):**
   - Межі параметрів: $cloneLimit \in [0, 10] \cap \mathbb{Z}$, $1 \le roundNumber \le cloneLimit + 1$.
   - Повна дизʼюнкція взаємовиключних умов виходу зі стану `RoundFinished`:
     - `T9` (`complete()`): $goalReached$;
     - `T8` (`prepareNextRound()`): $\neg goalReached \land (roundNumber \le cloneLimit)$;
     - `T10` (`fail()`): $\neg goalReached \land (roundNumber > cloneLimit)$ (що за інваріантом еквівалентно $roundNumber = cloneLimit + 1$).
   - **Обрана межа для граничних тестів (`cloneLimit = 2`):**
     - на `1` менше межі: $roundNumber = 1$ ($1 < 2 \Rightarrow$ виконується `T8`, `roundNumber` стає `2`, `ТК-15`);
     - рівно на межі: $roundNumber = 2$ ($2 \le 2 \Rightarrow$ виконується `T8`, `roundNumber` стає `3`, `ТК-16`);
     - на `1` більше межі: $roundNumber = 3$ ($3 > 2 \Rightarrow$ `T8` відхиляється, виконується `T10`, `ТК-17`).

#### 3.6. Набір тест-кейсів (`ТК-01`–`ТК-23`)

У Лаб. №9 цикломатичну складність розгорнутого графа станів `GameSession` (із розділенням `Running` на `Simulating`/`LimitReached` і `Paused` за `[H]`) обчислено як **`V(G) = 11`**. Тому перші **`11` тест-кейсів (`ТК-01`–`ТК-11`)** спроєктовано як лінійно незалежні **базові шляхи**, що разом покривають усі `10` переходів `T1`–`T10`, внутрішній перехід `I1` та всі `19` ребер розгорнутого графа. Наступні **`12` тест-кейсів (`ТК-12`–`ТК-23`)** перевіряють граничні значення (`6` тестів), приховані шляхи (`5` тестів) та ізольований внутрішній перехід (`1` тест). Усі `23` тест-кейси збережено у файлі [lab10_test_cases.csv](lab10_test_cases.csv) (UTF-8, роздільник `;`).

| ID | Назва | Вид | Передумова | Кроки | Очікуваний результат | Покриття моделі |
|---|---|---|---|---|---|---|
| `ТК-01` | Пряме проходження першого раунду з досягненням цілі | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `currentTick = 0`, `roundTickLimit = 3`, `cloneLimit = 1`, `goalReached = false`) | `start()`; `advanceTick()` [`0→1`, `goalReached=false`]; `advanceTick()` [`1→2`, `goalReached=true`]; `finishRound()`; `complete()` | Послідовність станів: `Ready` → `Simulating` → `RoundFinished` → `Completed`; запис закрито (`closed = true`); створено `Playthrough`; `inputEnabled` вмикався та вимикався по 1 разу | `T1`, `I1`, `T7` (із `Simulating`), `T9` |
| `ТК-02` | Проходження другого раунду з клоном після вичерпання часу | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `currentTick = 0`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` ×2 [`I1`]; `advanceTick()` [`2+1=3`, `T2`]; `finishRound()`; `prepareNextRound()`; `start()`; `advanceTick()` [`0→1`, `goalReached=true`]; `finishRound()`; `complete()` | Після раунду 1: `RoundFinished` → `Ready` (`roundNumber = 2`, створено `Clone`); після раунду 2: `Completed`; створено `Playthrough` із двома закритими `Recording` | `T1`, `I1`, `T2`, `T7` (із `LimitReached`), `T8`, `T9` |
| `ТК-03` | Пауза та відновлення через історію `[H]` у підстані `Simulating` | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` [`0→1`]; `pause()`; `resume()`; `advanceTick()` [`1→2`, `goalReached=true`]; `finishRound()`; `complete()` | Після `pause()` стан `Paused` і `inputEnabled = false`; після `resume()` відновлено підстан `Simulating` (`currentTick = 1`, `inputEnabled = true`); фінал `Completed` | `T1`, `I1`, `T3` (із `Simulating`), `T4` (до `Simulating`), `T7`, `T9` |
| `ТК-04` | Пауза та відновлення через історію `[H]` у підстані `LimitReached` | Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` ×2 [`I1`]; `advanceTick()` [`2+1=3`, `T2`]; `pause()`; `resume()`; `finishRound()`; `prepareNextRound()`; `start()`; `advanceTick()` [`goalReached=true`]; `finishRound()`; `complete()` | Після `pause()` запамʼятовано історію `LimitReached`; `resume()` повертає у `LimitReached` (не в `Simulating`) за `currentTick = 3`; раунд 2 завершується у `Completed` | `T1`, `I1`, `T2`, `T3` (із `LimitReached`), `T4` (до `LimitReached`), `T7`, `T8`, `T9` |
| `ТК-05` | Перезапуск раунду з підстану `Simulating` і подальша перемога | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` [`0→1`]; `restartRound()`; `start()`; `advanceTick()` [`0→1`, `goalReached=true`]; `finishRound()`; `complete()` | `restartRound()` відкидає незавершений `Recording`, повертає в `Ready` (`currentTick = 0`, `roundNumber = 1`, `inputEnabled = false`); повторна спроба завершується `Completed` | `T1`, `I1`, `T5` (із `Simulating`), `T7`, `T9` |
| `ТК-06` | Перезапуск раунду з підстану `LimitReached` без зміни номера раунду | Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` ×3 [`I1`, `T2`]; `restartRound()`; `start()`; `advanceTick()` [`goalReached=true`]; `finishRound()`; `complete()` | У `LimitReached` подія `restartRound()` відкидає запис і скидає `currentTick = 0` без створення `Clone` (`roundNumber` лишається `1`); фінал `Completed` | `T1`, `I1`, `T2`, `T5` (із `LimitReached`), `T7`, `T9` |
| `ТК-07` | Перезапуск раунду зі стану `Paused` (після `Simulating`) | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` [`0→1`]; `pause()`; `restartRound()`; `start()`; `advanceTick()` [`goalReached=true`]; `finishRound()`; `complete()` | Зі стану `Paused` подія `restartRound()` переводить у `Ready`, відкидає запис, зберігає `roundNumber = 1`; повторний старт веде до `Completed` | `T1`, `I1`, `T3`, `T6`, `T7`, `T9` |
| `ТК-08` | Перезапуск зі стану `Paused` (після `LimitReached`) і скидання історії `[H]` | Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` ×3 [`I1`, `T2`]; `pause()`; `restartRound()`; `start()` | Після `restartRound()` стан `Ready` (`currentTick = 0`); подальший `start()` входить у початковий підстан `Simulating` (а не у `LimitReached` через стару історію `[H]`) | `T1`, `I1`, `T2`, `T3` (із `LimitReached`), `T6` (із `Paused`) |
| `ТК-09` | Поразка у першому раунді за нульового ліміту клонів | Покриття переходів / Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 0`) | `start()`; `advanceTick()` ×2 [`I1`]; `advanceTick()` [`T2`, `goalReached=false`]; `finishRound()`; `fail()` | За умов `!goalReached` і `roundNumber (1) > cloneLimit (0)` виконується `fail()`; кінцевий стан `Failed`; `Playthrough` не створено | `T1`, `I1`, `T2`, `T7`, `T10` |
| `ТК-10` | Поразка після вичерпання дозволеної кількості клонів | Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 1`) | `start()`; `advanceTick()` ×3; `finishRound()`; `prepareNextRound()`; `start()`; `advanceTick()` ×3 [`goalReached=false`]; `finishRound()`; `fail()` | У раунді 1 створено 1 клона (`roundNumber = 2`); після раунду 2 за `!goalReached` і `2 > 1` перехід у `Failed`; закрито `2` записи | `T1`, `I1`, `T2`, `T7`, `T8`, `T10` |
| `ТК-11` | Досягнення цілі на останньому такті та пріоритет перемоги | Базовий шлях | `GameSession` у стані `Ready` (`roundNumber = 1`, `roundTickLimit = 3`, `cloneLimit = 0`) | `start()`; `advanceTick()` ×2 [`I1`, `goalReached=false`]; `advanceTick()` [`2+1=3`, `T2`, крок на такті приводить у ціль: `goalReached=true`]; `finishRound()`; `complete()` | У `LimitReached` (`currentTick = 3`) з `goalReached = true` у `RoundFinished` перемагає `complete()` над `fail()`; кінцевий стан `Completed` | `T1`, `I1`, `T2`, `T7`, `T9` |
| `ТК-12` | Граничне значення тактів: на `1` менше за поріг `LimitReached` | Граничне значення | `GameSession` у підстані `Simulating` (`currentTick = 1`, `roundTickLimit = 3`, `goalReached = false`) | `advanceTick()` | Умова `1 + 1 = 2 < 3` істинна: спрацьовує `I1`, `currentTick = 2`, стан залишається `Simulating` | `I1` (межа тактів: `1 + 1 < 3`) |
| `ТК-13` | Граничне значення тактів: рівно на порозі `LimitReached` | Граничне значення | `GameSession` у підстані `Simulating` (`currentTick = 2`, `roundTickLimit = 3`, `goalReached = false`) | `advanceTick()` | Умова `2 + 1 = 3 = roundTickLimit` істинна: спрацьовує `T2`, `currentTick = 3`, перехід у підстан `LimitReached` | `T2` (межа тактів: `2 + 1 = 3`) |
| `ТК-14` | Граничне значення тактів: перевищення порогу в `LimitReached` | Граничне значення | `GameSession` у підстані `LimitReached` (`currentTick = 3`, `roundTickLimit = 3`, `goalReached = false`) | `advanceTick()` | Подію відхилено: `3 + 1 > 3`, у `LimitReached` перехід `advanceTick()` відсутній; `currentTick` залишається `3`, стан `LimitReached` | `T2` / межа тактів (`3 + 1 > 3`, відхилено) |
| `ТК-15` | Граничне значення клонів: на `1` менше від ліміту | Граничне значення | `GameSession` у стані `RoundFinished` (`roundNumber = 1`, `cloneLimit = 2`, `goalReached = false`) | `prepareNextRound()` | Умова `1 <= 2` істинна: спрацьовує `T8`, `roundNumber = 2`, створено `Clone`, стан `Ready` (`currentTick = 0`) | `T8` (межа клонів: `1 < 2`) |
| `ТК-16` | Граничне значення клонів: рівно на межі ліміту | Граничне значення | `GameSession` у стані `RoundFinished` (`roundNumber = 2`, `cloneLimit = 2`, `goalReached = false`) | `prepareNextRound()` | Умова `2 <= 2` істинна: спрацьовує `T8`, `roundNumber = 3`, створено другого `Clone`, стан `Ready` (`currentTick = 0`) | `T8` (межа клонів: `2 = 2`) |
| `ТК-17` | Граничне значення клонів: перевищення ліміту на `1` | Граничне значення | `GameSession` у стані `RoundFinished` (`roundNumber = 3`, `cloneLimit = 2`, `goalReached = false`) | `prepareNextRound()`; далі `fail()` | Виклик `prepareNextRound()` відхилено (`3 > 2`, стан лишається `RoundFinished` без нового `Clone`); наступний `fail()` переводить у `Failed` | `T8` (відхилено: `3 > 2`), `T10` (`3 > 2`) |
| `ТК-18` | Прихований шлях: завершення нерозпочатого раунду зі стану `Ready` | Негативний (прихований шлях) | `GameSession` у стані `Ready` (`currentTick = 0`, `roundNumber = 1`) | `finishRound()` | Подію відхилено; стан залишається `Ready`; нового закритого `Recording` не створено | комірка `Ready × finishRound()` |
| `ТК-19` | Прихований шлях: просування такту у стані паузи `Paused` | Негативний (прихований шлях) | `GameSession` у стані `Paused` (`currentTick = 1`, `roundTickLimit = 3`) | `advanceTick()` | Подію відхилено; стан залишається `Paused`; `currentTick` не змінюється (`1`); `inputEnabled` залишається `false` | комірка `Paused × advanceTick()` |
| `ТК-20` | Прихований шлях: перезапуск після закриття запису у `RoundFinished` | Негативний (прихований шлях) | `GameSession` у стані `RoundFinished` (запис закрито) | `restartRound()` | Подію відхилено; стан залишається `RoundFinished`; закритий `Recording` не відкидається | комірка `RoundFinished × restartRound()` |
| `ТК-21` | Прихований шлях: повторний запуск завершеного сеансу `Completed` | Негативний (прихований шлях) | `GameSession` у стані `Completed` (є `Playthrough`) | `start()` | Подію відхилено; стан залишається `Completed`; `inputEnabled` не вмикається | комірка `Completed × start()` |
| `ТК-22` | Прихований шлях: підготовка нового раунду зі стану `Failed` | Негативний (прихований шлях) | `GameSession` у стані `Failed` (`roundNumber = 2`, `cloneLimit = 1`) | `prepareNextRound()` | Подію відхилено; стан залишається `Failed`; новий `Clone` не створюється | комірка `Failed × prepareNextRound()` |
| `ТК-23` | Ізольований внутрішній перехід просування такту в `Simulating` | Внутрішній перехід | `GameSession` у підстані `Simulating` (`currentTick = 0`, `roundTickLimit = 5`, `goalReached = false`, `inputEnabled = true`) | `advanceTick()` | Стан залишається `Simulating`; `currentTick = 1`; дії `entry`/`exit` `Running` не виконуються (`inputEnabled` лишається `true` без перемикання) | `I1` |

#### 3.7. Матриця покриття «тест-кейс × перехід»

У матриці позначка `✔` означає виконання переходу в тест-кейсі, `○` — перевірку хибної охоронної умови (очікувана відмова переходу), а `×` у колонці «Приховані шляхи» — перевірку відхилення події в забороненому стані.

| Тест-кейс | `T1` | `T2` | `T3` | `T4` | `T5` | `T6` | `T7` | `T8` | `T9` | `T10` | `I1` | Приховані шляхи |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `ТК-01` | ✔ |  |  |  |  |  | ✔ |  | ✔ |  | ✔ |  |
| `ТК-02` | ✔ | ✔ |  |  |  |  | ✔ | ✔ | ✔ |  | ✔ |  |
| `ТК-03` | ✔ |  | ✔ | ✔ |  |  | ✔ |  | ✔ |  | ✔ |  |
| `ТК-04` | ✔ | ✔ | ✔ | ✔ |  |  | ✔ | ✔ | ✔ |  | ✔ |  |
| `ТК-05` | ✔ |  |  |  | ✔ |  | ✔ |  | ✔ |  | ✔ |  |
| `ТК-06` | ✔ | ✔ |  |  | ✔ |  | ✔ |  | ✔ |  | ✔ |  |
| `ТК-07` | ✔ |  | ✔ |  |  | ✔ | ✔ |  | ✔ |  | ✔ |  |
| `ТК-08` | ✔ | ✔ | ✔ |  |  | ✔ |  |  |  |  | ✔ |  |
| `ТК-09` | ✔ | ✔ |  |  |  |  | ✔ |  |  | ✔ | ✔ |  |
| `ТК-10` | ✔ | ✔ |  |  |  |  | ✔ | ✔ |  | ✔ | ✔ |  |
| `ТК-11` | ✔ | ✔ |  |  |  |  | ✔ |  | ✔ |  | ✔ |  |
| `ТК-12` |  |  |  |  |  |  |  |  |  |  | ✔ |  |
| `ТК-13` |  | ✔ |  |  |  |  |  |  |  |  |  |  |
| `ТК-14` |  | ○ |  |  |  |  |  |  |  |  |  | × (`LimitReached × advanceTick`) |
| `ТК-15` |  |  |  |  |  |  |  | ✔ |  |  |  |  |
| `ТК-16` |  |  |  |  |  |  |  | ✔ |  |  |  |  |
| `ТК-17` |  |  |  |  |  |  |  | ○ |  | ✔ |  |  |
| `ТК-18` |  |  |  |  |  |  |  |  |  |  |  | × (`Ready × finishRound`) |
| `ТК-19` |  |  |  |  |  |  |  |  |  |  |  | × (`Paused × advanceTick`) |
| `ТК-20` |  |  |  |  |  |  |  |  |  |  |  | × (`RoundFinished × restartRound`) |
| `ТК-21` |  |  |  |  |  |  |  |  |  |  |  | × (`Completed × start`) |
| `ТК-22` |  |  |  |  |  |  |  |  |  |  |  | × (`Failed × prepareNextRound`) |
| `ТК-23` |  |  |  |  |  |  |  |  |  |  | ✔ |  |
| **Разом ✔** | **11** | **8** | **4** | **2** | **2** | **2** | **10** | **5** | **8** | **3** | **13** | **6** |

Усі `10` переходів `T1`–`T10` та внутрішній перехід `I1` покриті мінімум двічі; зокрема, для `T3`, `T4`, `T5`, `T6`, `T7` перевірено як підстан `Simulating`, так і підстан `LimitReached` відповідно до розгорнутого графа Лаб. №9 (`V(G) = 11`).

#### 3.8. Сценарні тести з BPMN-моделі («Дано — Коли — Тоді»)

Сценарні тести виведено безпосередньо з [lab10_process.bpmn](lab10_process.bpmn); разом вони проходять **кожен вихід усіх `6` розгалужувальних ексклюзивних шлюзів**, паралельний блок `AND` і переривний межовий таймер `5 с`.

```text
Сценарій С-01: Успішне проходження в першому раунді та серверна публікація
  Дано зареєстрований гравець із дійсним токеном доступу обрав рівень (roundTickLimit = 10, cloneLimit = 1, maxRestarts = 3)
  Коли клієнт завантажує карту, гравець подає команди керування без перезапуску раунду,
       персонаж досягає цілі на такті 4, паралельно обчислюється контрольна сума та показується повідомлення про ціль,
       пакет проходження надсилається на сервер, і серверний replay(level) за 120 мс повертає ідентичну контрольну суму
  Тоді сервер зберігає Playthrough зі статусом Published, клієнт оновлює локальний статус і сповіщає гравця про успішну публікацію
  Покриває: «Перезапуск раунду?» = ні; «Ціль або currentTick = roundTickLimit?» = ні → так;
            «Ціль досягнута?» = так; AND-розгалуження/синхронізація; «Контрольні суми збігаються?» = так

Сценарій С-02: Перемога з клоном у другому раунді та відхилення публікації через розбіжність сум
  Дано гравець розпочав сеанс на рівні з roundTickLimit = 5, cloneLimit = 1
  Коли у раунді 1 час вичерпується без досягнення цілі, система створює клона та переходить до раунду 2,
       у раунді 2 гравець із клоном досягає цілі й надсилає пакет на сервер,
       але під час replay(level) обчислена контрольна сума не збігається з поданою (наприклад, модифікований запис)
  Тоді сервер позначає публікацію як Rejected і повертає вердикт клієнту; клієнт фіксує статус Rejected без потрапляння в публічний каталог
  Покриває: «Ціль досягнута?» = ні → так; «Можна створити клона (roundNumber <= cloneLimit)?» = так;
            «Контрольні суми збігаються?» = ні

Сценарій С-03: Поразка внаслідок вичерпання ліміту клонів
  Дано гравець розпочав сеанс на рівні з roundTickLimit = 3, cloneLimit = 0 (roundNumber = 1)
  Коли у раунді 1 досягнуто currentTick = 3 без досягнення цілі й закрито запис раунду
  Тоді перевірка можливості створення клона дає відмову (1 > 0), сеанс переходить у Failed,
       і клієнт надсилає гравцю повідомлення про поразку без звернення до сервера публікації
  Покриває: «Ціль або currentTick = roundTickLimit?» = так; «Ціль досягнута?» = ні;
            «Можна створити клона (roundNumber <= cloneLimit)?» = ні

Сценарій С-04: Перезапуск раунду в межах ліміту та успішне завершення
  Дано гравець перебуває в активному раунді (restartCount = 0, maxRestarts = 3)
  Коли на такті 2 гравець ініціює перезапуск раунду, система відкидає незавершений запис,
       перевіряє ліміт перезапусків (1 < 3), готує повторний раунд (restartCount = 1) і гравець у новій спробі досягає цілі
  Тоді рівень успішно пройдено зі збереженням коректного проходження та контрольної суми
  Покриває: «Перезапуск раунду?» = так; «Ліміт перезапусків вичерпано?» = ні

Сценарій С-05: Гарантований вихід із циклу перезапусків після вичерпання ліміту
  Дано гравець уже виконав два перезапуски в поточному раунді (restartCount = 2, maxRestarts = 3)
  Коли гравець утретє подає команду перезапуску, незавершений запис відкидається і restartCount досягає порогу maxRestarts = 3
  Тоді цикл перезапуску припиняється з фіксацією перевищення ліміту, клієнт надсилає гравцю повідомлення про поразку й завершує сеанс
  Покриває: «Перезапуск раунду?» = так; «Ліміт перезапусків вичерпано?» = так

Сценарій С-06: Переривання серверної верифікації за тайм-аутом (5 с)
  Дано гравець успішно пройшов великий рівень (3600 тактів, 10 клонів) і надіслав Playthrough на сервер
  Коли сервер завантажує карту й запускає replay(level), але обчислення під піковим навантаженням триває понад 5 с
  Тоді спрацьовує переривна межова подія-таймер «Тайм-аут верифікації 5 с», обчислення переривається,
       сервер фіксує тайм-аут зі статусом Local і повертає вердикт клієнту, а гравець не втрачає локально збереженого прогресу
  Покриває: переривна межова подія-таймер «Тайм-аут верифікації 5 с» (id_TM_Verify)
```

**Зведена перевірка покриття розгалужень BPMN-моделі:**

| Елемент BPMN | Гілка / подія | Якими сценаріями покрито |
|---|---|---|
| `id_XOR_Restart` («Перезапуск раунду?») | `так` / `ні` | `С-04`, `С-05` / `С-01` |
| `id_XOR_MaxRestarts` («Ліміт перезапусків вичерпано?») | `ні` / `так` | `С-04` / `С-05` |
| `id_XOR_TickEnd` («Ціль або `currentTick = roundTickLimit`?») | `ні` / `так` | `С-01` / `С-01`, `С-03` |
| `id_XOR_Goal` («Ціль досягнута?») | `так` / `ні` | `С-01`, `С-02` / `С-02`, `С-03` |
| `id_XOR_Clones` («Можна створити клона?») | `так` / `ні` | `С-02` / `С-03` |
| `id_XOR_Checksum` («Контрольні суми збігаються?») | `так` / `ні` | `С-01` / `С-02` |
| `id_TM_Verify` (таймер `5 с` на `replay(level)`) | спрацювання таймера | `С-06` |

---

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося або виявлено |
|---|---|---|
| Актори `Player`, `RegisteredPlayer` та UC1–UC4, UC6–UC8 | [lab01_usecase.puml](../lab01/lab01_usecase.puml) | Акторів обʼєднано у згорнутому пулі `Participant_Player`; сценарії UC1–UC4, UC6, UC8 зведено в єдиний наскрізний процес BPMN 2.0 |
| Класи `GameSession`, `Level`, `Recording`, `Playthrough`, `Clone`, `SessionStatus`, `PublicationStatus` | [lab02_classes.puml](../lab02/lab02_classes.puml), [glossary.md](../glossary.md) | Усі операції (`start`, `advanceTick`, `pause`, `resume`, `restartRound`, `finishRound`, `prepareNextRound`, `complete`, `fail`, `computeChecksum`, `replay`) та статуси збережено без змін; додаткових класів у `lab02` не потрібно, але введено параметр конфігурації сесії `maxRestarts` (усунення `Р3`) для реалізації в Лаб. №11 |
| Компоненти `DesktopClient`, `SimulationCore`, `PublicationService`, `LevelManagement` | [lab03](../lab03/lab03_report.md) | Відповідають пулам і доріжкам `DesktopClient` та `ServerApplication` з урахуванням інверсії залежності й доставлення карт рівнів через `LevelCatalogModule` (Лаб. №9) |
| Потік дій UC1, цикли, `fork`/`join`, обʼєктні стани | [lab04_activity.puml](../lab04/lab04_activity.puml) | Перенесено в `Participant_DesktopClient` із явним усуненням розбіжностей `Р3` (обмеження `restartCount < maxRestarts`) та `Р4` (умова `roundNumber <= cloneLimit` перед інкрементом) |
| Діаграма станів `GameSession` | [lab05_session_state.puml](../lab05/lab05_session_state.puml) | Створено пронумеровану копію `lab10_session_state_numbered.puml` із збереженням усіх станів, історії `[H]` та переходів (`T1`–`T10`, `I1`) |
| Сценарії взаємодії А і Б (`replay`, `verifyChecksum`, `Published`/`Rejected`/`Local`) | [lab06_sequence_a.puml](../lab06/lab06_sequence_a.puml), [lab06_sequence_b.puml](../lab06/lab06_sequence_b.puml) | Послідовність повідомлень між клієнтом і сервером оформлено міжпуловими потоками `m2`, `m3` та станами публікації в `ServerApplication` |
| Інваріанти та межі `1..3600`, `0..10` | [lab07_spec_z.txt](../lab07/lab07_spec_z.txt) | Використано для точних математичних формул охоронних умов і проєктування граничних тест-кейсів `ТК-12`–`ТК-17` |
| Контрприклад живучості `LivenessWithFairness` (`Р3`) і дефект умови циклу (`Р4`) | [lab08](../lab08/lab08_report.md) | Обидві розбіжності усунено структурно в BPMN-моделі (`id_XOR_MaxRestarts`, `id_XOR_Clones`) |
| Контейнери й модулі C4 (`DesktopClient`, `ServerApplication`), метрика `V(G) = 11` | [lab09](../lab09/lab09_report.md) | Назви пулів і доріжок узгоджено з C4-діаграмами; кількість `11` базових шляхів (`ТК-01`–`ТК-11`) забезпечено рівно на рівні `V(G) = 11` |

---

## 5. Використання ШІ

Я використав ШІ для побудови структури BPMN 2.0 XML (`lab10_process.bpmn`) з координатами розміщення `bpmndi:BPMNDiagram`, первинного формування матриці «стан × подія» та генерації чернетки CSV-таблиці тест-кейсів. Після перевірки згенерованих артефактів відносно вимог і попередніх лабораторних робіт я виявив і виправив такі недоліки:

- у першому варіанті розмітки BPMN-діаграми вихідний потік злиття поразки (`fc22`) до завдання `id_T10` та потік повідомлення `m5` перетинали зону паралельної гілки `id_T9b` і кінцеву подію `id_EE_Failed`; я переніс `id_T10` та `id_EE_Failed` у верхній ряд доріжки `Lane_ClientUI` (над `id_T9b`) і провів обхідні координати `fc22` без жодних перетинів із вузлами, після чого повторно запустив Python-валідатор перетинів;
- у початковій таблиці тест-кейсів граничний тест для досягнення цілі на останньому такті змішував передумову `advanceTick()` (`[!goalReached]`) із пост-умовою кроку гравця на тому самому такті (`goalReached = true`), а також бракувало перевірки скидання історії `[H]` при `restartRound()` зі стану паузи; я уточнив передумови в `ТК-11` і `ТК-14` згідно з Z-специфікацією `AdvanceTick` (Лаб. №7) та додав окремий базовий шлях `ТК-08` для перевірки скидання історії `[H]`.

Коректність синтаксису `lab10_session_state_numbered.puml` я перевірив через `plantuml -checkonly` (`exit = 0`), а коректність XML, унікальність `id` і неперетинність фігур у `lab10_process.bpmn` — окремим скриптом перевірки.

---

## 6. Висновки

Спроєктовано повну BPMN 2.0 модель наскрізного бізнес-процесу «Проходження рівня з часовими клонами та публікація результату» ([lab10_process.bpmn](lab10_process.bpmn)), яка охоплює `3` пули, `4` доріжки, `20` завдань `4` типів, `7` подій (зокрема проміжну подію-повідомлення та переривний межовий таймер верифікації `5 с`), `12` шлюзів, `43` внутрішні потоки послідовності та `5` міжпулових потоків повідомлень. Порівняння з діаграмою діяльності Лаб. №4 та верифікацією Лаб. №8 підтвердило усунення розбіжностей `Р3` (гарантований вихід із циклу перезапусків через `restartCount < maxRestarts`) і `Р4` (явна перевірка `roundNumber <= cloneLimit` перед інкрементом `roundNumber++`).

На основі пронумерованої діаграми станів [lab10_session_state_numbered.puml](lab10_session_state_numbered.puml) побудовано повну `63`-коміркову матрицю «стан × подія» (`13` дозволених клітинок і `50` прихованих шляхів), уточнено числові формули охоронних умов для `roundTickLimit` та `cloneLimit` і розроблено набір із `23` тест-кейсів (`ТК-01`–`ТК-23`) у файлі [lab10_test_cases.csv](lab10_test_cases.csv). Набір забезпечує `100%` покриття всіх переходів `T1`–`T10` та внутрішнього переходу `I1`, містить `11` незалежних базових шляхів (що точно відповідає цикломатичній складності `V(G) = 11` із Лаб. №9), `6` граничних тестів, `5` негативних тестів прихованих шляхів, `1` тест внутрішнього переходу та `6` сценарних тестів «Дано — Коли — Тоді», які повністю покривають усі виходи ексклюзивних шлюзів і таймер BPMN-моделі.
