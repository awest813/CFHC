# Play-calling games in 3D (desktop only)

You call the plays; the engine decides what happens; the scene acts it out. The scene never decides
anything, so stats, saves and balance are the same with or without it. **Desktop only for now**: Android keeps
its standing game plan.

| Phase | What gets built | Done when |
|---|---|---|
| **1. Play-by-play engine** (done) | Games run one snap at a time (`Game.kickOffGame`, `playNext`) and can keep a `PlayRecord` of each play. | A game played snap by snap, recorded, matches one played in one go. |
| **2. Play calling** (done) | 12 offensive and 8 defensive calls, punt, field goal, kneel, timeouts, tempo, "Coach's pick", "Skip to the end", in a desktop window (Season menu, "Call the Plays"). Schemes decide which calls suit a team. | A full season game can be called, and no single call always wins. |
| **3. Choreography** (done) | `desktop.scene.Choreographer` turns a `PlayRecord` into a `PlayScene`: paths for 22 players and the ball. Shown as a view from above, with dots, after each call. | Every kind of play looks right and ends at the engine's spot. |
| **4. First 3D scene** | Field, simple players in school colors, ball, sideline and broadcast cameras. Runs and passes. | A full drive plays smoothly on an ordinary laptop. |
| **5. Whole game** | Kicks, returns, turnovers, flags, overtime. Scoreboard, play-call panel, speed, skip. | Opening kickoff to final whistle. |
| **6. Animation and atmosphere** | Better models, throw / catch / tackle animations, stadiums, crowd, weather, sound, replays. | Good enough for store screenshots. |
| **7. Ship it** | Graphics settings, fallback to the view from above, accessibility, tutorial, Windows / Mac / Linux packages. | Machines without usable 3D still get the flat view. |

Phases 1 to 3 need no 3D and end in a playable flat version. Phase 4 is the point to decide whether 3D is worth the rest.

## Choices

- **3D library:** libGDX, in Java, so it calls the engine directly. To be confirmed by a small trial at the start of phase 4.
- **Its own window:** the app is Swing, so the scene opens beside it. macOS wants 3D windows on the program's first
  thread, which Swing does not use; the likely answer is a second process fed with play records.
- **Look:** low-poly players in school colors. No real logos.
- **Both sides of the ball** are called, with an option to leave the defense to the coordinator.
- **Android build:** the 3D library must stay out of `:app`.

## Rules for the code

- Recording and drawing never draw from `SimRandom`. Variety in the scene needs its own random numbers.
- Nothing else in the league may be simulated while a game is underway: all games share one random stream.
- The sim rates twelve regulars a side; a `PlayRecord` shows eleven, leaving out one with no part in the play.
- The engine does not say how far an incomplete pass went, or which way a run went. `Choreographer` makes those up, seeded by the play, so a replay looks the same.
- An uncalled snap ("Coach's pick") must stay exactly the ordinary simulation: every change a call makes goes through `CallMatchup`.

## How calls are balanced

`CallMatchup.TABLE` gives each pair of calls an edge in points. Scheme fit adds to it, and a call used more than
about four times in fourteen loses some. The other staff picks before seeing the call, from the down and distance
and from what the user has been calling. Measured over 1,000 games a strategy (200 for a single call), average margin against an equal team:

| Strategy | Margin |
|---|---|
| Coach's pick every snap | 0 |
| Sensible, varied calls | about 0 |
| Always the best answer to what the other staff leans to | about +3 on offense, a few tenths on defense |
| Random calls on offense | -4.3 |
| Any two calls in turn (200 games each) | -4 to -30 |
| The same call every snap | -10 to -33, except Base on defense, about 0 |

The table follows what coaches teach. Rubs and crossers beat man coverage, quick throws and screens beat a blitz.
Quarters gives up the flat and hitches, and its safeties fit the run and bite on a fake. Cover 2 is thin inside and up
the seams. A play fake moves zone defenders, not a man who follows a receiver. A loaded box costs a runner about a yard.

Measure again after changing any number in `OffenseCall`, `DefenseCall`, `CallMatchup` or `CallSheet`.
Not called by the user yet: two-point tries, onside kicks and the two-point overtimes. The staff decides those.

## How a play is acted out

- `PlayScene` holds a position for every player and the ball each 0.05 seconds, in yards on the real field (the away
  goal line is x = 0), plus the moments that matter (snap, throw, catch, hit, whistle). A 3D scene needs nothing else.
- The ball carrier, passer and target follow a `Path` that ends at the engine's spot. The credited tackler has a place
  to be at that exact time (`Man.meet`). Everyone else has a `Job` (block, rush, cover, run a route, pursue).
- Throws leave about 2.6 seconds after the snap (NFL 2.7 to 2.9), sooner on a quick pass or screen. With time to spare on
  a short throw the target crosses the field or curls back, and a back helps the line first.
- A lost fumble comes loose at `PlayRecord.lostSpot` and whoever recovers it runs back to `endSpot` (`Choreographer.fumbleReturn`).
- `simulation.CatchPoint` splits a finished gain into air yards and yards after the catch, for views only.
- Kicks, flags and tries have no lineups in the record; those scenes use unnamed players (`Actor.player` is null).
- One play's ball position across the field (`nextY`) sets up the next one, between the hash marks.
- `ChoreographerTest` checks whole games: ends at the engine's spot, tackler there, no impossible speeds, nobody off the field.

## Risks

- **Believable movement:** the result is known before the snap, so players must move naturally towards it.
- **Art:** models and animations have to be made, bought or found under a license that allows it.
