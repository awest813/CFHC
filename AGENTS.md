# AGENTS.md

## Cursor Cloud specific instructions

CFHC is an offline single-product game (no backend/DB/network). There are two build
front-ends over one shared Java engine:

- **Desktop / engine (JDK 17 only, no Android SDK)** — portable engine + Swing prototype.
- **Android app `:app` (needs Android SDK, platform `android-36`, build-tools `35.0.0`)** — the shipping product.

Standard commands live in `README.md` and `build.gradle`; this section only covers non-obvious cloud caveats.

### Environment (already provisioned in the VM snapshot)
- JDK 17 is installed at `/usr/lib/jvm/java-17-openjdk-amd64` (the VM default `java` is 21). Gradle uses a
  Java 17 **toolchain** for compilation, so Gradle itself runs fine, but run Android tasks with
  `JAVA_HOME` pointing at JDK 17 (interactive shells get this from `~/.bashrc`).
- The Android SDK lives at `~/android-sdk`; `ANDROID_HOME`/`ANDROID_SDK_ROOT`/`PATH` are exported in `~/.bashrc`.
- The committed `local.properties` has a Windows `sdk.dir` and is gitignored-but-tracked. The update script
  rewrites it to `sdk.dir=$HOME/android-sdk` on startup; do **not** commit that local edit.

### Building / running
- **SDK-free gate (engine unit tests + desktop jar):** `./gradlew -p desktop-standalone :engine:desktopStandaloneGate`
- **Android:** `./gradlew :app:assembleDebug` and `./gradlew :app:lintDebug` both work (APK at `app/build/outputs/apk/debug/`).
- **Desktop GUI** (`./gradlew runDesktop`, or `java -jar .../CFHC-desktop-prototype.jar new`) needs a display.
  For headless work use the jar CLI: `help`, `inspect <save>`, and especially `stability`
  (runs a new game + 3 full seasons headlessly — good end-to-end sim smoke test).

### Notes
- The Android `test` source set excludes `src/test/java/desktop/**` (Swing tests run only through the
  `desktop-standalone` gate), so `./gradlew test` / `:app:testDebugUnitTest` compile engine tests only.
- The regular season is 12 games over `League.STANDARD_REG_SEASON_WEEKS` (14) weeks: week 0 preseason, weeks 1-12
  games, week 13 conference championships. Week math goes through `SeasonFlowOrder`; play-button text comes from
  `SeasonPresentation.getPlayWeekLabel`. Saves store the season length in `L:` header field 8; saves without it
  load as the legacy 13-week calendar and switch to 14 weeks at the next season rollover.
- Playoff: `simulation.PlayoffFormat` (4, 12 or 24 teams) owns the field size, byes, rounds, bracket slots of `League.cfpGames`
  and the week the field is picked (`selectionWeek`). With 24 there are no conference title games (`Conference.crownFromStandings`)
  and the first round is played in week 13, so ask `SeasonFlowOrder.phaseAt(League)`, never compare weeks, to tell what
  week 13 is. `GameBoard` draws every format; saves write `playoffTeams=` beside the old `expandedPlayoffs=`.
- Recruiting is one national prospect pool per cycle (`simulation.RecruitPool`): `League.recruitPlayers()` builds it
  at the gate and runs the CPU early wave; `applyRecruitingSignings()` takes the user's class off it and runs the late
  wave. Hosts must call `recruitPlayers()` before building the user's board. Saves carry it (v1.5e `LL:recruitPool*`).
  `recruiting.RecruitingSessionData` is the open board; `RecruitingBoard` holds its lists, reports and wording for both shells.
  `RecruitingSessionData.progress()` / `restoreProgress` carry signings and scouting over a restart: desktop writes them beside
  the save (`<save>.recruiting`), Android to `recruiting_progress.txt` after each step.
- `simulation.DraftBoard` is the pro draft (a projection until players leave) for the news and both apps; `RecruitClasses` ranks
  the freshman classes.
