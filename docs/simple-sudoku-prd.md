# Simple Sudoku: Product Requirements

Version 1.1, 30 November 2026

Working title "Simple Sudoku". A standalone app: it shares no code, data, settings or files with any other app, and this document contains everything needed to build it.

## 1. Purpose

A Sudoku game for an 88-year-old with low vision and difficulty telling some colours apart (green and purple in particular). One board, very large numbers, five buttons, and nothing else. No levels to choose, no timer, no scores, no adverts, no accounts.

## 2. Design rules

These apply to every screen and override any other consideration.

1. **Nothing is communicated by colour alone.** Every state is also carried by a shape, a frame, a line or words.
2. **Dark on light, high contrast.** All digits are `#3D1029` on white, pale pink or yellow. Minimum contrast 7:1 for digits.
3. **Large.** Digits are about 70 percent of the square's height. No control on her screen is smaller than 100 mockup pixels in either dimension.
4. **Tap only.** No dragging, swiping, long presses or double taps on her screen.
5. **Nothing is ever lost by accident.** The game saves itself after every move. Starting a new game asks first.
6. **No pressure.** No timer, no move counter, no mistake counter, no statistics, no streaks.

## 3. Target device and platform

- OnePlus 12.1 inch tablet, Android 15 (confirm with `adb shell getprop ro.product.model` and `adb shell getprop ro.build.version.release`).
- Tablet only. Portrait and landscape.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`.
- `INTERNET` permission, used only to read the settings sheet (section 8).
- Sideloaded APK, installed and launched like any other app. Its own project, package name and repository. No shared modules or libraries with other apps beyond public open-source dependencies.

## 4. Reference mockup

Canvas: https://claude.ai/artifact/8CK58fzAq7fjs7g3ZkxgKM

Two playable artboards: Landscape (1260 x 890) and Portrait (890 x 1260). Pixel values below are mockup pixels. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup shows the 9 x 9 board only. The 6 x 6 board follows the same rules with the differences in section 5.6.

## 5. The game screen

There is one screen. It has five parts: headline, board, number keys, Erase and Undo, Help me and New game.

### 5.1 Layout

Padding 40 on all sides. Gaps 18 between rows.

**Landscape:** the board is a 770 square on the left, vertically centred. The right column (gap 36) holds, top to bottom:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline on the left, flower (80) on the right |
| 2 | fills | Number keys in a 3 x 3 grid, gap 12 |
| 3 | 100 | Erase, Undo (two equal buttons, gap 12) |
| 4 | 100 | Help me, New game (two equal buttons, gap 12) |

**Portrait:** one column, 810 wide:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline on the left, flower on the right |
| 2 | 810 | Board |
| 3 | fills (about 132) | Number keys in one row of nine, gap 12 |
| 4 | 100 | Erase, Undo, Help me, New game (four equal buttons, gap 12) |

### 5.2 Board

- Outer frame: `#3D1029`, padding 8, corner radius 22.
- Nine boxes in a 3 x 3 grid with 8 px `#3D1029` gaps (the thick lines).
- Each box holds nine squares with 3 px `#C99BB0` gaps (the thin lines).
- Digits: Nunito weight 900, 58 px at Large, 66 px at Extra large, colour `#3D1029`.

Square states, in order of priority (later rows win):

| State | Appearance |
|---|---|
| Empty or her own number | White fill |
| The puzzle's own number | Pale pink fill `#F8DCE7` |
| Same row, column or box as the selected square (guide on) | Pale yellow fill `#FFF3C4` |
| Holds the same number as the selected square | Strong yellow fill `#FFD166` |
| Selected | Strong yellow fill plus a 6 px `#3D1029` ring inside the square |
| Mistake | See 5.4 |

### 5.3 Playing

