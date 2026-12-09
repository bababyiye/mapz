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
