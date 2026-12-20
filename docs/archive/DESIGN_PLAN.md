# Banner & Blade - 16-Bit The Ancient Art of War Spiritual Successor Design & Implementation Plan

## 1. Research Summary & Mobile Adaptation (*The Ancient Art of War*, 1984)

### 1.1 Historical Overview & Legacy
*The Ancient Art of War* was released in December 1984 for IBM PC / MS-DOS (CGA 4-color and Hercules monochrome), followed by a mouse-driven Apple Macintosh port (1985), Apple II / Atari / Amstrad conversions (1987+), and later EGA/VGA DOS releases. Designed by brothers **Dave Murry** and **Barry Murry** of **Evryware** and published by **Broderbund Software**, it is widely recognized as one of the earliest real-time strategy (RTS) and real-time tactics (RTT) video games, predating *Herzog Zwei* (1989) and *Dune II* (1992).

Unlike *Dune II*'s base-building and resource-harvesting loop, *The Ancient Art of War* pioneered **pure real-time maneuver warfare, supply-line logistics, fog of war, rock-paper-scissors unit counters, dual-layer strategic/tactical zoom combat** (a direct ancestor to the *Total War* formula), and a built-in campaign editor ("Game Generator"), all framed around quotes from Sun Tzu's *The Art of War*.

### 1.2 Strategic Layer Mechanics (1984 Original)
- **Dual Map Views:** A main scrolling strategic map for ordering squads, plus an Overview / Miniature map (`V` key) that displayed the entire theater at once while freezing strategic time.
- **Squad Caps & Merge/Split:** Maximum **14 soldiers per squad** and **20 squads total** on the theater map across both sides combined. Adjacent friendly squads could merge via Join (`J`) up to the 14-soldier cap, transfer individual troops, or split off fast scouts and flag-runners.
- **Four Unmounted Unit Types (RPS Triangle + Scout):**
  1. **Knights:** Heavily armored, slow-moving melee specialists. Beat **Barbarians** in hand-to-hand melee, but are vulnerable to **Archers** because of their slow closing speed.
  2. **Barbarians:** Lightly armored, fast-moving melee rushers. Beat **Archers** by closing distance rapidly before volleys thin them out, but lose to **Knights** in melee.
  3. **Archers:** Ranged specialists. Beat **Knights** at range and are essential for holding **fort walls** and **bridge chokepoints**, but are fragile in close-quarters melee.
  4. **Spies:** Non-combatants who never fight. They are the **fastest units in the game** and possess **2x line-of-sight range**, making them vital for lifting fog of war and sneaking behind lines to claim undefended flags or villages. If caught alone by an enemy squad (or if their parent squad is wiped out), Spies are captured.
- **Exact Terrain Modifiers & Strategic Structures:**
  - **Fields / Plains & Roads:** `100%` movement speed; lowest fatigue drain.
  - **Bridges:** Cross rivers/swamps at `100%` speed with zero drowning risk; act as lethal strategic chokepoints when covered by Archers.
  - **Forests:** `50%` movement speed; heavy concealment blocking enemy detection until very close.
  - **Hills:** `25%` movement speed, higher fatigue drain; grants extended line-of-sight and a combat advantage over flat ground.
  - **Desert:** `100%` speed, but rapid fatigue drain and **zero condition recovery while halted**.
  - **Rivers / Water & Swamps:** `10%` speed; scenario-defined **water danger** drowning attrition; severe combat penalty when fighting from water against dry-land foes.
  - **Mountains:** `10%` speed; scenario-defined **mountain danger** hazard; grants **maximum line-of-sight** and the **strongest combat advantage** over all lower terrain.
  - **Villages:** Supply food to friendly squads within **Short / Medium / Long** supply-line range; entering a village restores food to `100%`. Capturing enemy villages severs forward supply lines and starves opposing squads.
  - **Forts:** The **only source of troop training/reinforcements** (configurable as **Rarely / Often / Very Often**). Fort walls confer a massive defensive bonus when manned by **Archers**, though forts can be starved out by capturing surrounding villages.
- **Condition, Food & the 20% Rationing Cliff:**
  - Squads consume food over time and lose Condition (stamina + morale) when marching, fighting, or traversing rough terrain. Resting on non-desert friendly ground restores Condition.
  - Dropping **below 20% food** triggers rationing cuts that rapidly collapse Condition and combat effectiveness.