- Tapping any square selects it. Only one square is selected at a time.
- Tapping a number key puts that number in the selected square, replacing whatever she had there. If the selected square holds one of the puzzle's own numbers, nothing happens.
- With no square selected, number keys do nothing.
- **Erase** clears the selected square if it holds her own number.
- **Undo** reverses her last change (a number placed, erased, or filled by Help me) and selects that square. Unlimited steps back to the start of the puzzle.
- A number key fades to 30 percent opacity once that number is correctly placed in every row. It still works if tapped.
- Debounce: ignore a second tap on the same control within 300 ms.
- Soft click sound on every accepted tap, if sounds are on.

### 5.4 Mistakes and encouragement

A mistake is a number that differs from the puzzle's solution for that square. It is checked the moment she places it.

**The square:**

- White fill.
- A diagonal line 8 percent of the square's width, corner to corner from bottom-left to top-right, in `#3D1029`, drawn across the digit.
- A 5 px dashed `#3D1029` frame, inset 9 px.
- The digit stays visible beneath the line so she can see what she tried.
- No red, and no change of digit colour.

**The headline:** the word "Sudoku" (60 px, accent colour) is replaced by an encouragement line (30 px, `#3D1029`, up to two lines). Rotate through:

1. "Almost! Try another number."
2. "Good try. Have another go."
3. "So close. Try a different one."

The line clears when she next places a number correctly, erases, or uses Undo. The crossed-out square stays as it is until she changes or erases it.

**The Help me button:** while any mistake is on the board, Help me changes from white with a 4 px border to strong yellow `#FFD166` with a 7 px `#3D1029` border. The thicker border is the non-colour cue.

**No other reaction:** no sound, no vibration, no shake, no counter. Mistakes are never tallied or shown anywhere.

If `show_mistakes` is off (section 8), none of this happens and wrong numbers look like any other number of hers.

### 5.5 Help me

One tap fills one square with the correct number. It chooses the square in this order:

1. The selected square, if it is empty or holds a mistake.
2. Otherwise the first square holding a mistake.
3. Otherwise an empty square, preferring one in the selected square's box, then row, then anywhere.

The filled square becomes the selected square, and the headline reads "Here is one for you." There is no limit on use and no count is kept. A number filled by Help me behaves as her own number afterwards.

If `help_button` is off, the button is hidden and New game takes the full width of that position.

### 5.6 The 6 x 6 board

- Numbers 1 to 6. Six boxes, each 3 squares wide and 2 squares tall, arranged 2 across and 3 down.
- Same frame, line weights and state rules as 9 x 9.
- Digits scale with the square: 88 px at Large, 100 px at Extra large.
- Number keys: landscape 3 x 2 grid; portrait one row of six.

### 5.7 New game

- Tapping New game shows a centred card over a dimmed screen: "Start a new game?" (50 px), "This puzzle will be cleared." (30 px), and two 110 px high buttons: **Keep playing** (white, dark border, on the left) and **New game** (accent fill, on the right).
- Tapping outside the card or pressing system Back is the same as Keep playing.
- If the current puzzle is already finished, New game starts at once without asking.

### 5.8 Finishing

When every square is correct, show a centred card: a large flower (150), "Well done!" (60 px, accent), "You finished the puzzle." (30 px) and one **New game** button. A short, gentle chime plays if sounds are on. No time, score or statistics.

### 5.9 Other behaviour

- Opening the app always resumes the puzzle in progress. There is no title screen or menu.
- System Back on the game screen does nothing. Home leaves the app.
- Rotation relayouts in place and keeps the selection.
- The screen stays on while the game is in the foreground.
- Status bar hidden (immersive mode).
- The flower in the headline is decorative on a short tap. A 2 second hold opens Setup (section 7).

## 6. Puzzles

- Puzzles are generated on the device. No puzzle files, no downloads.
- Every puzzle has exactly one solution.
- Generation: build a random complete grid by backtracking, then remove numbers one at a time in random order, keeping a removal only if the puzzle still has one solution and still meets the level's rule below.

