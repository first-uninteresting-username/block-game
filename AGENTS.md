# block-game

Android block puzzle: Kotlin, Jetpack Compose, Material 3 Expressive with dynamic (Material You) color. It's an original game in the genre: its own name, art and sounds. Don't copy any existing game's name, art, sounds or look.

## Scope

Build only what the spec covers; propose anything else to the maintainer before writing it. Spec:

- 8×8 board. Three pieces per set, from the fixed set in `game/Pieces.kt`, with no rotation. Drag and drop. Full rows and columns clear.
- No loss from bad luck: every dealt set must fit in full, in some order, on the board it is dealt for.
- Scoring: 1 per cell placed, plus 10·n² × the streak multiplier for clearing n lines in one move. The multiplier grows by 1 with each move that clears and resets after 3 moves without a clear. A move without a clear only counts toward that if some order and placement of the set's remaining pieces could have cleared a line (`Solver.canClear`); forced moves never count. Nothing on screen marks a free move. A full-board clear adds +300.
- Unlimited undo, but only within the current set: a new deal clears the history, so a set can never be rerolled. Unlimited hint.
- The game, including its undo history, is saved after every move and restored on launch. Stats: best score, games played, best streak, most lines at once, total lines. A game is counted when a new one starts.
- Synthesized sound effects (nothing bundled) and haptics, each with a toggle.

Dependencies stay FOSS: AndroidX, Compose, kotlinx, AboutLibraries. The app has no network access.

AboutLibraries collects every bundled dependency's license for the About screen and fails the build on any license outside `allowedLicenses` in `app/build.gradle.kts`. Bundled material that is not a Gradle dependency (icons) gets an entry in `app/aboutlibraries/libraries/`.

## Layout

- `game/`: pure Kotlin, no Android imports. `Board` (64-bit masks), `Solver`, `Dealer`, `Game`/`Session` (scoring, undo). All covered by unit tests in `app/src/test`.
- `color/`: HCT color math and Material's harmonize rule, written in-repo from the CAM16 formulas. `PiecePalette` maps each piece family to a Hack Club brand hue, shifted toward the wallpaper's primary color, at fixed tones per light/dark mode.
- `ui/`: Compose screens. `GameScreen` handles dragging, the drop preview, the hint, and the clear animations (`MaterialShapes` morph).

## Invariants

- `Dealer.deal` only returns a set that `Solver.solvable` accepts. Its last-resort fallback is three single cells, which always fit: once full lines are cleared, every row has at least one empty cell. `DealerTest.everyDealFitsOnReachableBoards` fuzzes this over hundreds of games; keep it passing.
- Deals are seeded by `(seed, dealIndex)`, so restoring or undoing never changes upcoming pieces.
- `GameState` and `Session` are serialized to `game.json`. Renaming or removing their fields breaks saved games; add fields with defaults instead.

## Environment

Run everything inside devenv: `devenv shell -- ./gradlew testDebugUnitTest assembleDebug lintDebug`. The SDK comes from the `android-nixpkgs` input, because Compose needs compileSdk 37.2, which nixpkgs `androidenv` lacks. `buildToolsVersion` in `app/build.gradle.kts` must match `android.buildTools.version` in `devenv.nix`. The Nix SDK is read-only, so AGP can't fetch a missing version.

For an emulator, put a separate emulator SDK in the gitignored `devenv.local.nix` (built with `inputs.android-nixpkgs.sdk`, which needs `emulator` and a system image). Don't put it in `devenv.nix`: it would download a system image into every build.

A change is done when `testDebugUnitTest`, `assembleDebug` and `lintDebug` all pass with no new warnings.

## Releases

Bump `versionCode` and `versionName`, then push tag `v<versionName>`. `.github/workflows/release.yml` runs the unit tests, signs with the `RELEASE_*` repository secrets, and attaches the APK to a GitHub release, which Obtainium tracks.

The release keystore and its passwords are in `secrets/release.yaml`, encrypted with sops to the age key of the maintainer's machine (`.sops.yaml`). Decrypt it with `run0 sops-easy -d secrets/release.yaml`. Never commit the decrypted keystore.
