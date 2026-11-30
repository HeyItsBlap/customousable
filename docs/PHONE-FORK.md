# Customousable — CAT S22 phone fork (v1.0.3 baseline)

Customousable is a phone-oriented fork of [virresh/matvt](https://github.com/virresh/matvt)
for the CAT S22 Flip (Android 13 / LineageOS 20 GSI). It restores the behavior of
the **shipped v1.0.3 phone release** and adds only the requested extras:

1. activation-key matching by key code or Linux scan code, with a hardware
   `CAPTURE KEY` control;
2. the two original cursors, six selectable 32x32 custom cursors, two animated
   cursor packs (Kirby, Star), and an automatic vertical-resize scroll cursor;
3. the shipped phone release's mouse-size range (0..20 at 10 px per step) and
   scroll-speed control, with the bordered-window control removed;
4. a cursor visibility/idle-hide fix and a center hotspot for the crosshair;
5. the minimum build-toolchain changes needed to build on a current SDK;
6. a corrected accessibility overlay window type.

Upstream MATVT is GPLv3. The `v1.03` tag predates the upstream commit that added
the license file (`807be4b`), so this tree carries the upstream GPLv3
`LICENSE` text for clarity.

> **Artwork licensing (read before redistributing).** The application code is
> GPLv3, but GPLv3 does **not** cover the bundled third-party cursor artwork.
> The six selectable custom static cursors come from cursors-4u.com pages marked
> `License Unknown` (the Minecraft crosshair page is marked `Personal Use
> Only`); the two animated sets arrived as user-supplied `.ani` files with no
> license statement; the replacement scroll cursor's source page is labelled
> CC0 but that label was not independently verified. The repository owner has
> chosen to publish this build as-is **with** that artwork, with rights
> unverified. See [Cursor artwork and licensing](#cursor-artwork-and-licensing).
> This document does not claim the art bundle is public domain, cleared, or
> GPL-licensed.

## Baseline verification

The GitHub release named **MATVT v1.03 Phone** is the last upstream phone release. It was
published 2021-04-10 against tag `phone-v1.03`:

- Release: <https://github.com/virresh/matvt/releases/tag/phone-v1.03>
- Released package: `com.android.cts.io.github.virresh.matvt`
- Released version: `1.0.3` / versionCode `103`
- Released SDK levels: min 23, target 29
- Release notes: phone parity with the TV build for Android 7+, with a warning
  that the phone source was not published at release time.

The `phone-v1.03` tag is **not** the shipped binary's source. Its
`app/build.gradle` still says `1.0.1` / versionCode `101`, and its engine lacks
the released scroll-speed, bordered-window and boss-key-disable controls. The
decompiled release APK instead matches the **v1.03 TV source** for movement,
scroll and settings, with a phone-specific click path. The clean baseline
therefore uses tag `v1.03` (commit `1a163bc`) and reconstructs only the click
path from the shipped APK:

- shipped phone click: one `dispatchGesture()` tap at the cursor on
  `DPAD_CENTER`, `ENTER` or `NUMPAD_ENTER` up, then the key is consumed;
- shipped phone scroll: `scrollSpeed + 20` ms stroke, momentum `12 + stack`;
- shipped phone disappear timer: 30 s.

The actual source of the shipped phone APK was never fully published, so this is
a behavioral reconstruction, not a byte-for-byte source recovery.

| Item | Value |
|---|---|
| Upstream phone release | `phone-v1.03` (2021-04-10) |
| Baseline source tag used | `v1.03` - `1a163bcad9e17a84aa9d05a2db10813018509d2d` |
| Stale phone tag source | `phone-v1.03` (`1.0.1` / vc101) |
| Fork version | `1.0.3-catfork.6`, versionCode `110` |
| Package | `io.github.virresh.matvt` |

Debug builds are signed with the local Gradle debug certificate and are not
redistributable releases.

## Why v1.0.4 broke clicks and scrolling

The v1.0.4 engine (commit `ae5ca99`) and the shipped v1.0.3 phone engine differ
in the actual input path, not just the version label:

- **v1.0.4 click:** on `DPAD_CENTER` up it walks every accessibility window,
  performs `ACTION_ACCESSIBILITY_FOCUS` on nodes under the cursor, clicks a node
  only for the IME or the Google TV launcher, and otherwise dispatches a
  gesture. Crucially it leaves `consumed` false, so the same `DPAD_CENTER` event
  continues to the foreground app after the synthetic tap.
- **v1.0.3 phone click:** it dispatches one gesture at the cursor and consumes
  the key. It does not traverse windows or move accessibility focus. Unlike
  v1.0.4, its click keys are `DPAD_CENTER` (23), `ENTER` (66) and
  `NUMPAD_ENTER` (160), which matters on a phone keypad.
- **v1.0.4 scroll:** `scrollSpeed + 8` ms stroke and `20 + stack` momentum;
  **v1.0.3 phone scroll:** `scrollSpeed + 20` ms and `12 + stack`.
- **v1.0.4 disappearance:** fixed 10 s timer; **v1.0.3 phone:** 30 s.
- **v1.0.4 also added** the boss-key three-way toggle and changed the service
  feedback type/timeout. Those are not part of this phone baseline.

The concrete regression is therefore the v1.0.4 click/focus path, the
non-consumed key event, and the loss of `ENTER`/`NUMPAD_ENTER` click keys, plus
its shorter scroll stroke. On a phone keypad that reports its center button as
`ENTER` or `NUMPAD_ENTER`, v1.0.4 would neither click nor consume it; that is a
plausible major cause of the reported broken clicking and is now restored. This fork restores the
shipped phone path and removes the now-unused node-walking helpers.

The old overlay type expression
`TYPE_ACCESSIBILITY_OVERLAY | TYPE_SYSTEM_OVERLAY` collapses to
`TYPE_APPLICATION_OVERLAY` (2038) on API 26+. This build uses the dedicated
`TYPE_ACCESSIBILITY_OVERLAY` (2032), the correct window type for a cursor owned
by an accessibility service.

## What changed

### Activation key: key code or scan code

- `KeyEventMatcher` contains the matching rules with no Android imports:
  - legacy/default mode is **key code**; `CB_OVERRIDE_VAL` still defaults to
    `164` (`KEYCODE_MUTE`), so an existing install keeps its activation key;
  - scan-code mode compares only `KeyEvent.getScanCode()` and never falls back
    to key code at match time;
  - zero and negative configured/incoming values never match;
  - unknown/corrupt mode strings fall back to key-code mode.
- `Helper` stores `CB_OVERRIDE_MODE`, `CB_OVERRIDE_KEYCODE` and
  `CB_OVERRIDE_SCANCODE` while keeping `CB_OVERRIDE_VAL` as the selected value
  for older builds. Downgrading while scan-code mode is active is not
  supported.
- The settings screen has a `Key code` / `Scan code` selector, a `CAPTURE KEY`
  button, and a status line showing both raw values. Capture displays both
  codes, fills the selected mode's field, and falls back to key-code mode with
  an explanation when the event has scan code 0.
- `KeyCaptureState` makes the accessibility service pass keys through while
  capture is armed. It is cleared on the captured key's `ACTION_UP`, on
  cancellation, and in `onPause`; key code 0 is handled explicitly. This lets
  Back and other normally consumed keys reach the activity.
- `MouseEventService` loads the saved mode on connect and `GuiActivity` applies
  a saved change to the live service immediately, without a restart.

### Cursors and scroll mode

- The carousel order is `Default`, `Light`, `BMO`, `Crosshair`, `Pikachu`,
  `Gastly`, `Ivysaur`, `Gengar`, `Kirby`, `Star`. The two upstream names are
  unchanged so old preferences survive; the old lowercase `default` is matched
  case-insensitively.
- The seven new static PNGs are exact 32x32 central crops of the supplied 96x96
  WebP previews, stored in `drawable-nodpi`. They are drawn with nearest-neighbour
  scaling to keep pixel art crisp; the two original cursors remain smooth.
- Mouse size follows the shipped phone release exactly: slider positions
  `0..20` and a rendered edge of `(position + 1) * 10` px, i.e. 10..210 px in
  10 px steps. `CursorSizing` contains the pure mapping and is unit-tested.
- Upgrading from catfork.2 remaps the old five-position slider exactly:
  positions 0/1/2/3 become 4/9/14/19 and keep 50/100/150/200 px. The old
  250 px maximum cannot fit the phone's 210 px maximum and becomes 20. The
  one-shot remap is marked by `PHONE_CONTROLS_MIGRATED`.
- While scroll mode is active, `MouseCursorView` shows
  `cursor_scroll_vertical`. The scroll cursor is deliberately exempt from the
  30 s idle hide: it stays visible while scroll mode and mouse mode are both
  active, and leaving scroll mode starts a fresh regular-mode countdown.
  Entering scroll mode cancels any pending regular-mode hide, so a stale timer
  cannot remove it. The automatic scroll cursor is not in the spinner.

### Cursor visibility and hotspots (catfork.4)

The catfork.3 build had two independent visibility bugs in
`MouseEmulationEngine`: every repeated movement `ACTION_DOWN` orphaned a
previously posted hide callback so it could never be cancelled (holding a
direction queued un-cancellable hides), and a hide could be posted on key-up
even while scroll mode was active.

`CursorVisibilityController` now owns exactly one pending hide callback. Every
movement repeat and release cancels the previous callback and starts a new 30 s
countdown from the last activity; a replaced callback is identity-checked and
cannot hide the cursor if it still reaches the scheduler. The 30 ms movement
runnable also refreshes activity on each tick, so visibility does not depend
only on the platform delivering key-repeat ACTION_DOWN events. Scroll-mode entry
cancels the callback and schedules nothing; leaving scroll mode schedules a
fresh 30 s timeout; mouse-off and service teardown cancel everything and hide
the overlay. The accessibility service calls `shutdown()` in `onDestroy()`.
Orientation changes do not alter this state, so rotating the phone cannot by
itself hide an active scroll cursor. Held boss/Info keys no longer restart the
mode decision on each key repeat: one press makes one short/long or Info
decision, while D-pad/color movement repeats are unchanged.

Hotspots: the logical pointer coordinate remains the click/gesture coordinate
for every cursor. `CursorHotspot` maps only the draw origin:

- Crosshair: the supplied 32x32 artwork's bars span pixels 0..26 and intersect
  at 13.5,13.5, not the tile center. Its scaled bitmap is drawn at
  `pointer - size * 13.5/32`, so the crosshair center lands on the click point
  at every mouse size. Click dispatch and drag/scroll origin still use the
  unchanged logical pointer.
- Vertical-resize scroll cursor: symmetric icon, drawn at its tile center
  (`pointer - size/2`). It does not inherit the crosshair's asymmetric offset.
- All other cursors: unchanged top-left draw origin.

At screen edges the bitmap may be clipped, but the logical pointer and offset
math are not clamped or moved; movement wrapping still operates on the logical
pointer as before.

### Phone controls port (catfork.3)

The shipped phone APK, not the stale `phone-v1.03` tag, is the source for these
controls. They were read from the APK resources and decompiled classes.

| Control | Shipped phone v1.0.3 | This fork |
|---|---|---|
| Mouse Size | Portrait `dsbar_mouse_size`: `max=20`, default `1`; renders `(progress+1)*10` px, 10..210 px in 10 px steps. Phone landscape layout still used the TV `max=4` control. | `max=20`, default `1` in portrait **and** landscape; same 10..210 px phone formula. Existing preferences are remapped to keep their drawn size (see above). |
| Scroll Speed | `dsbar_mouse_scspeed`: `max=20`, default `4`; swipe is `scrollSpeed + 20` ms and momentum is `12 + stack`. | Unchanged engine semantics. |
| Mouse Icon | `Default` and `Light` only. | Ten choices (see carousel order above), previews, custom 32x32 art, live update, automatic scroll cursor. |
| Bordered Window | Checkbox `cb_border_window`, pref `MOUSE_BORDERED`; the engine clamps at screen edges instead of wrapping. | **Removed from the visible UI.** The service forces `PointerControl.isBordered = false`; the migration also clears a stale `true` preference. The engine's clamp branch is left untouched but unreachable. |
| Disable Activation | Portrait checkbox text `Disable Activation`, pref `DISABLE_BOSSKEY`; the phone's landscape XML still had the TV wording. | Phone label `Disable Activation`; same preference and behavior. |
| Override Activation Key | Checkbox plus a numeric `EditText` and `SAVE`; default `164`; writes the key code directly. | Enhanced mode selector, `CAPTURE KEY`, status line, validation, immediate engine update. |
| Match activation key by | Not present. | `Key code` / `Scan code` selector. |
| Focus chain | Mostly implicit; setup button points at the size seekbar. | `SETUP PERMISSIONS` -> size -> scroll -> mouse icon -> `Disable Activation` -> `Override Activation Key` -> match mode -> `CAPTURE KEY` -> `SAVE`. |

Design decisions:

- The size remap is intentionally one-shot and applies only when the
  `MOUSE_SIZE` key exists. A catfork.2 install that never wrote the key falls
  back to the phone default 1, i.e. 20 px; the slider can be raised.
- The removed control's `MOUSE_BORDERED` preference is not deleted: it is
  rewritten to `false` when found, so old code that still reads it also sees
  the safe value. No other preference is touched.
- The phone portrait layout's 20-position size range is used in landscape too.
  Keeping one range avoids a different cursor size after rotation.
- All changes are limited to the controls path. `MouseEmulationEngine` click,
  scroll, momentum, 30 s disappear timer, and `MouseEventService` key handling
  are not changed.

### Build and compatibility

- Gradle wrapper 8.9, Android Gradle Plugin 8.5.2, compileSdk 34, build-tools
  34.0.0, JDK 21. `minSdk` remains 24 and `targetSdk` remains 29 so the
  accessibility and overlay behavior for this phone is not changed.
- `namespace`/`buildConfig`/`exported` entries are set for modern AGP.
- The package name is unchanged (`io.github.virresh.matvt`).
- A Gradle `verifyCursorAssets` task checks all seven static PNGs are exactly
  32x32, have alpha, contain transparent and opaque pixels, and have no
  semi-transparent fringe.

## Build

Prerequisites: JDK 21 and the Android SDK (build-tools 34.0.0, platform 34).
`local.properties` is intentionally not tracked; point it at the local SDK:

```powershell
# from a fresh clone, at the repo root:
"ANDROID_SDK_ROOT"  # or: echo "sdk.dir=<path-to-sdk>" > local.properties
.\gradlew.bat --no-daemon testDebugUnitTest verifyCursorAssets assembleDebug lintDebug
```

Expected results (catfork.6: 50 tests):

- `KeyEventMatcherTest`: 5 tests, 0 failures;
- `CursorSizingTest`: 5 tests, 0 failures (phone grid, clamping, legacy remap);
- `PhoneControlsLayoutTest`: 5 tests, 0 failures (single-layout control
  ranges, label, linear focus chain, no bordered-window control, carousel
  one-stop, plus app name, wrapping/auto-size title, preview-only focus
  outline, role label, chevron cluster);
- `CursorPreviewRoleTest`: 5 tests, 0 failures (Normal/Scroll labels, static
  vs animated scroll mapping, first-key-down-only toggle, announcement);
- `CursorVisibilityControllerTest`: 7 tests, 0 failures (30 s from last
  activity, stale callback rejection, scroll invariant, mode exit, mouse-off,
  teardown, legacy early-hide reproduction);
- `CursorHotspotTest`: 6 tests, 0 failures (top-left regression, crosshair
  center at 10/20/210 px, scroll center, icon switching, edges, and
  draw-origin-vs-logical-pointer);
- `AnimatedCursorTimelineTest`: 10 tests, 0 failures (frame cycle, durations,
  wrap, guards, star stride);
- `CursorChoicesTest`: 4 tests, 0 failures (10-choice order, wrap cycling,
  pack mapping);
- `AccServiceIdMatchTest`: 3 tests, 0 failures (short + qualified id forms,
  evil-suffix rejection);
- `verifyCursorAssets`: `Verified 7 static + 4 binary-alpha animated + 137
  smooth-alpha animated cursor assets: 32x32, transparent background,
  expected hotspot geometry.` The task also checks the crosshair alpha
  bounds/13.5 center and scroll-icon bounds/16,16 center, so a future asset
  replacement cannot silently invalidate the hotspot math.
- `assembleDebug`: writes `app\build\outputs\apk\debug\app-debug.apk`
  (debug-signed, not a release);
- `lintDebug`: 0 errors; the warnings are the upstream hardcoded UI
  strings and similar legacy items.

## Install on the CAT S22

The debug APK installs over earlier fork builds with `adb install -r` without
clearing app data (same package name and same local debug certificate).

```powershell
adb -s <DEVICE_SERIAL> install -r app\build\outputs\apk\debug\app-debug.apk
```

### Permission setup (fresh install — order matters)

1. Grant **Display over other apps** (Special app access) for Customousable first.
2. Then enable the MATVT accessibility service in accessibility settings.
3. Return to the app; the readiness summary should report `Ready`.

Enabling the service before overlay access can leave the phone consuming keys
without a visible cursor; if that happens, disable MATVT in accessibility
settings (a physical mouse may be needed) and retry in the order above. On
low-RAM or freshly rebooted devices, wait for the 2 s readiness check to settle
before concluding setup is incomplete.

### Controls

- **Boss key:** default `KEYCODE_MUTE`; the existing override is preserved.
  Short press while mouse mode is on toggles scroll mode. Long press toggles
  mouse mode.
- **Info key:** toggles mouse mode on full-size remotes.
- **D-pad:** moves the cursor. Center clicks at the cursor in mouse mode;
  `ENTER` and `NUMPAD_ENTER` are accepted as center-click keys too, matching
  the shipped phone build.
- **Color keys:** scroll in the corresponding direction.
- **Settings:** `SETUP PERMISSIONS`, mouse size (0..20, 10 px per step), scroll
  speed, mouse icon, `Disable Activation`, override activation key, match mode,
  `CAPTURE KEY`, and `SAVE`. The TV `Bordered Window` control is intentionally
  absent; cursor movement wraps at the screen edges.

### Checks still requiring the physical phone

Automated `adb shell input keyevent` events (source 0) do not reach the
accessibility key filter, so they cannot prove hardware activation. The
following remain for on-device confirmation:

1. Enable mouse mode with the configured activation key (long press).
2. Move the cursor and tap the center key on a safe app; confirm one click, not
   a double action.
3. Enter scroll mode (short press the boss key) and scroll a long list; confirm
   the vertical-resize cursor appears, stays visible while scroll mode is
   active, and restores on exit.
4. Press `CAPTURE KEY`, press a hardware key, confirm both values, `SAVE`, and
   test that the new key activates the mouse.
5. Switch among all ten cursor choices; confirm each renders and survives a
   service restart.
6. Select `Crosshair` at several mouse sizes and click a safe target; confirm
   the crosshair's bar intersection is the click point rather than its top-left
   corner.
7. In scroll mode, wait more than 30 s without input; confirm the
   vertical-resize cursor stays visible. Toggle back to regular mouse mode and
   confirm it hides about 30 s after the last activity; turn mouse mode off and
   confirm it hides immediately.

For hardware-key diagnosis, the service logs every received key code, action
and scan code under one tag:

```powershell
adb -s <DEVICE_SERIAL> logcat -s MATVT_SERVICE
```

## Cursor artwork and licensing

The seven static PNGs were cropped from cursors-4u.com previews:

| Final file | Source preview page |
|---|---|
| `cursor_bmo.png` | <https://cursors-4u.com/cursor/adventure-time-bmo> |
| `cursor_crosshair.png` | <https://cursors-4u.com/cursor/minecraft-cursor-crosshair> |
| `cursor_pikachu.png` | <https://cursors-4u.com/cursor/pikachu-15> |
| `cursor_gastly.png` | <https://cursors-4u.com/cursor/ghost-trio-gastly> |
| `cursor_ivysaur.png` | <https://cursors-4u.com/cursor/ivysaur-2> |
| `cursor_gengar.png` | <https://cursors-4u.com/cursor/gengar-pokemon> |
| `cursor_scroll_vertical.png` | <https://www.cursors-4u.com/cursor/squishy-vertical-resize> |

The checked-in files are lossless 32x32 RGBA PNGs. The artwork occupied the
central 32x32 tile of each 96x96 preview; the surrounding area was fully
transparent, so no pixel of the artwork was resized, recolored or
background-removed. The replacement scroll cursor's source is a 96x96 preview
whose 10x32 artwork sits at x=43..52, y=32..63; its checked-in 32x32 crop
therefore has a transparent horizontal margin and the vertical resize artwork
is preserved pixel-for-pixel.

Hashes of the exact bundled files:

| Final asset | Size | SHA-256 |
|---|---|---|
| `cursor_bmo.png` | 32x32 | `9f328fc73a4bf288490d374ba9b9809552801abee134b7cd1768fe157c1041e6` |
| `cursor_crosshair.png` | 32x32 | `d8d8b8901a088ec9ff22ef47ea79b809b7d6f964449af00968b994a9e0c1d902` |
| `cursor_pikachu.png` | 32x32 | `fc2c41271b6395d6d2ed9c1d03ca1c29a8eb36c4409056763e658c0ff30691b3` |
| `cursor_gastly.png` | 32x32 | `f9cb2bd2001b56948d2ff7556761fa8aaca751d2e5a62e8b71b82ff7ed9bc6fa` |
| `cursor_ivysaur.png` | 32x32 | `634f58038189f00336d8cf149743224cc3f432da3059e352fbe90144da0ae0dc` |
| `cursor_gengar.png` | 32x32 | `dcea360a3461c9e23652a5296f67249541ead80463ce6c9900a892d719436a03` |
| `cursor_scroll_vertical.png` | 32x32 | `1e63212383bf6d99be586d978e36dbc443bdbca83e9198b3f29bb86335d1657f` |

Independent review found:

- the six selectable custom-art source pages do **not** establish a
  public-domain or open license (the pages are marked `License Unknown`);
- the Minecraft crosshair is marked `Personal Use Only`;
- the replacement scroll cursor's source page
  (`Squishy Move and Resize Cursor Set`) lists `CC0 (Public Domain)`.
  That page label was not independently verified and does not clear the other six assets;
- the site's terms are personal/noncommercial and do not provide a clear
  public-redistribution grant:
  <https://cursors-4u.com/terms>;
- the application code is GPLv3 (upstream license text is included at
  `LICENSE`), but GPLv3 does **not** cover this third-party fan art.

The repository owner has chosen to publish this build as-is **with** the
bundled artwork, redistribution rights unverified. Do not treat the art bundle
as public domain, cleared, or GPL-licensed. If you need fully cleared art,
replace the `drawable-nodpi/cursor_*` files and the animated frames with
assets whose rights you have confirmed (the `verifyCursorAssets` task and the
hotspot pins in `CursorHotspotTest` will validate replacements), or obtain
explicit permission from the rights holders.

## Animated cursors (catfork.5, offline-converted .ani packs)

Two animated cursor sets were supplied as Windows `.ani` files (originals kept
privately, never modified). Their SHA-256 pins are:

| Original | Bytes | SHA-256 |
|---|---|---|
| `kirby/cursor.ani` | 9176 | `153e3940da5bd7df403604e479b2e57dea3b5bc195e9e951ff26dcf57e1fdc22` |
| `kirby/scroll.ani` | 103124 | `5e7192473bf4b1184d79b0bde04bde6e5301846205339c4bbd9f2fb20b959f28` |
| `star/cursor.ani` | 860484 | `65e35066f93518ed893685b0127a7f9f6cc4631559a86a97e98761bd05a75238` |
| `star/scroll.ani` | 215184 | `35248bf23d723318aac0481d81d1fd542c703ff8bac4679493da10a192ae3388` |

No runtime ANI parser ships in the app (no new heavy dependency). A
one-shot offline converter decoded each embedded icon (BMP + AND mask
honored, original artwork pixels kept) to intrinsic 32x32 RGBA PNG frames in
`app/src/main/res/drawable-nodpi/`. The conversion parameters are recorded in
`docs/ani-conversion-manifest.json` in this repository.

### Format analysis and the ~8fps policy

All icons are 32x32. Timing units are jiffies (1/60 s); `seq` maps steps to
frame indices. Original frames/timings ship unchanged unless pathological
for an overlay cursor; the agreed cap is ~8fps (~125 ms steps):

| Pack / role | Frames x steps | Authored rate | Shipped | Hotspot (of 32px) |
|---|---|---|---|---|
| kirby normal | 4 frames, 6 steps `0,1,0,2,3,2` | 117/167 ms (~7.5fps), 802 ms cycle | unchanged | (0,0) top-left |
| kirby scroll | 24 frames, 24 steps | 200 ms (5fps), 4.8 s cycle | unchanged | (16,16) tile center |
| star normal | 200 frames, 200 steps | 66.7 ms (15fps), 13.3 s cycle | every 2nd frame, 100 steps x 133 ms, same 13.3 s wall clock | (3,2) |
| star scroll | 50 frames (49 unique), 50 steps | 33.3 ms (30fps), 1.7 s cycle | every 4th frame, 13 steps x 133 ms, same ~1.7 s wall clock | (15,15) |

Invented pixels: none. Subsampling keeps the authored wall-clock cycle and
only coarsens the step grid to the fps cap; durations were rounded from
jiffies (`round(j*1000/60)`) with a 100 ms floor. Hotspots come from the
`.ani` icon headers, including the off-center star hotspots.

### Runtime internals

- `helper/AnimatedCursorTimeline` (Android-free, unit-tested): step table of
  frame indices + durations, `frameAt(elapsedMs)` / `delayToNextStepMs()` with
  loop wrap. The view schedules the next step with the exact authored delay,
  so wakeups track the artwork instead of a fixed timer.
- `view/AnimatedCursorPacks`: internal registry hook mapping each mode
  (normal/scroll) to a frame list + timeline + hotspot fraction + scaling
  filter. The pack follows the persisted cursor choice (`Kirby`/`Star`, same
  `MOUSE_ICON` key, no new preferences or states); `ENABLED` stays as the
  kill-switch. The shipped default choice is the static `Default`, so on-screen
  behavior is unchanged until the user picks an animated cursor in the carousel.
- `MouseCursorView`: frames decode once per pack/role to intrinsic 32px
  bitmaps (max ~207 KB PNG / ~400 KB RAM for the 100-frame star set) and are
  shared across cursor sizes; drawing scales through a reused `RectF`/`Paint`,
  so `onDraw` never allocates or decodes. Only the cursor view invalidates
  per step, never the whole activity.
- The frame callback stops (no repost, no leak, no wakelock) when the cursor
  is hidden (`CursorVisibilityController` policy untouched: static 30 s
  idle-hide, scroll always visible), on mouse-off/service teardown
  (visibility `INVISIBLE` + `removeCallbacks` in detach), and on screen-off
  (runtime `ACTION_SCREEN_OFF` receiver; `ACTION_SCREEN_ON` re-phases the
  loop to now so it resumes sanely). Detach clears the cache; GC frees the
  small bitmaps without an explicit recycle race.
- Hotspot fractions: kirby normal 0 (top-left, like other static art), kirby
  scroll 0.5 (tile center, same as the static scroll icon), star normal
  (3/32, 2/32), star scroll (15/32, 15/32). The logical pointer is unchanged;
  only the draw origin moves, so click/gesture coordinates and DPAD focus
  behavior are unaffected.

### Build verification of both genuine classes

`verifyCursorAssets` validates the 7 static PNGs exactly as before (binary
alpha, geometry pins) plus both animated classes: the 4 kirby normal frames
under the same binary-alpha contract (no geometry pin, frame bounds vary),
and the 137 smooth-alpha frames (32x32, alpha channel, transparent
background + visible pixels required, semi-transparent edge pixels accepted
as genuine artwork). Frame counts (4/24/100/13) pin the conversion contract.

### Source provenance, test limits, asset license

- Provenance: user-supplied `.ani` files only; no download URLs or author
  pages were provided for these two sets, so no source links can be listed.
  The `.ani` SHA-256 pins above and `docs/ani-conversion-manifest.json`
  record the conversion.
- License: **unverified**. No license statement came with the `.ani` files;
  treat both animated sets exactly like the six unverified static assets
  above — published as-is with rights unverified, **not cleared for
  redistribution**. The CC0 note above covers only the static scroll PNG, not these.
- Test limits: frame scheduling/visibility/cancellation/hotspot/scale math
  is covered by host unit tests (50 total) and the Gradle asset checks.
  On-device verification covers real frame changes via screenshot sequences
  plus pause/resume across hide, scroll-mode switch, size change and
  screen-off. No battery benchmark is claimed: frame frequency and allocation
  behavior are reported, not battery estimates. Physical CAT S22 animation
  rendering still needs the owner's eyes.

## Minimal settings UI (catfork.5, Option A list)

The red TV-era settings screen is replaced by a single black-and-white
scrolling list (one `activity_gui.xml` serves portrait and landscape, so the
two orientations cannot drift). Flat rows on black, gray section labels,
sentence-case labels, hairline outlines only on focus/press, one white
primary button (Save, black text) and ghost buttons elsewhere. No new
animation settings or states; the two animated packs are just two more cursor
choices reusing the existing `MOUSE_ICON` persistence.

### Preview polish and rename (catfork.6)

- Visible app name is exactly `Customousable` (launcher/application label via
  `@string/app_name`, header title). Package, service component, preference
  keys and all input behavior are unchanged, so upgrades keep data; no Java
  package names were renamed. The header wraps (max 2 lines) with AppCompat
  auto-size 20sp down to 12sp, unclipped at font scale 1.3 on the small
  emulator panel.
- The cursor row stays one focus stop, but the white focus outline now draws
  only around the preview window (fed the row's focused state through chained
  `duplicateParentState`; the row itself is flat and the framework default
  focus fill is off, so focus never shifts the layout). The chevrons are
  bigger (36sp, 56dp touch targets) and pulled into a centered cluster with
  the preview.
- Under the cursor name sits a smaller gray `Normal`/`Scroll` role label. DPAD
  CENTER/ENTER/NUMPAD_ENTER (or a tap on the row) toggles the preview role
  view-only: static choices preview the generic scroll asset, Kirby/Star
  preview their own scroll timelines (decoded once per pack/role, then cached;
  worker-thread decode, reused rect/paint, token-cancelled binds). Only the
  first key-down toggles (repeats and key-up are consumed, so no double
  toggle from held CENTER or the framework click); cycling choices retains
  the role and still persists `MOUSE_ICON`; nothing writes a preview-state
  preference and the emulation engine is untouched. While key capture is
  armed the toggle is ignored so the captured key always wins. The role
  survives rotation via `savedInstanceState` only.
- The bundled custom cursor art ships with the app under the licensing caveat
  above. Physical rotation/TalkBack walkthrough is still owner-verified, not
  emulator-proven.

### Structure and focus order (all D-pad reachable, linear, no wrap)

Title + readiness summary (`Ready`, or `Setup needed: …` with a Set up
action only while something is missing) -> Cursor carousel -> Size (0..20,
`20 px`-style numeric readout) -> Scroll speed (numeric readout) ->
Activation: Disable activation checkbox -> Override activation key checkbox ->
conditional Match-by radios (Key code / Scan code) -> status lines (saved
mode/value, staged key + scan codes, `Tap Save…` hint when the mode differs)
-> numeric field (hint `(Default: 164)`) + Capture key -> Save (white
primary). Boundaries hold focus (platform default); headers are not focus
stops; the override block is GONE (not focusable) while unchecked.

### Cursor carousel (one focus stop)

Prominent centered preview on a subtle `#141414` patch (dark art stays
visible on black), name centered under it, subtle chevrons. The whole row is
the single focus stop: DPAD LEFT/RIGHT cycles all ten choices
(Default/Light/BMO/Crosshair/Pikachu/Gastly/Ivysaur/Gengar/**Kirby**/**Star**),
wrapping like the old spinner, and live-applies with the exact old
persistence (same key/values/defaults). UP/DOWN leaves the row. Chevrons are
touch-clickable but never D-pad stops. Static pixel-art previews draw at an
integer 2x without filtering; the two large smooth pointers scale filtered.
Preview canvas size is fixed so choices never shift the layout. The preview
animates only for animated choices, using the same
`AnimatedCursorTimeline` + frame tables as the overlay; frames decode once on
a worker thread and playback stops on pause/hide/detach/off-screen, with no
per-frame allocation or duplicate decoders. Focus starts on the selector when
no setup action is showing and focus is restored after save/capture/rotation.

### Capture and activation preservation

Capture semantics unchanged: every key DOWN (including Back and D-pad keys)
captures, key-up is swallowed, SAVE persists both codes + mode, and the
refresh-engine path is untouched. Two narrow additions: a 10 s auto-disarm
that discards nothing (announced in the status line), because a D-pad-only
user could otherwise never leave an armed capture; and UP/DOWN escaping the
numeric field (LEFT/RIGHT stay with the text cursor, stock behavior).

### Narrow accessibility-status fix

`Helper.isAccServiceInstalled` now also accepts the fully qualified service
id (`pkg/pkg.Service`) that Android 13 reports — both the short and qualified
forms are unit-tested in `AccServiceIdMatchTest`. The settings summary flips
between `Ready` and `Setup needed: …` on the existing 2 s check; when the
setup button vanishes under a focused D-pad, focus hands to the carousel
instead of stranding on a gone view.

## Known limitations

- Physical CAT S22 hardware click/scroll/capture must be tested by the user; ADB
  key injection cannot exercise the accessibility key filter. The 10 px
  mapping and preference persistence are unit-covered, but confirm the
  on-screen result on hardware.
- The bordered-window control is gone but `PointerControl` still contains its
  edge-clamp branch. Nothing can set `PointerControl.isBordered` to true: the
  service forces it false and the preference is cleared. The branch remains
  only to avoid touching the input engine.
- The crosshair and scroll cursors are drawn centered on the logical pointer, so
  their outer edges can be clipped at screen edges. The click/gesture coordinate
  is not shifted; only the bitmap may clip.
- Enabling mouse mode shows the cursor without starting an idle countdown;
  matching the shipped build, the 30 s countdown starts with the first
  movement/click/scroll activity. Leaving scroll mode is treated as activity and
  starts a fresh countdown.
- The vertical-resize scroll artwork is only 10 px wide inside its 32x32 tile, so
  it renders as a narrow icon, especially at small mouse-size steps. This is the
  supplied artwork, not a scaling crop error.
- `targetSdk` remains 29 for the phone's accessibility behavior; this is not a
  Play Store modernization.
- Debug APKs are not release-signed.
- The unused upstream TV-era node helpers were removed from the final engine;
  only the shipped phone gesture click path remains. Click keys are
  `DPAD_CENTER`, `ENTER` and `NUMPAD_ENTER`; a phone keypad may report its
  center button as one of the latter two.

## Rollback guidance

Downgrading to a lower versionCode without clearing data requires
`adb install -r -d`. Do not uninstall the package unless data loss is
explicitly accepted. Earlier v1.0.4-based experiments outside this branch are
unaffected by this fork.
