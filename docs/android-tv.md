# Android TV

Android TV uses the same Compose UI as tablets. A change to a shared screen also changes the TV app. With the Lens look, the side menu, Home and the player have their own TV layout, in `LensTvMenu.kt`, `LensTvHome.kt` and `LensTvPlayer.kt`. `usesLensLook()` is false on TV, and `usesLensTvLook()` is true only there.

## Detection

`Context.isAndroidTv()` in `TvUtils.kt` treats a device as a TV when it runs in television UI mode or declares the Leanback, television or Fire TV feature. Some TV boxes ship phone builds that declare none of these. They count as a TV when they have USB host and Ethernet but no touchscreen or battery, and are not a car, PC or ChromeOS device.

The result reaches shared UI through `LocalIsTv`. Read that instead of checking the platform or the screen size.

## Focus

The remote only reaches what can take focus, and the user can only follow it when the focus is visible. The Lens look shows it with glass and a lift, the other looks with a ring. The same modifiers draw both.

- Clickables and Material controls draw a ring on their own. An item whose corners are not 12 dp needs `focusOutline(shape)` before `clip` and the click modifier. A clickable that passes its own `ripple()` as well needs `ripple(enableFocusIndication = false)`, or it draws two rings.
- Rows with buttons inside need `tvRowActions()` before the click modifier. Right moves into the buttons and Left moves back to the row.
- Floating buttons need `tvFloatingButton()`, so Up returns to the list under them.
- Masked carousel items need `tvCarouselItem()`, so a focused item scrolls fully into view.
- Do not disable or remove a control in response to its own click. The remote loses its place. `TvNavigationFocus` returns focus to the page when it happens anyway.
- Use `PointerSelectionContainer` instead of `SelectionContainer`, which is an invisible stop for the remote.
- Turn pull-to-refresh off on TV. Focus scrolling pulls the indicator out and nothing releases it.

`TvNavigationFocus` wraps every page. It focuses the page when it opens and restores the opened item on Back. In `MetrolistApp`, Up and Down never enter the navigation rail from a page. Left does.

## Lens glass

- `appLook(isTv = true)` makes pages clear and containers faintly white, so `LensTvAmbientBackground` shows through everything. Use `colorScheme.opaqueSurface` for what has to hide something, and `Modifier.lensTvBackdrop()` for a bar that content scrolls under.
- `Modifier.lensGlass(shape)` becomes `lensTvGlass` on a television. It draws the background picture again at its own place, lighter and with a bright rim. Nothing is blurred while a page moves.
- A window gets solid colors from `LensTvSolidColors`, because a dialog has no page colors behind it. Wrap what lies on glass inside a window in `LensTvClearColors`.
- `LensTvFocus` has three forms. `focusOutline` and `tvFocusHighlight(outlined = true)` slide a sheet of glass behind rows and covers. It reaches past the item, so they must come before `clip`. `tvFocusHighlight` turns a control into solid white glass with dark icons, and drops its faint fill. `solid = false` gives a halo to controls that are solid already.
- The lift is drawn, not laid out, with `LensMotion.focus()`. Leave about 20 dp between covers.
- `Modifier.tvMainAction()` puts the remote on the main button once when a page opens.

## Lens side menu and Home

The menu lists Search, Home, New, Jam and Library, with the account above and the open player below. Its order is set through focus requesters in `MetrolistNavigationScaffold`, because the default focus search would leave the menu for the page.

Home shows every shelf of covers as one row. Two `BringIntoViewSpec`s decide the scrolling. A row keeps the focused cover at its start, and the page keeps the heading of the focused row on the screen. The page's actions and moods are in its header, which Up reaches from the first row.

`LensTvAmbientBackground` colors the screen from the focused cover. It stretches an image of a few pixels instead of blurring, because a blur of the whole screen is too slow on streaming sticks. Pages must leave their background transparent to show it.

## Lens player

While music plays, the buttons go away after seven seconds. Left and Right then change the song, and Up, Down or OK bring the buttons back. The hidden buttons stay composed and keep the focus, so a key that acts while they are hidden is consumed until its release. Otherwise holding OK would also press the focused button.

The song, its cover and the lyrics share one layout, so opening the lyrics does not remove the focused button. The queue opens as a row of covers over the player. Its button opens the full queue for editing.

The microphone button turns on karaoke and opens the lyrics. While karaoke is on, the button beside it shows the code that makes a phone the microphone. Its voice level bar takes Left and Right while it has the focus. The APK ships ONNX Runtime for 32-bit ARM because TVs run 32-bit Android even on 64-bit processors.

## Checking a change

Use an Android TV emulator and move through the screen with the D-pad only. Check both directions, Back, holding OK, and the mini player at the bottom. `adb shell input keyevent --longpress` sends the release immediately on Android 9, so it acts as a click there.