- **Victory Conditions & Campaigns:** Win by capturing all enemy flags, annihilating all enemy squads, or forcing an enemy commander surrender. Included 11 built-in campaigns (*The Race for the Flags*, *The Battle of Pharsalus*, *The Contest of the Gods*, *Sherwood Forest*, *The Elusive Spy*, *Custer's Last Stand*, *The Rivalry*, *A Tale of Three Islands*, *Wu -vs- Ch'u*, *War in the Mountains*, *Islands of Doom*) plus the **Game Generator** editor.

### 1.3 Tactical Combat Layer Mechanics & Historical AI Roster
- **Encounter -> Zoom (`Z`):** Colliding squads froze briefly in "Encounter" before switching to "Fighting". Missing the short `Z` window locked the player into auto-resolve.
- **Side-View Skirmish & 9 Formation Slots:** Up to 14 animated soldiers per side clashed laterally. Players could cycle 5 built-in formations (**1:** Archer Guard, **2:** Legion, **3:** Phalanx, **4:** Anti-Archer Rush, **5:** Rumble/Skirmish) plus **4 customizable slots (6-9)** via Move (`M`).
- **Real-Time Orders & Friendly Fire:** Inside zoom combat, players issued **Advance, Attack, Hold, Shoot, Retreat** orders. **Friendly fire was active**: firing Archers into an active melee clash risked hitting friendly Knights or Barbarians in the back.
- **1984 Quirks:** Squads could not retreat on the strategic map without zooming in, and auto-resolve math diverged sharply from manual zoom results (especially around Archer-defended forts).
- **Verified Roster of 8 AI Commanders:**
  1. **Crazy Ivan (Easiest):** Erratic, unpredictable beginner opponent following identical supply/rule constraints.
  2. **Athena:** Relentless hyper-aggressive flag-rusher who neglects defense and supply, pushes even while exhausted, and **never surrenders**.
  3. **Alexander the Great:** Disciplined open-terrain phalanx commander with strong flag/supply discipline, slow in rough terrain, **surrenders when hopeless**.
  4. **Julius Caesar:** Structured Roman tactician using disciplined combined-arms lines and numerical pressure.
  5. **Genghis Khan:** Mobile flanker using Archer harassment and supply-line raids before committing melee shocks.
  6. **Napoleon Bonaparte:** Calculated grand tactician exploiting terrain advantages and concentrated force.
  7. **Geronimo:** Asymmetric guerrilla specialist who **ignores forest and mountain movement penalties**, ambushes from cover, and raids villages for food.
  8. **Sun Tzu (Hardest):** Grandmaster combining tight flag defense, supply protection, terrain exploitation, and ruthless RPS counter-maneuvers.

### 1.4 Mobile Touch UX Challenges & Concrete Solutions

| Mobile UX Friction Point | Root Cause in 1984 Original | Banner & Blade Mobile Solution |
|---|---|---|
| **No True Tactical Pause** | Players used `V` overview or Surrender prompts as makeshift pause hacks during chaotic multi-front encounters. | First-class **Pause & Issue Orders** toggle (`PAUSE` / `0.5x` / `1x` / `2x` speed), pre-mission planning freeze, and optional **Auto-Pause on Encounter**. |
| **Missed Zoom Window & Retreat Lock** | Missing the brief `Z` window forfeited manual command, and squads could not retreat without zooming in. | Persistent **Encounter Banner** (**Command Battle / Auto-Resolve / Order Retreat**) backed by a **unified simulation model** so Auto-Resolve and Manual Battle agree. |
| **Opaque Squad Stats** | Food %, Condition %, composition, and supply tethers required querying squads one by one with cursor keys. | Glanceable on-map unit pips, `<20%` food/fatigue amber/crimson rings, live dotted supply-tether lines on selection, and a one-tap top Squad Roster strip. |
| **Clunky Keyboard Routing & Hotkeys** | Bottom command-line text prompts (`J`, `F`, `T`) and manual cursor nudging around rivers/mountains felt tedious. | Tap-select + drag-to-draw **A* terrain-aware path preview** showing ETA, fatigue cost, and water/mountain hazard badges; drag-onto-ally to Join; slider Split; pinch/button Overview Minimap. |
| **Fiddly Tactical Micro & Friendly Fire** | Managing sub-classes and halting Archer volleys mid-melee via keyboard prompts caused accidental friendly casualties. | Large `>= 48 u` class stance deck (**Knights / Barbarians / Archers**: Advance, Hold, Volley/Hold Fire, Retreat), live **Friendly Fire Risk** warning ribbon, and visual Formation Cards + drag-and-drop custom slots. |

---

## 2. Project Identity, Recommended Decisions & Toolchain

