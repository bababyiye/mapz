# Лабораторна робота №11. Генерування коду з моделей за допомогою ШІ-агента та конвеєр CI/CD

**Студент:** Зінченко Максим Вʼячеславович, ІПЗ-23-5 · **Предметна область:** детермінована симуляція та відтворення записаних дій користувача «Clone Army» (див. [lab01](../lab01/lab01_report.md))

## 1. Мета

Перетворити узгоджені моделі курсового проєкту «Clone Army» (діаграму класів, діаграми станів, формальну Z-специфікацію, динамічну модель Alloy 6, архітектурні діаграми C4 та BPMN/MBT-моделі) на працездатний Java 21-код і набір автоматизованих тестів JUnit 5 із використанням ШІ-агента за правилами `AGENTS.md`, змоделювати багатоетапну контейнеризацію Docker і налаштувати триетапний конвеєр CI/CD для `git.ztu.edu.ua` зі звітами JUnit, JaCoCo та димовим тестом розгортання.

## 2. Вихідні дані

Джерелами істини для кодогенерації слугують артефакти попередніх лабораторних робіт, зібрані в каталозі [models/](models/):
- [lab02_classes.puml](models/lab02_classes.puml) та [словник моделі](../glossary.md) — `10` класів/інтерфейсів і `4` переліки;
- [lab04_activity.puml](models/lab04_activity.puml) — логіка раундів і циклів симуляції;
- [lab05_session_state.puml](models/lab05_session_state.puml) і [lab10_session_state_numbered.puml](models/lab10_session_state_numbered.puml) — машина станів `GameSession` (`7` конкретних станів, `T1`–`T10`, `I1`, `[H]`, `entry`/`exit`);
- [lab07_spec_z.txt](models/lab07_spec_z.txt) та [lab08_model_dynamic.als](models/lab08_model_dynamic.als) — формальні межі `1..3600`, `0..10`, інʼєктивність і належність записів;
- [lab09_c4_container.puml](models/lab09_c4_container.puml), [lab09_c4_component.puml](models/lab09_c4_component.puml) та [ADR-001_modular_monolith.md](models/ADR-001_modular_monolith.md) — модульна структура `SimulationCore` і контейнерна схема;
- [lab10_process.bpmn](models/lab10_process.bpmn) і [lab10_test_cases.csv](models/lab10_test_cases.csv) — `23` тест-кейси `ТК-01`–`ТК-23`, матриця `63` комбінацій «стан × подія» (`50` прихованих шляхів) та сценарії верифікації.

## 3. Виконання роботи

### 3.1. Структура директорії `lab11/` і правила `AGENTS.md`

Проєкт організовано в автономній Maven-директорії `lab11/` за структурою модульного моноліту (`ADR-001`):

```text
lab11/
├── AGENTS.md
├── README.md
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── .gitlab-ci.yml
├── models/
│   ├── ADR-001_modular_monolith.md
│   ├── lab02_classes.puml
│   ├── lab04_activity.puml
│   ├── lab05_session_state.puml
│   ├── lab07_spec_z.txt
│   ├── lab08_model_dynamic.als
│   ├── lab09_c4_container.puml
│   ├── lab09_c4_component.puml
│   ├── lab10_process.bpmn
│   ├── lab10_session_state_numbered.puml
│   └── lab10_test_cases.csv
├── docs/
│   ├── ai_protocol.md
│   ├── lab11_deployment.puml
│   ├── model_changes.md
│   └── traceability.md
└── src/
    ├── main/java/ua/ztu/mapz/clonearmy/
    │   ├── domain/   (чисте детерміноване ядро SimulationCore)
    │   └── app/      (HTTP-сервер CloneArmyApp та SessionEventLog)
    └── test/java/ua/ztu/mapz/clonearmy/
        ├── domain/   (GameSessionStateMachineTest, DomainInvariantsTest)
        └── app/      (CloneArmyAppTest)
```

У файлі [AGENTS.md](AGENTS.md) закріплено принцип «моделі — джерело істини», таблицю відображення артефактів `models/` у пакети Java 21, правило іменування (англійські ідентифікатори за моделлю та українські коментарі й повідомлення), заборону тихих доповнень і обовʼязкові перевірки (`mvn verify`, оновлення `docs/traceability.md`, відсутність захардкоджених секретів і зображень).

### 3.2. Доменні класи, машина станів `GameSession` та формальні інваріанти