- Program money: `simulation.AthleticDepartment` owns every facility / NIL / stadium purchase and the gate multiplier;
  `Team.getBudgetPlan()` decides the order (user-picked, CPU via `cpuPlan`). `simulation.JobSecurity` is the single
  rule for mid-contract buyouts and the head-coach status label.
- Coaching careers: `simulation.CoachReview` judges every contract (the same points feed `ContractView` on the coach screens),
  `CoachMarket` fills head coaching jobs and makes and settles the user's offers, `StaffSearch` runs his coordinator hires.
  Unanswered choices are settled by the engine (`CoachMarket.placeFiredUser`, `StaffSearch.settle`).
- Transfer portal: `simulation.TransferPortal` owns who leaves, where they go, the user's offers and requests. It is open
  only at `SeasonFlowOrder.transferPortalWeek`; screens use `TransferPortalView`. Move players with
  `Team.adoptPlayer` (`Team.addPlayer` makes a copy). Hosts answer `GameUiBridge.transferPlayer` with
  `TransferPortal.accept` / `decline`; unanswered requests lapse in `League.recruitPlayers()`.
- Lineups: `simulation.DepthChart` orders every position (`Player.depthRank`, 0 = by rating; reset each season) and is what
  `Team.sortPlayers()` uses; never sort a position list by rating yourself. `Redshirts` holds the redshirt rules,
  `SeasonOutlook` the preseason projection and `goalRank`.
- Injuries: `simulation.Injuries` owns who gets hurt and who plays hurt; screens use `InjuryReportView`. `isInjured` means
  out; an `injury` without it means playing hurt. Ratings drop only between `Injuries.beforeGame` and `GameToll.settle`.
- Home pages (both platforms): `simulation.CoachAgenda` is the "This week" to-do list; each item names the screen that
  handles it (`LeagueHomeView.openAgendaItem`, `MainActivity.openAgendaItem`). `WinChance` is fitted to simulated results:
  refit it after changing game balance. `RosterOutlook` counts returning players; `TeamHomeView` holds Android's wording.
- Player and coach stats: `simulation.StatTable` (`Player.getStatTables()` / `getRateTable()`, `Staff.getPostseasonTable()`) is
  the only source; Android draws it with `ui.components.StatTableView`, desktop with `PlayerDetailView.buildStatTable`.
- Scores and season review: `simulation.GameBoard` groups the scoreboard and postseason, `simulation.SeasonReview` is built
  once at the summary step (`League.getSeasonReview()`); both shells only draw them. Week w's scores and news are filed on
  page w + 1 of `weeklyScores` / `newsStories`; name pages with `SeasonPresentation.getWeekPageName`.
- Matchday: `simulation.SchemeMatchup` prices one book against another in points of *margin*, plus the team's players and staff
  (`SchemeRoom` is the scheme page over it; `League.staffPicksSchemes` lets the staff choose weekly), `MatchupView`
  is the scouting report, `BoxScoreView` the box score and play-by-play, `WeekReview` the page after a week
  (`SeasonAdvanceResult.getWeekReview()`). Desktop draws them with `MatchCards`. Coaching choices are a `GameCoachPlan`: desktop
  asks during games ("Coach Games Live"), Android keeps a standing `GamedayPlan`. An opponent saved from a lower division
  can share its name with a school promoted since, so match saved opponents by slot before looking them up by name.
- Snap by snap: `Game.playGame()` is `kickOffGame()` then `playNext()` until false. After `recordPlays()`, `takePlays()` gives a
  `PlayRecord` per play for a view to draw. A new kind of play needs `tape.snap` / `tape.end` calls; `PlayTape` must never use
  `SimRandom`. The desktop 3D game plan is in `docs/play-calling-3d-plan.md`.