### 2.1 Explicit Resolutions to Ticket #75 Open Questions
1. **Kanban Board, Project & Column:** Filed on the default **`android`** Kanban board (`board_id=1`) in the **`backlog`** column, targeting standalone project directory `/Users/guy/dev/android/games/banner-and-blade/`.
2. **Codebase Architecture:** Planned as a **separate standalone repository** (`/Users/guy/dev/android/games/banner-and-blade/`, `com.happypuppy.bannerandblade`), decoupled from the naval companion game so each title maintains its own Play Store package ID, keystore, release cadence, assets, and pure-Kotlin simulation modules.
3. **Implementation Scope:** Full Google Play-ready 16-bit libGDX spiritual successor featuring a complete 10-campaign theater arc, all 8 distinct AI commanders, seed-based Custom Battle Generator, dual rulesets (`TACTICAL 16-BIT` & `CLASSIC 1984`), custom 16-bit sprites/backdrops, synthesized 16-bit audio + optional `PC Speaker 1984` mode, Option A dark-first HUD, and full `Pixel_10` verification.
4. **Research Persistence:** Complete research and design specification saved here in `/Users/guy/dev/android/games/banner-and-blade/DESIGN_PLAN.md` and referenced directly by the implementation ticket.

### 2.2 Identity, Dual Rulesets & Toolchain Contract
- **Title:** Banner & Blade
- **Repository Directory:** `/Users/guy/dev/android/games/banner-and-blade/`
- **Package ID:** `com.happypuppy.bannerandblade` (`cicd/apps.json` alias: `bannerandblade`)
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Dual Rulesets (`TACTICAL 16-BIT` Default vs `CLASSIC 1984`):**
  - **`TACTICAL 16-BIT` (Default):** Tactical Pause-and-Order, Auto-Pause on Encounter, A* hazard-aware path preview, live supply-tether lines, Friendly Fire warning ribbon with optional safe hold-fire assist, Quick Skirmish & Custom Battle Generator.
  - **`CLASSIC 1984`:** Authentic strict ruleset with live unassisted friendly fire, Fog of War enabled, configurable Supply Line Length (`Short`/`Medium`/`Long`) and Fort Training (`Rarely`/`Often`/`Very Often`), and real-time clock pressure.