У пакеті `ua.ztu.mapz.clonearmy.domain` реалізовано всі `10` класів та інтерфейсів (`Verifiable`, `SimulationEntity`, `PlayerCharacter`, `Clone`, `GameSession`, `Level`, `Recording`, `TimedCommand`, `Playthrough`, `UserAccount`) і всі `4` переліки (`SessionStatus`, `CommandType`, `PublicationStatus`, `UserRole`) з усіма атрибутами, модифікаторами доступу (`+`, `-`, `#`, `~close()`), композиціями й асоціаціями з `lab02_classes.puml`.

Для повної машини станів [GameSession.java](src/main/java/ua/ztu/mapz/clonearmy/domain/GameSession.java) введено 7-станний перелік `SessionState` (синхронізований із `SessionStatus`, де `Simulating` і `LimitReached` проєктуються в `SessionStatus.Running`), перелік 9 подій `SessionEvent`, спостерігач дій входу/виходу `SessionStateListener` і виняток `TransitionRejectedException`:

- **переходи `T1`–`T10` та внутрішній перехід `I1`:** кожен перехід реалізовано окремим методом із Javadoc виду `Tn назва(): Стан -> Стан` та точними числовими охоронними умовами з Лаб. 10 (`!goalReached && currentTick + 1 < roundTickLimit` для `I1`, `currentTick + 1 == roundTickLimit` для `T2`, `roundNumber <= level.getCloneLimit()` для `T8`, `roundNumber > level.getCloneLimit()` для `T10`);
- **дії `entry`/`exit` і псевдостан `[H]`:** вхід у `Ready` встановлює `currentTick = 0` та викликає `resetTo(startX, startY)` для гравця й усіх клонів; вхід у `Running` вмикає `player.inputEnabled = true`, вихід — вимикає; `pause()` зберігає поточний підстан у `historyState`, `resume()` відновлює його, а `restartRound()` і `start()` скидають `historyState = null` (`ТК-08`);
- **внутрішній перехід `I1`:** `advanceTick()` за `currentTick + 1 < roundTickLimit` збільшує `currentTick` і виконує `step()` без зміни стану та без виклику `onEnterRunning`/`onExitRunning`;
- **формальні інваріанти Лаб. 7–8:** конструктор `Level` обмежує `roundTickLimit` інтервалом `1..3600` і `cloneLimit` інтервалом `0..10`; `TimedCommand` перевіряє `tick >= 0`; `Recording` блокує додавання команд після `close()` та контролює привʼязку `ownerSessionId`/`ownerPlaythroughId`, що програмно унеможливлює перехресні посилання між сеансами (`Р1`, `Р2` з Лаб. 8);
- **детермінована верифікація (`UC6`, `UC8`):** спільний клас `ChecksumSupport` обчислює SHA-256 за станом рівня, координатами фінішу та командами всіх записів; `Playthrough.replay(level)` заново симулює клони й персонажа гравця та порівнює обчислену суму в `publish(author)` (`Published` при збігу, `Rejected` при розбіжності).

У пакеті `ua.ztu.mapz.clonearmy.app` реалізовано легкий HTTP-сервер [CloneArmyApp.java](src/main/java/ua/ztu/mapz/clonearmy/app/CloneArmyApp.java) (`com.sun.net.httpserver.HttpServer`, ендпоїнти `/health`, `/sessions/{id}`, `/sessions/{id}/{event}`, `/sessions/{id}/COMMAND/{type}`) та інтерфейс [SessionEventLog.java](src/main/java/ua/ztu/mapz/clonearmy/app/SessionEventLog.java) з реалізаціями `InMemorySessionEventLog` та `JdbcSessionEventLog` (PostgreSQL, схема `clone_army`).

### 3.3. Автоматизоване тестування JUnit 5 і звіт покриття JaCoCo

Створено три тестові набори:
1. [GameSessionStateMachineTest.java](src/test/java/ua/ztu/mapz/clonearmy/domain/GameSessionStateMachineTest.java) — реалізує всі `23` тест-кейси `ТК-01`–`ТК-23` із `models/lab10_test_cases.csv` із точними `@DisplayName("ТК-NN ...")`, тест перевірки кількості прихованих шляхів (`63 − 13 = 50`) та `@ParameterizedTest` для всіх `50` заборонених комбінацій «стан × подія», що перевіряє `TransitionRejectedException`, незмінність стану, лічильників і відсутність викликів `entry`/`exit` (разом `74` тести).
2. [DomainInvariantsTest.java](src/test/java/ua/ztu/mapz/clonearmy/domain/DomainInvariantsTest.java) — `8` тестів меж `Level` (`1..3600`, `0..10`), інваріантів `TimedCommand`/`Recording`, інʼєктивності привʼязок (`Р1`/`Р2`), детермінованого `Playthrough.replay()`, статусів `Published`/`Rejected`, прав `UserAccount` / `hide()` і відтворення дій клонами `Clone.step()`.
3. [CloneArmyAppTest.java](src/test/java/ua/ztu/mapz/clonearmy/app/CloneArmyAppTest.java) — `1` інтеграційний тест HTTP-ендпоїнтів `/health` та `/sessions/{id}`.