- Play calling (desktop, "Call the Plays"): `Game.callSheet()` holds the user's calls (`OffenseCall`, `DefenseCall`) and picks the
  other staff's; `CallMatchup` is everything a call changes, and `NONE` must change nothing. `GameCoachListener.play` hands
  `desktop.PlayCallWindow` the game before kickoff. The balance table is in the plan above: re-measure after changing a number.
- Game balance: `Game.throwDepth` (depth of throws), `scrambleChance` and `DROP_SHARE` are set against college averages; `CatchPoint` only
  splits a finished gain for views and must not use `SimRandom`. Clock: `timePerPlay` sets plays per game, `hurry` the two-minute
  drills, `CHANGE_SECONDS` / `FIELD_GOAL_SECONDS` plays that stop it; `lastThrow` is the heave that ends a half. `quarterCheck` changes quarters,
  `timeIsUp` stops a kick after 0:00, and points go by `playPeriod()`, not the clock. `GameEdgeCasesTest` checks the rules
  after every snap of odd games; add new situations there. After changing game balance refit `WinChance` and re-measure the table
  in the plan.
- Showing plays (desktop): `desktop.scene.Choreographer.stage(record, y)` makes a `PlayScene` (22 players and the ball over time) that
  ends where the engine said; `PlayFieldView` only draws it. It has its own seeded random numbers. `PlayCallWindow` tells a play's
  result at its whistle, so anything new there must not give it away earlier; call `catchUp()` before asking something mid-snap.
- History and awards: `simulation.RecordBook` arranges records (`RecordTable`), past seasons, leaders and the Hall of Fame;
  `AwardsView` is the awards page over `LeagueAwards`. `League.getYear()` moves on at the summary step, so date anything about
  the season just played with `League.lastSeason()`. Rename a school with `League.renameTeam`. Android lists of this kind are
  `LinesDialog` pages of `ui.LineList` lines.
- Practice: `simulation.PracticePlan` is the practice page over `PracticeFocus`; a picked position's share is `PositionGroup.share`.
- League rules: `simulation.LeagueRule` names and explains every on/off setting and says when it is locked; desktop's
  `LeagueRuleForm` (new game and settings) and Android's `SettingsDialogController` draw it.
- `simulation.Leaderboards` ranks schools (`TeamStat`) and players (`PlayerStat`) this season for both apps. A `Player` stat getter
  throws for a position that does not keep that stat, so check the position before reading one across a roster.
- News: `simulation.NewsPage` arranges a page of `newsStories` (`"Headline>Body"` strings) into sections and lists; its `KINDS`
  table matches headlines and rewrites bodies, so change a story's wording and its pattern together (`NewsPageTest` checks).
- Desktop look: colours, fonts and buttons come from `DesktopTheme`, card building blocks from `Hud`, home cards from
  `HomeCards`. Use `DesktopTheme.font()` / `mono()`, never `new Font(...)`; the bundled Inter lacks some symbols (arrows,
  check marks), so check a new glyph on screen. `Hud.click` / `linkRow` give a row its keyboard and screen-reader support:
  never add a bare mouse listener for something the user has to press. Android's bottom tabs reuse the drawer's ids (`menu/main_tabs.xml`).
- `League.penalizeTeams()` and other loops that may fire a coach must iterate a copy of `teamList`: firings re-sort it.
- Without the Android SDK, `python3 scripts/verify_android_res.py` checks resources and every `R.*` reference.
- Android screen tests (Robolectric, `src/test/java/antdroid/**`): `./gradlew :app:testDebugUnitTest --tests 'antdroid.cfbcoach.*'`.
  They open Home, every main-list page and the main dialogs in both themes, check that recreating MainActivity
  resumes from the autosave, and write PNG screenshots to `app/build/screenshots/` for review. Gradle fetches
  Robolectric's Android runtime (`robolectricRuntime` configuration) and the tests run with `robolectric.offline=true`.
  Maven Central may answer 429 in cloud sessions; re-run, since Gradle caches what it already fetched.