- **Viewport & Layout (`sensorLandscape`):** `ExtendViewport(960f, 540f)` Y-up with cover-aspect backdrops:
  - `y = 488..540` (`52 u`): Option A Top HUD Bar (Squad Roster chips, Speed/Pause controls, Banner count, Pause button, inset clear of cutouts).
  - `y = 76..488`: Strategic War Map (pan/zoom, tile grid, squads, supply tethers) OR Side-View Tactical Battlefield (`1024x576` backdrop, up to 14 vs 14 soldiers).
  - `y = 0..76`: Contextual Bottom Command Rail (Strategic: Split/Join/Formation/Halt/Overview; Tactical: Knights/Barbarians/Archers stance buttons + Retreat).
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, AGP `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, zero telemetry, zero ads).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via `bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/banner-and-blade`.
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Pure-Kotlin Simulation Architecture (`sim/`)

All map tiles, A* pathing, supply lines, food rationing, fog of war, tactical combat, formations, AI commanders, campaigns, and save codecs reside in 100% pure Kotlin under `app/src/main/java/com/happypuppy/bannerandblade/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Loop & Strategic Systems (`TerrainAndSupplySystem.kt`, `SquadAndVisibilitySystem.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, max `4` substeps per frame; time-scale multiplier `0f` (Paused), `0.5f`, `1.0f`, `2.0f`.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` for battle skirmish variance, hazard rolls, and Custom Battle Generator maps.
- **Terrain Table (`TerrainType`):**
  - `PLAINS` (`1.00x` speed, `1.0x` fatigue, `0` hazard, `0%` defense bonus)
  - `ROAD` (`1.15x` speed, `0.85x` fatigue, `0` hazard)
  - `BRIDGE` (`1.00x` speed over river, `0` drowning hazard, chokepoint width `2` soldiers abreast)
  - `FOREST` (`0.50x` speed, `1.2x` fatigue, `0.40x` spot-range concealment)
  - `HILLS` (`0.25x` speed, `1.6x` fatigue, `+1` sight radius, `+20%` melee/ranged combat advantage vs flat)
  - `DESERT` (`1.00x` speed, `2.2x` fatigue, **blocks idle Condition recovery**)
  - `RIVER` / `SWAMP` (`0.10x` speed, scenario-tunable water danger attrition, `-35%` combat penalty vs dry land)
  - `MOUNTAIN` (`0.10x` speed, `2.0x` fatigue, scenario-tunable mountain danger attrition, `+2` sight radius, `+35%` high-ground combat advantage)
  - `VILLAGE` (food depot; entering refills food to `100%`, radiates supply tether up to Short `4` / Medium `7` / Long `11` tiles)
  - `FORT` (recruits new soldiers into stationed friendly squads on `Rarely` `28 s` / `Often` `16 s` / `Very Often` `9 s` timer; grants `+45%` wall defense when garrisoned with at least `1` Archer)
- **Food & Condition Math:**
  - Squads consume food proportional to active headcount and movement.
  - Crossing **below `20%` food** triggers `RATIONING_PENALTY`: Condition drains at `3.0x` rate and combat power scales down steeply (`0.55x` at `0%` Condition).
- **Squad Management (`SquadState`):**
  - Enforce `<= 14` soldiers/squad (`Knight`, `Barbarian`, `Archer`, `Spy`) and `<= 20` total active squads on the map.
  - `splitSquad(sourceId, transferCounts)` spawns an adjacent new squad if total squads `< 20`; `joinSquads(aId, bId)` merges adjacent squads up to `14` soldiers.
  - **Visibility & Spies:** Standard sight radius `3` tiles (`+1` Hills, `+2` Mountains, `0.4x` into Forest). Any squad containing a `Spy` gains `2x` sight radius (`6` base) and moves at Spy pace (`1.35x` Plains) when traveling solo. A lone `Spy` caught in contact with an armed enemy squad is captured immediately without a tactical battle.

### 3.2 Unified Tactical Combat & Formations (`TacticalCombatSystem.kt`)
- **RPS Multipliers (Normalized & Balanced):**
  - `KNIGHT` vs `BARBARIAN`: `1.65x` damage / armor mitigation.
  - `BARBARIAN` vs `ARCHER`: `1.80x` damage + fast `1.45x` close speed.
  - `ARCHER` vs `KNIGHT`: `1.60x` armor-piercing volley damage at medium/long range (`0.35x` in forced melee).
- **9 Formation Slots (`FormationCatalog`):**
  - Slots `1..5`: `ARCHER_GUARD` (Archers rear-center behind Knights), `LEGION` (two balanced ranks), `PHALANX` (tight Knight wall forward), `ANTI_ARCHER_RUSH` (Barbarians vanguard), `SKIRMISH_RUMBLE` (dispersed pockets minimizing volley splash).
  - Slots `6..9`: Editable player custom grid coordinates persisted in `BannerSaveCodec`.
- **Active Archer Friendly Fire:**
  - Each Archer volley simulates arrow flight along parabolic/lateral trajectories across the tactical arena. If friendly melee soldiers occupy the landing band (`abs(arrowLandingX - allyX) <= 14 u`) while `Archers` are set to `VOLLEY`, `FRIENDLY_FIRE_RISK` illuminates on the HUD and stray arrows can wound allies (`35%` reduced friendly-fire rate in `TACTICAL 16-BIT` vs `100%` authentic risk in `CLASSIC 1984`). Setting Archers to `HOLD_FIRE` avoids self-inflicted losses.
- **Unified Auto-Resolve:**
  - Instead of an unrelated formula that causes fort-siege exploits, `resolveAutoBattle()` steps the exact same `TacticalCombatSystem` headless at `10x` speed using the squad's chosen formation and terrain modifiers, guaranteeing consistent outcomes between Auto-Resolve and Manual Command.

### 3.3 Eight AI Commanders (`CommanderAiSystem.kt`) & 10 Campaigns (`CampaignCatalog.kt`)
All 8 verified historical/mythological commanders implement distinct heuristic weights (`aggression`, `flagDefense`, `supplyDiscipline`, `terrainAwareness`, `roughTerrainSpeedScale`, `surrenderThreshold`, `exhaustedPush`):
1. **Ivan the Reckless (`CRAZY_IVAN`):** Beginner opponent; randomized target selection with weak supply discipline.
2. **Athena (`ATHENA`):** Max aggression, ignores fatigue (`exhaustedPush = true`), neglects home flags/villages, `surrenderThreshold = 0f` (never surrenders).
3. **Alexander (`ALEXANDER`):** Strong flag/supply defense, favors Knight/Archer phalanxes on Plains, `0.65x` rough-terrain preference, `surrenderThreshold = 0.15f` (surrenders honorably when hopeless).
4. **Julius Caesar (`CAESAR`):** Balanced combined-arms formations, builds reinforced mixed squads before pushing key bridges/forts.
5. **Genghis Khan (`GENGHIS_KHAN`):** High mobility (`Barbarian` + `Archer` skirmish groups), harasses flanks and cuts village supply tethers.
6. **Napoleon (`NAPOLEON`):** Seizes Hills/Mountains and Fort chokepoints first, concentrates overwhelming local numbers before engaging.
7. **Geronimo (`GERONIMO`):** `roughTerrainSpeedScale = 1.0f` (bypasses Forest & Mountain movement penalties), executes hit-and-run ambushes and village food raids.
8. **Sun Tzu (`SUN_TZU`):** Mastermind combining tight banner defense, supply-line protection, RPS counter-dispatching, and tactical retreat discipline.

| # | Campaign | Commander | Terrain Focus | Supply / Hazard | Core Strategic Lesson |
|---|---|---|---|---|---|
| **1** | **Training Grounds** | Ivan the Reckless | Plains, Road, 1 Village | Long, Low Hazard | Basic squad movement, Split/Join, first flag capture |
| **2** | **Race for the Banners** | Athena | Open Plains, 3 Flags | Medium, Low Hazard | Countering reckless rushes with defensive Knight/Archer lines |
| **3** | **Pharsalus Plains** | Julius Caesar | Plains, Hills, River | Medium, Mod Water | Holding high ground and coordinating combined-arms formations |
| **4** | **Sherwood Ambush** | Geronimo | Dense Forest, Villages | Short, Zero Hazard | Using Spies to pierce forest ambush cover & guarding supply hubs |
| **5** | **The Phantom Spy** | Genghis Khan | Steppe Plains, Hills | Medium, Fog ON | High-speed flanking defense and protecting unguarded rear banners |
| **6** | **Fortress Last Stand** | Alexander | Central Fort, Villages | Short, Mod Hazard | Garrisoning Archers on fort walls and holding out until relief arrives |
| **7** | **Three River Bridges** | Napoleon | Islands, 3 Bridges, Swamps | Medium, High Water | Bridge chokepoint control and punishing river-crossing penalties |
| **8** | **Wu vs. Ch'u** | Sun Tzu | Mixed Plains, Forest, Fort | Medium, Mod Hazard | Classic Sun Tzu maneuver warfare: severing enemy village lifelines |
| **9** | **Mountain Pass** | Geronimo | Craggy Peaks, Narrow Passes | Short, High Mountain | Managing fatigue/mountain danger while seizing `2x` peak high ground |
| **10** | **Citadel of Doom** | Sun Tzu | Desert, Mountains, Dual Forts | Short, High Hazard | Endgame test of desert stamina, Spy recon, siege warfare, and RPS micro |

Plus **Custom Battle Generator:** Deterministic seed + selectable map biome, commander (`1..8`), supply length, training frequency, hazard sliders, and Fog of War toggle.

### 3.4 Canonical `GamePhase` State Machine & Persistence (`BannerSaveCodec.kt`)
```text
INTRO ---> READY ---> CAMPAIGN_SELECT ---> STRATEGIC_MAP <---> TACTICAL_BATTLE
                                                 |                    |
                                                 v                    v
                                              PAUSED          VICTORY / DEFEAT
```
- `onPause()` and Android `BACK` cleanly transition active gameplay to `PAUSED`, silencing looping horn/march SFX and saving atomic auto-save snapshots.
- `BannerSaveCodec` persists unlocked campaigns (`1..10`), best victory ratings (`1..3` stars per campaign & commander), custom formation slots (`6..9`), audio/ruleset settings, and safe fallback defaults on missing/corrupt data.

---

## 4. 16-Bit Art Direction, Original Asset Manifest & Synthesized Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so every visual and audio asset is 100% original, cohesive, license-safe, and verified before integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit SNES Genesis medieval tactical pixel art, crisp dark outlines, rich painted parchment and weathered stone colors, clear readable silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** Generate all `1:1` foreground sprites on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, canonical `facing RIGHT` orientation (flipped cleanly for opposing side if needed, or distinct Blue/Gold vs Crimson/Iron liveries), and **strictly NO pink or magenta on tunics, banners, plumes, blood, or foliage**.
- **Post-Processing & QA:** `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` (corner 4-neighbor BFS alpha-cut, enclosed interior cutout pass for bowstrings/helmets/banners, 2px despill, tight-crop/resize, and dark checkerboard `#1C1412` / `#2C201C` contact-sheet QA).

### 4.2 Complete Original Visual Asset Manifest (`app/src/main/assets/`)
- **6 Widescreen 16-Bit Tactical Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.72x` brightness + vignette, cover-aspect scaled):**
  1. `bg_battle_plains.png` (rolling green battlefield meadow under dramatic clouds, unobstructed fighting ground)
  2. `bg_battle_forest.png` (sun-dappled ancient woodland clearing, clear central ground)
  3. `bg_battle_mountain.png` (rocky alpine ridge pass with distant snow peaks)
  4. `bg_battle_bridge.png` (stone river bridge crossing rushing blue water)
  5. `bg_battle_fort.png` (weathered stone fortress battlements and wooden gate)
  6. `bg_battle_desert.png` (sun-baked ochre sand dunes and rocky mesas)
- **40 Alpha-Cut 16-Bit Sprites (`sprites/`):**
  - **Strategic Terrain & Structures (12):** `tile_plains.png`, `tile_road.png`, `tile_forest.png`, `tile_hill.png`, `tile_mountain.png`, `tile_river.png`, `tile_bridge.png`, `tile_swamp.png`, `tile_desert.png`, `struct_village.png`, `struct_fort.png`, `struct_banner_flag.png` (`48px` h)
  - **Strategic Squad Standards (4):** `token_player_knight.png`, `token_player_mixed.png`, `token_enemy_crimson.png`, `token_spy_cloak.png` (`44px` h)
  - **Side-View Tactical Soldiers (12):** `knight_blue_idle.png`, `knight_blue_slash.png`, `knight_red_idle.png`, `knight_red_slash.png`, `barbarian_blue_run.png`, `barbarian_blue_axe.png`, `barbarian_red_run.png`, `barbarian_red_axe.png`, `archer_blue_draw.png`, `archer_red_draw.png`, `spy_blue_sneak.png`, `spy_red_sneak.png` (`56px` h)
  - **Projectiles & FX (4):** `fx_arrow_flight.png` (`18px` h), `fx_sword_clash.png` (`36px` h), `fx_dust_puff.png` (`28px` h), `fx_supply_crate.png` (`26px` h)
  - **8 Commander Portraits (8):** `portrait_ivan.png`, `portrait_athena.png`, `portrait_alexander.png`, `portrait_caesar.png`, `portrait_genghis.png`, `portrait_napoleon.png`, `portrait_geronimo.png`, `portrait_suntzu.png` (`72px` h)
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace digits + crisp HUD/modal glyph set)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector crossed-banner-and-blade launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Original Synthesized 16-Bit Music & Sound Effects (`scripts/generate_audio.py`)
Synthesize all audio as original `22050 Hz` 16-bit mono PCM `.wav` files, verified via `ffmpeg -af volumedetect`:
- **5 Original 16-Bit Music Tracks (`-6.0 dB` peak, FM brass, snare drums, lute & bagpipe/flute leads; plus optional `PC Speaker 1984` square-wave timbre toggle):**
  1. `music/title_war_march.wav` - Noble 16-bit medieval brass & snare title march
  2. `music/strategic_campaign.wav` - Tension-building war-table drums, harp & low strings
  3. `music/tactical_clash.wav` - Driving rhythmic combat theme for zoomed battles
  4. `music/victory_fanfare.wav` - Triumphant horn and chime campaign clear fanfare
  5. `music/defeat_dirge.wav` - Solemn low-brass defeat cue
- **24 Original 16-Bit Arcade Sound Effects (`-0.7 dB` peak, cooldown-throttled `>= 45 ms`):**
  - *Combat & Weapons (8):* `war_horn_zoom.wav`, `sword_clash_1.wav`, `heavy_armor_hit.wav`, `barbarian_cry.wav`, `bow_twang_release.wav`, `arrow_volley_hit.wav`, `shield_block.wav`, `friendly_fire_ping.wav`
  - *Strategic & Logistics (8):* `march_cadence.wav`, `river_splash.wav`, `village_supply_chime.wav`, `fort_recruit_trumpet.wav`, `spy_stealth_shimmer.wav`, `spy_captured_sting.wav`, `banner_captured.wav`, `retreat_horn.wav`
  - *UI & Alerts (8):* `encounter_drum.wav`, `formation_snap.wav`, `split_join_clink.wav`, `pause_toggle.wav`, `ui_parchment_tap.wav`, `surrender_bell.wav`, `victory_cheer.wav`, `defeat_gong.wav`

---

## 5. Mobile Touch Controls, Option A Dark-First UI & Accessibility

### 5.1 Dual-Layer Touch Controls (`BannerInputController.kt`)
- **Strategic Map Controls (all buttons `>= 48 u`, `>= 8 u` gaps, inset clear of gesture bars):**
  - **Tap Squad:** Selects squad, highlights live supply-line tether to nearest friendly Village/Fort, and opens bottom contextual action rail (`SPLIT`, `FORMATION`, `HALT`).
  - **Drag Route:** Dragging from a selected squad draws an A* terrain-aware path preview showing marching ETA, Condition cost, and River/Mountain hazard warning badges; releasing commits the waypoint.
  - **Drag-to-Merge:** Dropping a waypoint directly onto an adjacent friendly squad triggers `Join` (if combined headcount `<= 14`, else opens transfer slider).
  - **Map Navigation:** Single-finger map pan on empty terrain, two-finger pinch-zoom, plus one-tap `OVERVIEW` button in the top-left rail to view the entire theater paused.
  - **Top Squad Roster Strip:** Compact scrollable chips (`S1..S10`) jumping camera straight to any squad, flashing amber when `< 20%` food or fatigued.
- **Tactical Battle Controls:**
  - **Bottom Class Stance Deck (`y = 0..76`):** Three clear columns (`KNIGHTS`, `BARBARIANS`, `ARCHERS`) with one-tap `ADVANCE`, `HOLD`, `VOLLEY / HOLD FIRE` (for Archers), and `RETREAT` buttons (`>= 48 u` tall).
  - **Top Tactical Controls:** Quick-swap `FORMATION` drawer (5 presets + 4 custom drag-and-drop grids) and global `RETREAT ALL` button.
- **Hardware Keyboard Bindings:** `Z` (Zoom/Command), `V` (Overview), `F` (Cycle Formation), `J` (Join), `Space`/`P` (Pause), `1..4` (Speed).

### 5.2 Option A Dark-First HUD & Modals (`BannerHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:** `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `SaveCodecAndContrastTest.kt` asserts `>= 4.5:1` text contrast and `>= 3.0:1` accent contrast.
- **Top HUD Bar (`52 u` tall, `y = 488..540`):**
  - Left: `OVERVIEW` button + Banner score (`YOU 2 - 2 FOE`) + active Squad summary chip.
  - Center: Encounter Alert Ribbon (when squads collide: `COMMAND` / `AUTO` / `RETREAT`) or Friendly-Fire Warning chip during tactical clashes.
  - Right: Time scale pills (`PAUSE`, `0.5x`, `1x`, `2x`) + `>= 48 u` `SETTINGS/MENU` button.
- **Settings (Option A Grouped Cards - Every Toggle Wired):**
  1. **Audio & Feedback:** Audio Style (`16-Bit Orchestral` / `PC Speaker 1984` / `Off`), Music (`On/Off`), Sound Effects (`On/Off`), Haptics (`On/Off`).
  2. **Gameplay & Rules:** Ruleset (`Tactical 16-Bit` / `Classic 1984`), Auto-Pause on Encounter (`On/Off`).
  3. **Accessibility:** Reduced Motion (`Off/On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
  4. **Data & About:** Reset Progress (confirmation modal with **`Cancel`** safe default) and **About Banner & Blade** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link, MIT License).
