# Clone Army — реалізація з моделей (Лабораторна робота №11)

Проєкт реалізує доменну модель, машину станів `GameSession`, формальні інваріанти, автоматизоване тестування JUnit 5 та конвеєр CI/CD для курсової роботи **«Clone Army»** (курс МАПЗ).

## Структура директорії `lab11/`

| Шлях | Призначення | Джерело |
|---|---|---|
| `models/` | Ключові артефакти-джерела істини (`lab02`–`lab10`) та `ADR-001_modular_monolith.md` | Лаб. 2, 4, 5, 7–10 |
| `AGENTS.md` | Правила відображення моделей у Java 21 та перевірок для ШІ-агента | Лаб. 11 |
| `pom.xml` | Конфігурація Maven: Java 21, JUnit 5, JaCoCo, Maven Shade, драйвер PostgreSQL | Лаб. 11 |
| `src/main/java/ua/ztu/mapz/clonearmy/domain/` | 10 класів та інтерфейсів, 4 переліки, машина станів `GameSession`, інваріанти | Лаб. 2, 5, 7, 8, 10 |
| `src/main/java/ua/ztu/mapz/clonearmy/app/` | HTTP-сервер `CloneArmyApp` і журнал подій `SessionEventLog` (памʼять / PostgreSQL) | Лаб. 9, 11 |
| `src/test/java/ua/ztu/mapz/clonearmy/` | 23 тест-кейси `ТК-01`–`ТК-23`, 50 прихованих шляхів, інваріанти й HTTP-тест | Лаб. 10, 11 |
| `Dockerfile`, `docker-compose.yml` | Багатоетапне збирання Docker і звʼязка `app` + `db` (`postgres:16-alpine`) | Лаб. 9, 11 |
| `.gitlab-ci.yml` | Конвеєр `build → test → deploy` із JUnit, JaCoCo та димовим тестом | Лаб. 11 |
| `docs/` | `traceability.md`, `ai_protocol.md`, `model_changes.md`, `lab11_deployment.puml` | Лаб. 11 |
| `lab11_report.md` | Повний звіт до лабораторної роботи №11 | Лаб. 11 |

## Локальне збирання та запуск

Необхідні JDK 21, Maven 3.9+, Docker (опційно для контейнерного запуску).

```bash
cd lab11
mvn verify                                  # компіляція, 83 тести JUnit 5, звіт JaCoCo і fat-JAR
java -jar target/clone-army.jar             # автономний HTTP-сервер із журналом у памʼяті (порт 8080)
docker compose up -d --build                # запуск app + PostgreSQL 16
```

Перевірка HTTP API після запуску:

```bash
curl http://localhost:8080/health
curl -X POST http://localhost:8080/sessions/demo-1/START
curl -X POST http://localhost:8080/sessions/demo-1/COMMAND/MoveRight
curl -X POST http://localhost:8080/sessions/demo-1/ADVANCE_TICK
curl http://localhost:8080/sessions/demo-1
```
