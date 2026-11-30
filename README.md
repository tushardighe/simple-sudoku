# Simple Sudoku

A Sudoku game for Android tablets, built for a player with low vision: one board, very large numbers, five buttons, and nothing else. No levels to choose, no timer, no scores, no adverts, no accounts.

The full requirements are in [docs/simple-sudoku-prd.md](docs/simple-sudoku-prd.md).

## Screenshots

Taken on the `momtab` emulator (2120 x 3000) from a debug build, with a 6 x 6 board, medium level and the plum colour.

### The game

| Portrait | Landscape |
| --- | --- |
| <img src="docs/screenshots/game-portrait.png" width="320" alt="Game screen in portrait"> | <img src="docs/screenshots/game-landscape.png" width="480" alt="Game screen in landscape"> |

The selected square has a thick frame, and its row, column and box are tinted.

### Playing

| In progress | A mistake |
| --- | --- |
| <img src="docs/screenshots/game-in-progress.png" width="320" alt="A game in progress"> | <img src="docs/screenshots/mistake.png" width="320" alt="A mistake on the board"> |

- **In progress:** every square holding the same number as the selected one is highlighted, and a number key fades once that number is complete.
- **A mistake:** the wrong number is struck through in a dashed frame, the headline becomes an encouragement, and Help me turns yellow with a thicker border.

### Cards

| New game | Finished |
| --- | --- |
| <img src="docs/screenshots/new-game-card.png" width="320" alt="The new game confirmation card"> | <img src="docs/screenshots/win-card.png" width="320" alt="The well done card"> |

### Setup

Opened by holding the flower. Settings come from a Google Sheet; this screen holds the sheet link and shows the settings in use.

<img src="docs/screenshots/setup.png" width="320" alt="The Setup screen">

## Building

```
gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
