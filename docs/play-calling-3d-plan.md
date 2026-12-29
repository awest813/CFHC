# Play-calling games in 3D (desktop only)

You call the plays; the engine decides what happens; the scene acts it out. The scene never decides
anything, so stats, saves and balance are the same with or without it. **Desktop only for now**: Android keeps
its standing game plan.

| Phase | What gets built | Done when |
|---|---|---|
| **1. Play-by-play engine** (done) | Games run one snap at a time (`Game.kickOffGame`, `playNext`) and can keep a `PlayRecord` of each play. | A game played snap by snap, recorded, matches one played in one go. |
| **2. Play calling** | About 12 offensive and 8 defensive calls, punt, field goal, go for it, timeouts, "coach's pick", "sim to end", as a plain desktop window. Schemes decide which calls suit a team. | A full season game can be called, and no single call always wins. |
| **3. Choreography** | Turns a `PlayRecord` into paths for 22 players and the ball. Shown first as a flat view from above, with dots. | Every kind of play looks right and ends at the engine's spot. |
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
- The engine does not say how far an incomplete pass went, or which way a run went. Phase 3 makes those up.

## Risks

- **Balance:** picking plays could make winning too easy. Phase 2 needs thousands of simulated games per call.
- **Believable movement:** the result is known before the snap, so players must move naturally towards it.
- **Art:** models and animations have to be made, bought or found under a license that allows it.
