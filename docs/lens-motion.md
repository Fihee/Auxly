# Lens motion and compatibility mode

Lens copies how Apple's own apps move. The springs come from frame-by-frame measurements of Apple's recordings and from the values Apple gives in its talks. Menus were fitted at a response of 0.41 s with a damping of 0.82, and the shrinking mini player at 0.42 s with 0.84. Apple names 0.42 s with 0.8 for letting go of a swipe. The press and television springs are estimates.

## Which spring

| `LensMotion` | Response | Damping | Use |
| --- | --- | --- | --- |
| `morph()` | 0.42 s | 0.82 | Glass that changes place or shape: menus, the tab bar, the moving highlight |
| `open()` | 0.42 s | 1 | Something large that a tap opens: the player, an album |
| `release()` | 0.42 s | 0.8 | Letting go after a swipe, started with the finger's speed |
| `follow()` | 0.15 s | 0.86 | Staying behind a moving finger |
| `press()` | 0.25 s | 0.7 | Glass that swells under a finger |
| `focus()` | 0.2 s | 1 | The focused item on a television |

Each call already answers the settings: `snap()` when motion is reduced, and a shorter spring without a bounce in compatibility mode. Call it where the animation starts, so a changed setting applies at once. Pass a threshold such as `IntOffset.VisibilityThreshold` for anything measured in pixels.

With the Lens look, `MaterialTheme.motionScheme` uses the same springs for its spatial specs. Fades keep Material's specs. Television always gets the calm ones.

## Parts

- `Modifier.popupMotion()` grows a menu or dialog out of the button that opened it. The button needs `Modifier.navigationPopupSource()`.
- `rememberLensHighlight`, `Modifier.lensHighlight` and `Modifier.lensHighlightItem` move one drop between tabs, chips or segments.
- `Modifier.miniPlayerCover()` and `Modifier.fullPlayerCover()` mark the two places of the player's cover. `PlayerCoverFlight` carries the cover between them and follows the sheet, so a finger can stop it or turn it around. It is drawn by `BottomSheet` with `morphCollapsedContainer` and only while the sheet moves. Desktop has no sheet; there `Modifier.desktopPlayerArtwork()` does the same with a shared element.
- `rememberAlbumArtworkSource(item, onClick)` lets an album or playlist cover grow into the cover of its page. `YTGridItem`, `YTListItem` and the two page headers already use it. Cards in the Library do not.
- `ModalBottomSheet` stretches when its opening spring passes the resting place, so its lower edge stays at the bottom of the screen.
- `LensSwap` changes one icon or short label into another.
- `rememberLensHover` with `lensLift`, `lensHoverFill` and `lensHoverReveal` answers the mouse.
- `LazyItemScope.lensItemMotion()` and its grid version let rows appear, leave and make room. Items need stable keys.

## Speed

Read animation values only while drawing or placing, never in composition. An element at rest must not keep an animation, a blur or a frame request alive. A tap acts at once; the movement follows it. Do not fade or blur text longer than 0.2 s. Lists do not stagger their rows.

## Compatibility mode

`Settings.shared.usesCompatibilityMode` is the one value to read. It is snapshot state, so a draw block may read it. In this mode:

- Glass is drawn from the still cover colors. `Settings.shared.allowsLiveBlur` is false. A blurred cover that is drawn once stays.
- Springs are shorter and do not bounce. Menus and icons fade with a small change of size, without blur.
- The animated gradient and Liquid player backgrounds become still ones.

Automatic turns it on for any of these reasons:

| Reason | Android | iOS | Desktop |
| --- | --- | --- | --- |
| Slow hardware | Low-RAM flag, about 2 GB of memory or less, or no OpenGL ES 3.1 | 3 GB of memory or less | 4 GB of memory or less, two processors or fewer, or no graphics acceleration |
| Battery saver | Battery saver | Low power mode | Windows battery saver, read when the window gets focus |
| System choice | Animations off or window blurs off | Reduce Motion, Reduce Transparency | The same settings as in [accessibility.md](accessibility.md) |
| Missed frames | Every platform, see below | | |

`MissedFramesEffect` listens to frames only while pages change. A movement counts as slow when half of its frames take longer than 25 ms. Four slow movements out of six turn the mode on. The first three after the start do not count, because they also load code. The result is stored with the app version, so an update measures again, and choosing Automatic again clears it. The memory limits are estimates and have not been checked on slow devices.
