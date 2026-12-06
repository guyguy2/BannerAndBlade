# Art of War: Banner & Blade

A 16-bit libGDX (Kotlin) real-time maneuver and tactical combat spiritual successor to *The Ancient Art of War* (1984, Evryware / Broderbund), built for Android phones with Tactical Pause-and-Order, A* terrain-aware touch routing, live supply tethers, custom 16-bit pixel art, and synthesized 16-bit audio.

## Screenshots (`Pixel_10`, `emu64a16k` 16 KB)

| Title Screen | Campaign Select (10 Theaters) |
|---|---|
| ![Title Screen](screenshots/01_title.png) | ![Campaign Select](screenshots/02_campaign_select.png) |

| Strategic Theater Map | Side-View Tactical Battle |
|---|---|
| ![Strategic Map](screenshots/03_strategic_map.png) | ![Tactical Battle](screenshots/04_tactical_battle.png) |

| Custom Battle Generator | Lifecycle Auto-Pause |
|---|---|
| ![Custom Battle Generator](screenshots/05_custom_battle.png) | ![Pause Modal](screenshots/06_pause_modal.png) |

| Grouped Settings | About Banner & Blade |
|---|---|
| ![Settings](screenshots/07_settings.png) | ![About](screenshots/08_about.png) |

## Historical Heritage & Gameplay Features

- **Pure Real-Time Maneuver Warfare:** No base-building or resource mining. Command up to `20` active theater squads (`14`-soldier squad cap) with Split/Join logistics across an `18x11` strategic grid.
- **RPS Unit Triangle + Recon Spies:** `Knights > Barbarians > Archers > Knights`, plus fast `2x`-vision non-combatant `Spies` who lift Fog of War and are captured if caught alone.
- **Terrain & Supply Logistics:** `Plains`, `Road`, `Bridge` (zero drowning), `Forest` (`0.40x` concealment), `Hills`, `Desert` (blocks idle recovery), `River`/`Swamp` (scenario-tunable water danger), `Mountain` (`+2` sight, high-ground advantage), `Villages` (`100%` food refill, Short/Medium/Long supply tethers, `<20%` rationing cliff), and `Forts` (`+45%` Archer wall defense, Rarely/Often/Very Often recruitment).
- **Unified Tactical Combat & Friendly Fire:** Side-view `14v14` skirmishes with `5` built-in formations plus `4` customizable drag-grid slots (`6..9`), class stance buttons (`ADVANCE`, `HOLD`, `VOLLEY`, `HOLD FIRE`, `RETREAT`), active Archer friendly fire, and unified headless `resolveAutoBattle()` parity.
- **8 Distinct AI Commanders:** `Ivan the Reckless`, `Athena` (never surrenders), `Alexander` (honorable surrender), `Julius Caesar`, `Genghis Khan`, `Napoleon`, `Geronimo` (bypasses Forest/Mountain speed penalties), and `Sun Tzu`.
- **10 Handcrafted Campaigns + Seeded Custom Battle Generator:** Deterministic `SplitMix64` map generator across 5 biomes with dual rulesets (`Tactical 16-Bit` vs `Classic 1984`).
- **Original 16-Bit Art & Synthesized Audio:** `6` pixel-art backdrops (`1024x576`), `40` alpha-cut sprites, `5` music tracks (`-6.0 dB` peak), `24` SFX (`-0.7 dB` peak), and an optional `PC Speaker 1984` monophonic audio style.
- **100% Offline-First:** Zero `INTERNET` permission, zero ads, zero analytics, zero telemetry.

## Architecture

```text
banner-and-blade/
├── app/src/main/java/com/happypuppy/bannerandblade/
│   ├── AndroidLauncher.kt            # Android 12+ splash hold, edge-to-edge bars, ANIMATOR_DURATION_SCALE
│   ├── BannerBladeGdxGame.kt         # Thin ApplicationAdapter, ExtendViewport(960, 540)
│   ├── sim/                          # 100% Pure Kotlin (zero android.* or com.badlogic.gdx.* imports)
│   │   ├── WarModels.kt
│   │   ├── TerrainAndSupplySystem.kt
│   │   ├── SquadAndVisibilitySystem.kt
│   │   ├── TacticalCombatSystem.kt
│   │   ├── CommanderAiSystem.kt
│   │   ├── CampaignCatalog.kt
│   │   ├── BannerEngine.kt
│   │   └── BannerSaveCodec.kt
│   ├── render/                       # BannerSprites, StrategicMapRenderer, TacticalBattleRenderer
│   ├── input/                        # BannerInputController (touch routing, pinch/pan, stance deck)
│   ├── audio/                        # BannerAudioController (cooldown SFX, Orchestral vs PC Speaker)
│   ├── ui/                           # GameUiPrimitives, StartupSplashController, BannerHudAndModals
│   └── data/                         # GameRepository (local Preferences persistence)
├── app/src/test/java/com/happypuppy/bannerandblade/sim/  # 60 deterministic JVM unit tests
└── scripts/                          # generate_pixel_art.py, process_sprites.py, generate_audio.py
```

## Build, Test & Emulator Verification

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Install and launch on `Pixel_10` (`emulator-5564`):

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.bannerandblade/.AndroidLauncher
```

## License

Licensed under the [MIT](LICENSE) License.