| Level | 9 x 9 numbers given | 6 x 6 numbers given | Solving rule |
|---|---|---|---|
| gentle (default) | 42 to 46 | 20 to 22 | Solvable using only "this is the one number that fits here" and "this is the one place this number fits" |
| medium | 34 to 38 | 16 to 18 | Same rule |
| harder | 28 to 32 | 12 to 14 | One solution; no rule on technique |

- Generation runs off the main thread. If it takes longer than 300 ms, show the empty board frame and nothing else until ready. Never show a spinner with text.
- Unit tests must prove, over at least 500 generated puzzles per level and board size, that each has exactly one solution and meets its given-count range.

## 7. Setup screen

Reached by pressing and holding the flower for 2 seconds. A thin ring fills around the flower from the 0.5 second mark; releasing early cancels. No password. It is the only screen besides the game, and it exists so the settings sheet can be connected and checked.

Contents:

1. **Settings sheet link:** a text field and a Save button.
2. **Refresh now:** fetches the sheet immediately.
3. **Status:** time of the last successful fetch, or the last error in plain words.
4. **Current settings:** a read-only list of every setting in section 8 with the value now in use and whether it came from the sheet or is the default.
5. **Back to the game.**

There are no editable settings on this screen other than the link. All options are changed in the sheet.

## 8. Remote settings from a Google Sheet

The admin changes options by editing a Google Sheet shared as "anyone with the link can view". The app has its own sheet link, its own fetching and parsing code, and its own cache. It does not read any other app's link or settings.

The app reads only a tab named `Sudoku`. The admin may keep that tab in a spreadsheet of its own or alongside tabs used for other purposes; the app neither knows nor cares what else the spreadsheet contains.

### 8.1 Sheet format

A tab named `Sudoku` with two columns, a header row, then one setting per row:

| setting | value |
|---|---|
| board_size | 9 |
| level | gentle |
| show_mistakes | yes |
| help_button | yes |
| guide | yes |
| number_size | large |
| colour | rose |
| sounds | yes |

### 8.2 Settings

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| board_size | `9`, `6` | `9` | Next new game |
| level | `gentle`, `medium`, `harder` | `gentle` | Next new game |
| show_mistakes | `yes`, `no` | `yes` | Immediately |
| help_button | `yes`, `no` | `yes` | Immediately |
| guide | `yes`, `no` | `yes` | Immediately |
| number_size | `large`, `extra_large` | `large` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

`guide` is the pale yellow shading of the selected square's row, column and box. `colour` sets the accent (headline, New game button): rose `#A8245F`, plum `#6E2A7F`, lavender `#5B4A9E`.

A change to `board_size` or `level` never interrupts a puzzle in progress.

### 8.3 Fetching

- Read the tab as CSV over HTTPS: `https://docs.google.com/spreadsheets/d/<sheet id>/gviz/tq?tqx=out:csv&sheet=Sudoku`. Extract the sheet id from whatever link form the admin pastes.
- Fetch when the app comes to the foreground if the last successful fetch is more than 15 minutes old, and on Refresh now.
- Timeout 10 seconds. Fetching never blocks or delays the game.
- Cache the last good settings on the device. Offline, or on any error, keep using the cache; with no cache, use the defaults.
- Parsing is forgiving: setting names and values are trimmed and case-insensitive; `yes/no`, `true/false`, `on/off` and `1/0` are all accepted; unknown rows are ignored; an invalid value falls back to that setting's default and is reported on the Setup screen.
- She never sees an error, a loading indicator or any sign that a fetch happened.
- Only settings are read. The app sends nothing about her play anywhere.

## 9. Visual design

| Token | Value |
|---|---|
| Ground | `#FFF0F5` |
| Ink (digits, frames, dark borders) | `#3D1029` |
| Secondary text | `#5C2A44` |
| Accent, default (rose) | `#A8245F` |
| Thin grid lines | `#C99BB0` |
| Puzzle's own squares | `#F8DCE7` |
| Guide | `#FFF3C4` |
| Selected and same number | `#FFD166` |
| Key border and shadow | `#F3A9C4` |
| Dimmed overlay | `#3D1029` at 60 percent |

