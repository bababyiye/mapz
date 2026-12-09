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
