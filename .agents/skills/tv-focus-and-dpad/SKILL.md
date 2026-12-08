---
name: tv-focus-and-dpad
description: D-pad focus rules for Velvet's Compose for TV screens - initial focus, row and grid focus restore, long-press OK, Back behaviour, focus traps, top-nav entry and exit, and how to test focus journeys with key events on Robolectric and on a Fire TV with adb. Use whenever you build or change anything focusable on TV, fix a focus bug, or write a TV interaction test. Complements Google's leanback-to-compose-tv-migration skill.
---

# TV focus and D-pad

Read Google's `leanback-to-compose-tv-migration` skill (sections "D-pad focus handling" and
"Lazy containers") first; this skill adds Velvet's rules on top. Visuals of focus are in
`velvet-design-system`.

## Rules

1. **Every action works with the remote**: four arrows, OK, long-press OK, Back. Nothing requires
   touch, a pointer, or a keyboard shortcut.
2. **Initial focus is explicit.** Each screen requests focus on its primary element once content is
   ready (`LaunchedEffect(contentReady) { primary.requestFocus() }`), never on an item that may not
   be composed yet. Home: the first continue-watching card, or the hero's Play when there is none.
   Detail: Play / Resume. The sources panel: the release Play picks. Player: Play/Pause (the
   controls are up at the start). Content that appears later (controls fading in) must be composed
   by the time the request runs: compose it in the frame it is shown, not when its animation starts.
3. **Rows and grids remember.** `Modifier.focusRestorer()` on every `LazyRow`, `LazyColumn` of
   rows and grid, with no fallback lambda. Leaving a row and coming back lands on the last item.
   Back from Detail lands on the card that opened it.
4. **No traps, no dead ends.** From any element, the arrows reach every other region of the screen;
   Up from the first content row reaches the top nav; Down from the top nav returns to where you
   were (not to the first row). Use `focusProperties { up = …; down = … }` and `focusGroup()` only
   where spatial search picks the wrong target; don't hand-wire whole screens.
5. **Back is predictable.** Back closes the topmost layer: an open panel or sheet, then the
   player's controls, then the screen. On Home, Back from a row returns focus to the first row; Back
   again exits the app. Handle Back through NavigationEvent (`navigation-event` skill), never by
   intercepting `KEYCODE_BACK` in a composable. Compose first takes Back as a focus move out of the
   focused item's group (`FocusDirection.Exit`): if a parent can take focus (a screen that is
   `focusable()` itself, as the player is), focus moves there, the key is eaten and the press does
   nothing. Under such a parent, wrap the content in a group that cancels `Exit`
   (`focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Exit) cancelFocusChange() } }`).
6. **Long-press OK** is the secondary action and always has a visible hint in the focused state
   (for example "Hold OK for details"). Implement with tv-material's `onLongClick`.
7. **Focus survives data changes.** Lists use stable `key`s so a refresh doesn't move or drop focus.
   Removing the focused item moves focus to its neighbour, never to nowhere.
8. **Text input**: the on-screen keyboard is the system IME. Search fields chain focus to results
   with `imeAction = ImeAction.Search` and `keyboardActions`; Down from the field enters results.
9. **The player**: with the controls hidden any key shows them with focus on Play/Pause; Left/Right
   also seek 10 s and OK also toggles play/pause, and the rest of that press (repeats, release) is
   the screen's, so it never walks the row or clicks Play. With them up a control always has focus,
   never the screen behind them: the arrows move between the controls (Left/Right along the bottom
   row, Up to the seek bar and on to what stands over it, Down back to the button it came from), a
   closing panel gives focus back to its button, and a control that goes gives it to Play. Media
   keys (play/pause, fast-forward, rewind) always work through MediaSession.

## Testing focus

Robolectric + Compose UI test, TV qualifier (`@Config(qualifiers = "w960dp-h540dp-television-xhdpi")`):

```kotlin
@Test
fun backFromDetailRestoresFocusedCard() = runComposeUiTest {
    setContent { VelvetTvTestHost(fakes) { HomeRoute() } }
    onNodeWithTag("row:continue").performKeyInput { pressKey(Key.DirectionRight); pressKey(Key.DirectionRight) }
    onNodeWithTag("card:tt0903747").assertIsFocused()
    onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
    onNodeWithTag("screen:detail").assertExists()
    onRoot().performKeyInput { pressKey(Key.Back) }
    onNodeWithTag("card:tt0903747").assertIsFocused()
}
```

- Give focusable elements stable test tags (`card:<id>`, `row:<id>`, `nav:<page>`, `btn:<action>`).
- Every screen has tests for: initial focus, row restore, Up/Down to and from the nav, long-press,
  Back, and the focus target after data refresh.
- Long press in tests: `performKeyInput { keyDown(Key.DirectionCenter); advanceEventTime(700); keyUp(Key.DirectionCenter) }`.
- Back in tests goes through the activity as the system sends it,
  `activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, KEYCODE_BACK))` then `ACTION_UP` (on `sdk = [28]` for
  Fire OS and the Bravia), so a Back that focus eats fails the test; calling the dispatcher's
  `onBackPressed()` directly skips the screen and cannot catch it (`PlayerTvBackTest`).

On the Fire TV over `adb connect <ip>:5555` (real devices only, never an emulator):

```sh
adb shell input keyevent KEYCODE_DPAD_DOWN      # UP, LEFT, RIGHT, CENTER, BACK
adb shell input keyevent --longpress KEYCODE_DPAD_CENTER
adb exec-out screencap -p > focus.png
```

Walk the journey, screenshot each step, and check the focused element is visible, scaled, unclipped
and where you expected. Report the journey and the screenshots (see `velvet-verify`).