- **Typeface:** Nunito 700 and 900, bundled.
- **Number keys:** white, 4 px `#F3A9C4` border, radius 24, solid shadow 6 px down in `#F3A9C4`, digit 72 px (landscape) or 62 px (portrait).
- **Erase, Undo, Help me:** white, 4 px `#3D1029` border, radius 28, 30 px label.
- **New game:** accent fill, white 30 px label, radius 28.
- **Pressed state:** scale to 97 percent.
- **Flower:** drawn in code, no image assets. On a 24 unit square: five round petals of radius 4 in `#EE7FA8`, centred at (12, 6.5), (17.2, 10.3), (15.2, 16.4), (8.8, 16.4) and (6.8, 10.3), and a centre of radius 2.6 at (12, 12) in `#FFD166`.
- **Motion:** none beyond the press scale and a 150 ms fade for the cards.

## 10. Language

- All text from string resources, English and Hindi, chosen by the device language.
- Digits are always Western numerals (1 to 9).
- Strings to translate: Sudoku, Erase, Undo, Help me, New game, Keep playing, Start a new game?, This puzzle will be cleared., Well done!, You finished the puzzle., the three encouragement lines, Here is one for you., and the Setup screen text.

## 11. Saved state

Stored on the device and written after every move:

- Board size and level of the current puzzle, its solution, which squares are the puzzle's own, her numbers, the undo history and the selected square.
- The sheet link and the cached settings, in this app's private storage.

A corrupt save falls back to a fresh gentle puzzle without a crash or a message.

## 12. Out of scope

Pencil notes, timers, scores, statistics, daily challenges, themes, achievements, adverts, accounts, sharing, multiple saved games, puzzle import, phone layout, and any in-app settings other than the sheet link.

## 13. Acceptance tests on the tablet

1. The app opens straight onto a puzzle, and reopening after a reboot shows the same puzzle with her numbers intact.
2. Tap a square, tap a number: the number appears, and every square with that number turns strong yellow.
3. Tapping a number while one of the puzzle's own squares is selected changes nothing.
4. A wrong number shows the diagonal line and dashed frame, the headline shows an encouragement line, and Help me gains its yellow fill and thick border.
5. Viewed in greyscale (Developer options, Simulate colour space, Monochromacy), every state in 5.2 and 5.4 is still distinguishable.
6. Help me with a mistake on the board corrects that square. Help me with no mistake fills the selected empty square.
7. Undo steps back through numbers, erasures and Help me fills in order.
8. New game during a puzzle asks first, and Keep playing returns with nothing changed. New game after finishing starts at once.
9. Completing the puzzle shows "Well done!" and nothing about time or mistakes.
10. Rotating at any moment, including with a card showing, keeps the puzzle, the selection and the card.
11. Changing `board_size` to 6 in the sheet, then Refresh now: the current 9 x 9 puzzle continues, and the next new game is 6 x 6 with six number keys.
12. Setting `help_button` to no hides the button at once and New game fills the space.
13. With Wi-Fi off, the app starts and plays normally using the last settings, with no visible error.
14. An invalid value in the sheet (for example `board_size` = 7) falls back to the default and is reported on the Setup screen.
15. Holding the flower for 2 seconds opens Setup, and a short tap does nothing.
16. Switching the device language to Hindi changes all text, and digits remain 1 to 9.

## 14. Suggested build order

1. Puzzle generator and solver with their unit tests, for both board sizes.
2. Game screen in both orientations with play, mistakes, Help me, Undo and saved state.
3. The 6 x 6 board.
4. Setup screen and sheet settings.
5. Hindi strings, sounds, and the full acceptance pass.
