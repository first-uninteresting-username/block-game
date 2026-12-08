# block-game

A block puzzle for Android. Drag pieces onto an 8×8 board and fill rows or columns to clear them. Each set of three pieces is checked before it's dealt, so you only ever lose through your own placements, never because of a bad deal.

- Chain clears for a growing streak multiplier
- Unlimited undo within the current set, and a hint that shows a placement that works
- Material 3 Expressive with Material You colors; piece hues come from the [Hack Club palette](https://design.hackclub.com/tokens/), harmonized toward your wallpaper
- Sound effects synthesized in the app, haptics, stats
- No ads, no tracking, no network access

Requires Android 12+.

## Install

[<img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="48">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.first_uninteresting_username.blockgame%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ffirst-uninteresting-username%2Fblock-game%22%2C%22author%22%3A%22first-uninteresting-username%22%2C%22name%22%3A%22block-game%22%7D)

Or add this repository's URL in [Obtainium](https://github.com/ImranR98/Obtainium), or download the APK from Releases.

## Rules

- You get three pieces at a time. Pieces don't rotate. When all three are placed, a new set is dealt.
- Every full row and column clears.
- Each placed cell scores 1 point. Clearing *n* lines in one move scores 10·*n*², times the streak multiplier.
- Every move that clears raises the multiplier by 1 (×1, ×2, ×3…). Three moves in a row without a clear reset it. A move only counts if the pieces you had left could have cleared a line, so forced moves never cost you the streak.
- Clearing the whole board scores +300.
- The game ends when none of the remaining pieces fit.

## Build

```sh
devenv shell -- ./gradlew testDebugUnitTest assembleDebug
```

## License

GPL-3.0.