- **Splash & Studio Intro (`StartupSplashController.kt`):** Android 12+ system splash (`#0B1020`, emblem, `splash_branding_happy_puppy.webp`), seamlessly handing off to the `~1.1 s` tap-to-skip Happy Puppy Presents + Banner & Blade intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/banner-and-blade/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_audio.py                    # 5 music tracks + 24 SFX WAVs (volumedetect verified)
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # 5 synthesized 16-bit WAV tracks (-6.0 dB peak)
        │   │   ├── sfx/                     # 24 normalized 16-bit SFX WAVs (-0.7 dB peak)
        │   │   └── sprites/                 # 6 backdrops + 40 alpha-cut sprites
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/bannerandblade/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── BannerBladeGdxGame.kt    # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── WarModels.kt         # UnitType, TerrainType, SquadState, CommanderId, GamePhase
        │       │   ├── TerrainAndSupplySystem.kt # A* pathing, speeds/hazards, 20% food cliff, forts
        │       │   ├── SquadAndVisibilitySystem.kt # 14-cap, 20-squad cap, Split/Join, 2x Spy LOS
        │       │   ├── TacticalCombatSystem.kt # Unified skirmish + auto-resolve, 9 formations, friendly fire
        │       │   ├── CommanderAiSystem.kt # All 8 historical/mythological commanders & traits
        │       │   ├── CampaignCatalog.kt   # 10 handcrafted campaigns + seeded Custom Battle Generator
        │       │   ├── BannerEngine.kt      # 60 Hz fixed-step accumulator, encounter flow, victory/defeat
        │       │   └── BannerSaveCodec.kt   # Corruption-safe campaign stars, custom formations, settings
        │       ├── render/
        │       │   ├── BannerSprites.kt     # Texture loader & centralized dispose()
        │       │   ├── StrategicMapRenderer.kt # Tile map, fog of war, A* path preview, supply tethers
        │       │   └── TacticalBattleRenderer.kt # 6 backdrops, Y-sorted 14v14 soldiers, arrow arcs, GL_BLEND
        │       ├── input/
        │       │   └── BannerInputController.kt # Touch path draw, pinch/overview, tactical stance deck
        │       ├── audio/
        │       │   └── BannerAudioController.kt # Cooldown SFX, Orchestral vs PC Speaker toggle, haptics
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── BannerHudAndModals.kt # Top HUD, Roster, Encounter Banner, Formation Editor, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (campaign progress, custom formations, settings)
        └── test/java/com/happypuppy/bannerandblade/sim/
            ├── TerrainAndSupplyTest.kt      # Terrain speeds, hazards, 20% food cliff, village/fort supply
            ├── SquadVisibilityAndSpyTest.kt # 14-cap, 20-cap, Split/Join, 2x Spy LOS & lone Spy capture
            ├── TacticalCombatAndRpsTest.kt  # RPS multipliers, fort Archers, friendly fire, unified auto-resolve
            ├── CommanderAiBehaviorTest.kt   # Athena no-surrender, Alexander surrender, Geronimo rough terrain
            ├── CampaignFairnessTest.kt      # All 10 campaigns traversable, flag/fort connectivity, generator
            └── SaveCodecAndContrastTest.kt  # Save round-trips, corrupt fallbacks, WCAG contrast checks
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & Fairness Proofs
1. Scaffold `/Users/guy/dev/android/games/banner-and-blade/` (`com.happypuppy.bannerandblade`, Gradle `9.9.2`, AGP `9.5.2`, libGDX `1.14.2`, `targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, R8 + `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21, zero `INTERNET` permission, `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, synced shared skills).
2. Implement all `sim/` modules (`WarModels.kt`, `TerrainAndSupplySystem.kt`, `SquadAndVisibilitySystem.kt`, `TacticalCombatSystem.kt`, `CommanderAiSystem.kt`, `CampaignCatalog.kt`, `BannerEngine.kt`, `BannerSaveCodec.kt`) with zero Android or libGDX imports.
3. Write `>= 55` deterministic JVM unit tests across the 6 test suites verifying terrain math, `20%` food rationing, `14`-soldier / `20`-squad caps, `2x` Spy vision & capture, RPS counters, Archer friendly fire, unified auto-resolve parity, all 8 Commander AI traits, all 10 campaign solvability proofs, and WCAG contrast.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Synthesized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit medieval tactical pixel-art style prefix to generate all `6` widescreen backdrops and `40` sprites on flat `#FF00FF` magenta (zero pink/magenta on subjects).
2. Run `scripts/process_sprites.py` via `uv` for BFS alpha-cut, enclosed interior cutout pass, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet QA; visually inspect and regenerate any asset with uncut pockets or fringe halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png`, `#0B1020` system splash, and adaptive vector crossed-banner-and-blade launcher icon.
4. Run `scripts/generate_audio.py` to synthesize all `5` original 16-bit music tracks (`-6.0 dB` peak) and `24` SFX (`-0.7 dB` peak), and verify every `.wav` file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Dual Touch Controls, Audio & Option A UI
1. Implement `BannerSprites.kt`, `StrategicMapRenderer.kt`, and `TacticalBattleRenderer.kt` (fog of war, A* route preview, live supply tethers, Y-sorted 14v14 combat, arrow flight & friendly-fire indicator, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `BannerInputController.kt` (tap-select, drag A* routing, drag-merge, pinch/overview, tactical class stance deck, custom formation grid drag) and `BannerAudioController.kt` (cooldown SFX pool, `16-Bit Orchestral` vs `PC Speaker 1984`, clean pause/resume audio stop, haptics, `reducedMotion`).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `BannerHudAndModals.kt`, `GameRepository.kt`, `BannerBladeGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`) exercising Title, Campaign Select, Strategic Map A* routing & Overview, Encounter -> Tactical Battle, Formations & Friendly-Fire Hold, Custom Battle Generator, Pause/Resume + `HOME` auto-pause, Settings, and About with clean `logcat` and verified screenshots in `screenshots/`.
4. Write `README.md` with screenshot gallery, *The Ancient Art of War* (1984) heritage, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