Реальний запуск `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn --batch-mode verify` у `lab11/` завершився успішно:
- **JUnit 5 (`maven-surefire-plugin`):** `Tests run: 83, Failures: 0, Errors: 0, Skipped: 0` (`GameSessionStateMachineTest`: `74`, `DomainInvariantsTest`: `8`, `CloneArmyAppTest`: `1`);
- **JaCoCo (`target/site/jacoco/jacoco.csv`):** загальне покриття рядків становить **`80.4%` (`521/648`)**, покриття доменного ядра `ua.ztu.mapz.clonearmy.domain` — **`86.2%` (`457/530`)**;
- **виконуваний артефакт:** `target/clone-army.jar` зібрано плагіном `maven-shade-plugin` разом із драйвером `org.postgresql:postgresql:42.7.4`.

### 3.4. Контейнеризація Docker та діаграма розгортання

За контейнерною діаграмою [lab09_c4_container.puml](models/lab09_c4_container.puml) створено:
- [Dockerfile](Dockerfile) — багатоетапне збирання (`maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`), запуск від непривілейованого користувача `app`, перевірка `HEALTHCHECK` на `/health`;
- [docker-compose.yml](docker-compose.yml) — сервіс `db` (`postgres:16-alpine` з `healthcheck` через `pg_isready`) і сервіс `app` (`ServerApplication`, порт `8080`, залежність `service_healthy`). Усі облікові дані передаються через змінні середовища (`DB_NAME`, `DB_USER`, `DB_PASSWORD`) із локальним fallback-значенням без захардкоджених робочих паролів.

Синтаксичну коректність конфігурації перевірено командою `docker compose -f lab11/docker-compose.yml config -q` (`exit = 0`). Локальний запуск `docker compose up` не виконувався через відсутність прав поточного користувача на сокет `unix:///var/run/docker.sock` (`permission denied`); повноцінне контейнерне підняття покладено на завдання `deploy_review` у GitLab CI/CD.

Архітектуру конвеєра від робочого місця до контейнерного стенда зафіксовано на діаграмі розгортання [docs/lab11_deployment.puml](docs/lab11_deployment.puml) (синтаксис перевірено через `plantuml -checkonly`: `exit = 0`):

```plantuml
@startuml
' Діаграма розгортання конвеєра «модель → код → розгортання» (Лаб. 11)
title Розгортання: робоче місце, GitLab CI/CD і середовище запуску «Clone Army»
skinparam defaultFontName "DejaVu Sans"
skinparam nodeBackgroundColor #F5F9FF
skinparam nodeBorderColor #2F6DB5
skinparam artifactBackgroundColor #FFFDF4
skinparam databaseBackgroundColor #E9F6E9

node "Компʼютер студента" as PC <<device>> {
  node "VS Code / Google Antigravity" as IDE <<executionEnvironment>> {
    artifact "репозиторій lab11/: models/, src/,\nAGENTS.md, Dockerfile,\ndocker-compose.yml, .gitlab-ci.yml" as Repo
  }
}

cloud "ШІ-модель (Gemini / Antigravity)" as AI

node "git.ztu.edu.ua" as GitLab <<server>> {
  artifact "Git-репозиторій проєкту" as Origin
  artifact "Конвеєр CI/CD\n(build → test → deploy)" as Pipeline
  database "Container Registry\n(опційно за наявності)" as Registry
}

node "GitLab Runner" as Runner <<device>> {
  node "Docker (executor)" as Executor <<executionEnvironment>> {
    artifact "maven:3.9-eclipse-temurin-21\n(збирання, JUnit 5, JaCoCo)" as Maven
    artifact "docker:27 + dind\n(образ, тестове розгортання)" as Dind
  }
}

node "Середовище запуску (review / staging)" as Staging <<device>> {
  node "Docker Engine" as Engine <<executionEnvironment>> {
    node "контейнер app" as App <<container>> {
      artifact "clone-army.jar\n(Java 21)" as Jar
    }
    node "контейнер db" as Db <<container>> {
      database "PostgreSQL 16\nсхема clone_army" as PG
    }
  }
}

IDE ..> AI : запити агента\n(HTTPS)
Repo --> Origin : git push\n(HTTPS / SSH)
Origin --> Pipeline : запуск за комітом\n(lab11/.gitlab-ci.yml)
Pipeline --> Runner : завдання (jobs)
Dind ..> Registry : docker push (за наявності реєстру)
Dind --> App : docker compose up -d --build\n(димовий тест /health і /sessions)
Registry ..> App : docker pull
Jar --> PG : JDBC, порт 5432
@enduml
```

