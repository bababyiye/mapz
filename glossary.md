# Словник моделі

Джерело: [lab02/lab02_classes.puml](lab02/lab02_classes.puml).

## Класи та інтерфейси

| Назва | Українською | Атрибути | Операції |
|---|---|---|---|
| `Verifiable` (інтерфейс) | перевірюваний | — | `computeChecksum(): String`, `verifyChecksum(expected: String): boolean` |
| `SimulationEntity` (абстрактний) | учасник симуляції | `entityId: int`, `x: int`, `y: int` | `applyCommand(command: TimedCommand): void`, `resetTo(startX: int, startY: int): void`, `step(tick: int): void` |
| `PlayerCharacter` | персонаж гравця | `pendingAction: CommandType`, `lastInputTick: int`, `inputEnabled: boolean` | `readInput(action: CommandType, tick: int): TimedCommand`, `step(tick: int): void` |
| `Clone` | клон | `roundNumber: int`, `nextCommandIndex: int`, `finished: boolean` | `step(tick: int): void`, `hasFinished(): boolean` |
| `GameSession` | ігровий сеанс | `sessionId: UUID`, `status: SessionStatus`, `currentTick: int`, `roundNumber: int` | `start(): void`, `advanceTick(): void`, `restartRound(): void`, `finishRound(): Recording`, `complete(): Playthrough`, `computeChecksum(): String`, `verifyChecksum(expected: String): boolean` |
| `Level` | рівень | `levelId: UUID`, `version: int`, `tiles: List<String>`, `roundTickLimit: int`, `cloneLimit: int` | `placeTile(x: int, y: int, tile: String): void`, `isGoal(x: int, y: int): boolean` |
| `Recording` | запис раунду | `recordingId: UUID`, `roundNumber: int`, `closed: boolean` | `addCommand(tick: int, action: CommandType): void`, `commandsAt(tick: int): List<TimedCommand>`, `close(): void` |
| `TimedCommand` | часова команда | `tick: int`, `order: int`, `action: CommandType` | `getTick(): int`, `getAction(): CommandType`, `isExecutedAt(tick: int): boolean` |
| `Playthrough` | проходження | `playthroughId: UUID`, `levelVersion: int`, `finalChecksum: String`, `status: PublicationStatus`, `publishedAt: Instant` | `replay(level: Level): String`, `publish(author: UserAccount): boolean`, `hide(moderator: UserAccount): void`, `computeChecksum(): String`, `verifyChecksum(expected: String): boolean` |
| `UserAccount` | обліковий запис | `userId: UUID`, `externalSubjectId: String`, `displayName: String`, `role: UserRole` | `signIn(token: String): boolean`, `canEditLevels(): boolean`, `canModerate(): boolean` |

## Переліки та стани

| Перелік | Значення |
|---|---|
| `SessionStatus` | `Ready`, `Running`, `RoundFinished`, `Completed`, `Failed` |
| `CommandType` | `MoveLeft`, `MoveRight`, `Jump`, `Interact` |
| `PublicationStatus` | `Local`, `Published`, `Rejected`, `Hidden` |
| `UserRole` | `RegisteredPlayer`, `LevelDesigner`, `Administrator` |