### 3.5. Конвеєр CI/CD (`.gitlab-ci.yml`) та налаштування GitLab Runner на `git.ztu.edu.ua`

Файл [lab11/.gitlab-ci.yml](.gitlab-ci.yml) описує три послідовні етапи:
1. **`build`:** компіляція коду в `lab11/` (`mvn -DskipTests compile`) на образі `maven:3.9-eclipse-temurin-21` із кешуванням `.m2/repository`.
2. **`test`:** виконання `mvn verify`, формування JUnit-звіту (`lab11/target/surefire-reports/TEST-*.xml`), збереження звіту JaCoCo та JAR-артефакту, обчислення покриття рядків через `LC_ALL=C awk` (`coverage: '/Покриття рядків: (\d+\.\d+)%/'`).
3. **`deploy`:** завдання `deploy_review` (`docker:27` + `docker:27-dind`) піднімає `docker compose -f lab11/docker-compose.yml up -d --build` (з ефемерним паролем `${CI_JOB_TOKEN}`), очікує `/health` і виконує димовий тест переходів `GameSession` (`START` → `COMMAND/MoveRight` → `ADVANCE_TICK` → перевірка `"state":"Simulating"`), після чого зупиняє стек через `down -v`. Додаткове завдання `publish_image` активується автоматично лише за наявності `CI_REGISTRY` на основній гілці.

**Інструкція підключення власного `gitlab-runner` на `git.ztu.edu.ua` і налаштування шляху `lab11/.gitlab-ci.yml`:**
1. **Налаштування шляху конфігурації CI/CD у репозиторії:** у проєкті на `https://git.ztu.edu.ua` відкрити **Settings → CI/CD → General pipelines**, у полі **CI/CD configuration file** вказати `lab11/.gitlab-ci.yml` і зберегти зміни (**Save changes**). Це необхідно, оскільки проєкт Java розміщено у підкаталозі `lab11/` загального репозиторію курсу.
2. **Створення проєктного runner-а:** перейти до **Settings → CI/CD → Runners → New project runner**, увімкнути опцію **Run untagged jobs**, створити runner та скопіювати реєстраційний токен `glrt-…` (не зберігати токен у файлах репозиторію).
3. **Запуск контейнера `gitlab-runner` із Docker executor та `privileged = true`:**
   ```bash
   docker volume create gitlab-runner-config
   docker run -d --name gitlab-runner --restart always \
     -v /var/run/docker.sock:/var/run/docker.sock \
     -v gitlab-runner-config:/etc/gitlab-runner \
     gitlab/gitlab-runner:latest
   ```
4. **Реєстрація runner-а для Docker-in-Docker (`deploy_review`):**
   ```bash
   docker exec -it gitlab-runner gitlab-runner register \
     --non-interactive \
     --url https://git.ztu.edu.ua \
     --token glrt-ВАШ_ТОКЕН \
     --executor docker \
     --docker-image maven:3.9-eclipse-temurin-21 \
     --docker-privileged \
     --docker-volumes /certs/client
   ```
5. Після реєстрації переконатися, що в **Settings → CI/CD → Runners** статус runner-а зелений (`online`), і після `git push` у **Build → Pipelines** перевірити проходження етапів `build → test → deploy` і вкладку **Tests**.

### 3.6. Простежуваність та розбіжності між моделями й кодом

Повну матрицю простежуваності на `25` рядків («Елемент моделі → Джерело → Елемент коду / конфігурації → Тест / перевірка») оформлено у файлі [docs/traceability.md](docs/traceability.md).

У межах циклічного проєктування у [docs/model_changes.md](docs/model_changes.md) зафіксовано `5` розбіжностей між моделями та кодом (`М1`–`М5`), що підлягають перенесенню до фінальної моделі курсової роботи:
- **М1:** додати `submitPlayerCommand(CommandType)` до `GameSession` у діаграмі класів і точні числові формули інтервалів переходів на діаграму станів Лаб. 5;
- **М2:** зафіксувати OCL-інваріанти трикутників `GameSession`–`Clone`–`Recording` та `GameSession`–`Playthrough`–`Recording` (усунення `Р1`/`Р2` Лаб. 8);
- **М3:** додати таблицю `clone_army.session_events` і HTTP-обробник `CloneArmyApp` до деталізації `ServerApplication` на C4-діаграмі Лаб. 9;
- **М4:** перенести лічильник `restartCount` і ліміт `maxRestarts` із BPMN-моделі Лаб. 10 (`Р3` Лаб. 8) у діаграму класів та машину станів `GameSession`;
- **М5:** задокументувати відображення 7-станного `SessionState` на 6-значний `SessionStatus` і допоміжний спостерігач `SessionStateListener`.

## 4. Узгодженість з попередніми лабами

| Елемент | Де вже є | Що змінилося |
|---|---|---|
| Усі `10` класів/інтерфейсів і `4` переліки | `lab02`, `glossary.md` | Перенесено без зміни імен у пакет `domain`; запропоновано додати `submitPlayerCommand` і OCL-інваріанти (`М1`, `М2`) |
| Цикл раундів і перезапуски | `lab04`, `lab10_process.bpmn` | Детермінований потактовий крок і клони реалізовано в `GameSession`/`Clone`; обмеження `maxRestarts` зафіксовано до оновлення моделі класів (`М4`) |
| Життєвий цикл `GameSession` (`T1`–`T10`, `I1`, `[H]`) | `lab05`, `lab10` | Усі переходи, дії `entry`/`exit`, історія `[H]` та `50` прихованих шляхів реалізовано в `GameSession` із `SessionState` і `SessionEvent` (`М5`) |
| Сценарії послідовності `А` і `Б` | `lab06` | `Playthrough.replay(level)` і `publish(author)` відтворюють повну логіку перевірки контрольної суми SHA-256 (`Published` / `Rejected`) |
| Інваріанти та передумови | `lab07`, `lab08` | Межі `1..3600` і `0..10`, `tick >= 0`, а також усунення `Р1`/`Р2` забезпечено перевірками у `Level`, `TimedCommand`, `Recording`, `GameSession` |
| Архітектура модульного моноліту й контейнери | `lab09`, `ADR-001` | Чисте ядро `SimulationCore` ізольовано в `domain/`, серверний адаптер і БД — в `app/`, `Dockerfile` і `docker-compose.yml` (`М3`) |
| Набір тест-кейсів `ТК-01`–`ТК-23` | `lab10_test_cases.csv` | Усі `23` тест-кейси та всі `50` прихованих шляхів автоматизовано у JUnit 5 із 100% проходженням |

## 5. Використання ШІ

Повний протокол запитів до ШІ-агента (`7` завдань) та журнал `6` реально виявлених і виправлених дефектів наведено у [docs/ai_protocol.md](docs/ai_protocol.md).

Під час розробки та запуску перевірок було самостійно виявлено й усунено кілька критичних моментів: системний `default-java` (JDK 25) конфліктував із параметром компілятора `--release 21`, тому збирання переведено на явний `JDK 21`; у локалі `uk_UA` вивід JaCoCo містив кому (`69,9%`) замість крапки, що зламало б регулярний вираз GitLab CI — виправлено через `LC_ALL=C`; плагін `maven-shade-plugin` створював зайвий `dependency-reduced-pom.xml`, що вимкнено конфігурацією; додано очищення `historyState` при `restartRound()` (підтверджено тестом `ТК-08`) та інтеграційний тест `CloneArmyAppTest`, який підняв покриття рядків до `80.4%`.

## 6. Висновки

Моделі курсу МАПЗ (Лаб. 2–10) перетворено на робочий Java 21-код системи «Clone Army» зі збереженням єдиного джерела істини в `models/`. Найкращу ефективність показав підхід, за якого тести виводилися безпосередньо з таблиці `lab10_test_cases.csv` та матриці «стан × подія»: усі `83` тести JUnit 5 проходять успішно (`80.4%` покриття рядків загалом і `86.2%` у доменному ядрі), а вимушені реалізаційні уточнення зафіксовано у `docs/model_changes.md` для завершення циклічного проєктування в курсовій роботі.
