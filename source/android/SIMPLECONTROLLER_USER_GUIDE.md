# SimpleController User Guide

> **Guide scope:** Development branch `dev`; historical additions are dated below
>
> **Applies to:** the supplied development APK and Android snapshot `1ea6ffa`, including Macro Mode/U and selected USB/Wi-Fi reconnect
>
> **Platform:** Android 7.0 or newer and Windows 10/11

## What SimpleController is

Because of my disability, SMA, I have not been able to play games with a normal controller for quite a while. I built SimpleController to solve that problem: it turns an Android phone into a completely customizable controller for PC games.

The basic path looks like this:

**Android phone → local Wi-Fi or USB tethering → Windows receiver → keyboard, mouse, or virtual Xbox controller input**

I designed the app around what I can operate with one finger, and I have personally used it for hundreds of hours. You can fill a layout with buttons, sticks, touchpads, and accessibility-focused controls, then decide exactly what each one does and where it sits on the screen.

SimpleController is free and open source. It is still an evolving personal project rather than a polished store product, but it is already genuinely useful. My favorite parts are the features that turn one movement into several context-sensitive actions—especially Stick+, which is what lets me run, jump, and handle many platforming games with one finger.

## Who it may help

SimpleController may be useful if you:

- cannot comfortably use a standard gamepad;
- primarily use one finger or have limited reach, strength, or movement;
- want large controls positioned around your own range of motion;
- need actions to stay held without keeping your finger down;
- want one control to perform several keyboard, mouse, or Xbox actions;
- want to use a phone as an extra controller for a PC game.

Everyone's access needs are different. The app is meant to be rearranged and experimented with until the controls fit the person—not the other way around.

## Important release note before downloading

This detailed guide covers the development version. The [`main` branch](https://github.com/Colonelwheel/Simplecontroller/tree/main) contains the public release; see [branch compatibility](../../BRANCHES.md) for the remaining feature and profile-format differences. All Android source paths in this guide are relative to this `source/android` project.

For this version, the matching files are:

- Android app: [`SimpleController.apk`](../../SimpleController.apk)
- Windows receiver: [Simple Controller Receiver.exe](<../../Simple Controller Receiver.exe>)
- Virtual-controller driver: [`ViGEmBus_1.22.0_x64_x86_arm64.exe`](../../ViGEmBus_1.22.0_x64_x86_arm64.exe)

Use the matching APK and receiver pair linked from [the development README](../../README.md). Mixing an older receiver with a newer app can make commands appear broken even when the layout is correct.

The current APK is a development build, and the Windows receiver is not digitally signed, so Android, Windows, or SmartScreen may display an unfamiliar-app warning. Public source code makes the project independently reviewable, but it is not a blanket guarantee of safety. Download it only from the official repository.

> **Protect your profiles:** If Android reports an update or signature problem, do not immediately uninstall the older app. Uninstalling removes profiles stored only inside it. First use **Export all profiles** and wait for the verified-export message. You can then import that backup after installing the differently signed release APK.

## Quick start

1. Install ViGEmBus on the Windows PC. This creates the virtual Xbox controller that games can recognize. Restart Windows if its installer asks you to.
2. Install the matching SimpleController APK on the Android phone or tablet.
3. Run the matching Simple Controller Receiver on the PC. Keep its window open while using the app.
4. The receiver displays its IP address and port. The current receiver uses port **42734**.
5. Put the phone and PC on the same trusted home network. In SimpleController, tap **Connect**, leave **Use ConsoleBridge (CBv0)** unchecked, enter the displayed IP address and `42734`, choose Player 1, and connect.
6. Test one simple button such as `X360A` before building a full layout.

The packaged receiver is standalone, so ordinary users do not need to install Python separately.

The app may display **Connected** as soon as it starts sending UDP packets; that label is not a confirmed handshake. The real test is whether the receiver shows activity and the input works in a game, a controller tester, or Notepad for keyboard keys.

### USB tethering instead of Wi-Fi

USB tethering can give you a direct phone-to-PC network when normal Wi-Fi is inconvenient:

1. Connect the phone to the PC with USB.
2. Start the current Simple Controller Receiver.
3. In the app, tap **Connect**, then **USB Tether Mode**.
4. Enable Android's USB tethering when its settings screen opens.
5. Return to SimpleController and allow up to about 12 seconds for discovery.

USB discovery does not overwrite the Wi-Fi address you saved. With Auto Reconnect enabled, reopening restores the last selected connection method. USB Tether Mode rediscovers the receiver; normal Connect switches back to the saved Wi-Fi address. A failed USB search does not silently switch to Wi-Fi. When no method has been saved, an observed active USB network selects USB on the first reconnect. This path is implemented and packaged, but it still needs broader real-device testing, so keep Wi-Fi available as a fallback.

### Network safety

The receiver accepts controller commands over the local network without a password. Use it only on a trusted private network or direct USB-tether network.

- Allow the receiver through Windows Firewall for **Private** networks when prompted.
- Do not disable the firewall.
- Do not forward UDP port `42734` through your router.
- If Windows classifies USB tethering as Public, use a narrowly scoped rule for this receiver/port rather than allowing broad Public-network access.

## Creating and editing a layout

A saved **profile** is the complete controller setup. Older versions called these saved profiles
**layouts**, so the Save/Load screens and filenames may still use that word.

1. Tap **Edit** in the upper-right corner. It changes to **Done**.
2. If you want to begin from an empty page, tap **Load**, then **New Layout**.
3. Tap **+** at the bottom of the screen.
4. Choose a control: Button, Stick, Response Curve Stick, Radial Response Curve Stick, TouchPad, Touch Aim, Re-center Button, or a preset layout.
5. A new control opens its properties automatically. To edit an existing control, long-press it while Edit mode is active.
6. Drag a control to move it. Use its width and height settings to resize it.
7. Set its label, payload, colors, and behavior.
8. Tap **Save** to name or update the layout, then **Done** to return to play mode.

A saved profile changes only when you tap **Save**. The Save box starts with the open profile's
name: tap **Save** to save over it, or type a new name to save your changes as a new profile and
leave the original as it was last saved. The app asks before replacing a different saved profile.
Until you save, changes are kept in a separate unsaved copy: leaving the app or Android closing it
doesn't lose them or change the saved profile, and they come back when the app reopens.

Tap **Load** to switch layouts. With unsaved changes, Load, **New Layout** and **Import and load**
first ask **Save**, **Discard** (keep the profile as last saved) or **Cancel**. Long-press a saved
layout to rename, duplicate, export, or delete it; these use its saved version, never unsaved changes.

### Portrait and Landscape without rotating the phone

Edit Mode has two large, single-tap orientation controls. They disappear completely after you tap
**Done**, so they cannot be triggered accidentally while playing.

- **Edit in Landscape** or **Edit in Portrait** changes the editor immediately without using the
  phone's rotation sensor or requiring you to move the phone.
- **Play lock: Portrait** or **Play lock: Landscape** shows the saved Play Mode choice. Tap it once
  to switch the saved choice.
- Tapping **Done** forces the saved Play Mode orientation. The same lock is applied when the app
  starts, and physically rotating the phone does not change Play Mode.

Each page keeps separate Portrait and Landscape positions and sizes. The first time an older profile
opens in Landscape, SimpleController makes a fitted copy and clamps every control inside the screen.
Later edits in one orientation do not move controls in the other orientation. An orientation change
also releases active output and cancels calibration or armed delayed actions before the canvas moves.

## Controller Pages inside a profile

One saved profile can now contain several complete controller pages, such as **Base**,
**Alternate**, **Driving**, or **Menus**. A page is not a small overlay: it owns a complete list of
Buttons, Sticks, Touchpads, TouchAim surfaces, positions, colors, payloads, and advanced settings.

To create and edit Page 2:

1. Tap **Edit**.
2. Tap **Editing page: Base ▾**.
3. Choose **Duplicate current page** for the safest start, name it, and edit the duplicate.
4. Or choose **Add blank page** or **Import saved profile as page**. The app offers to copy your
   existing page-navigation Buttons at their current positions; this option starts enabled.
5. Long-press controls on Page 2 and edit them normally. Changes affect only Page 2.
6. Use the same page manager to rename a page or set it as Home. Page names are unique regardless
   of capitalization or extra spaces.
7. Tap **Save** to save every page in the profile, then tap **Done**.

Duplicate and import create independent deep copies. Later edits to Base do not change Alternate,
and editing an imported page does not change or depend on its source profile.

### Page-switch Buttons

Edit an ordinary Button and use **Local page action** instead of typing a page command manually:

- **Go to page** switches directly to the selected page. Choosing the active page does nothing.
- **Toggle page** switches to its target; when pressed on that target page, it returns to the page
  most recently left. This lets a copied Toggle Button move from Base to Alternate and back.
- **Return to previous page** returns to the most recently left valid page, or Home if none exists.
- **Go to Home page** switches to the profile's designated Home page.

Target Buttons store the page's stable ID while showing its current name. Renaming a page therefore
does not break its Buttons. If a target was deleted, the Button is visibly marked **Missing page**
and safely does nothing. Deleting a page reports how many controls reference it. You cannot delete
the only page or delete Home until another page becomes Home.

Page actions run only inside Android; they are never sent to the Windows receiver or Pico. They
activate once per intentional press and cannot use Hold Toggle, Turbo, Auto-Tap, Button Aim, Button+, directional button inputs, or
delayed/on-release behavior.

### Safety and startup behavior

Before a successful Play Mode page change, SimpleController releases held/latched buttons and
triggers, centers sticks, releases keyboard and mouse holds, cancels Turbo/Auto-Tap/delayed work,
and stops Button Aim, TouchAim, Swipe ownership, and one-shot Alternate state. The network
connection, selected player, and transport settings remain active. The new page name appears
briefly after the switch.

Loading or reopening a profile starts on its Home page, normally Base. The temporary active and
previous page are not saved. Release All clears every active output while keeping the current page.
Edit Mode, deliberate disconnect, and leaving the app return the runtime session to Home. Existing
one-page profiles load automatically as a Base page with every existing control and setting
preserved; using the normal save path writes the new multipage format.

The app warns before Play Mode if a non-Home page has no usable Return, Home, or Toggle action.
Edit remains an emergency route, but it is not intended to replace a reachable page-navigation
Button. A possible future `PAGE_ONCE` action may return after one completed action; it is not part
of this version.

## Exporting and importing complete profiles

External profile files are designed to survive uninstalling a sideloaded/debug APK and moving to a
separately signed release APK, including a future release targeting Android API 36.

To export one controller profile:

1. Tap **Edit**, then **Load**.
2. Long-press the saved profile and choose **Export to file**.
3. Choose Downloads, Google Drive, OneDrive, or another location in Android's file picker.
4. Wait for **Export verified**. SimpleController writes the file, reopens it, and confirms that the
   saved profile matches before reporting success.

To import:

1. Tap **Edit**, then **Load**, then **Import profile file**.
2. Select a `.simplecontroller-profile.json` file.
3. Accept the unique suggested profile name or edit it, then tap **Import and load**.

The import contains the complete profile: every page, Home-page choice, control, applied control
setting, and page-navigation target. Existing profiles are never overwritten automatically. Older
single-page layout JSON files can also be selected and are imported as one Base page.

To export all profile data at once:

1. Tap **Edit**, then **Load**, then **Export all profiles**.
2. Choose a user-owned location and wait for **All-profile export verified**.
3. In the new installation, use **Import profile file**, select the
   `.simplecontroller-profiles-backup.json` file, review the counts, and tap **Import all**.

The all-profile backup includes every saved controller profile and page, TouchAim calibration and
manual profiles, Button Aim profiles, and Directional/WASD or Stick+ profiles. Existing profiles
are retained and imported copies receive unique names. The currently loaded profile stays in place.
Network/player/transport/theme and other non-profile settings are intentionally not included.

## What a payload is

A **payload** is the instruction a control sends. It answers the question, “What should happen when I touch this?”

For example:

- `W` presses the W key.
- `X360A` presses the Xbox A button.
- `MOUSE_RIGHT_DOWN` presses and holds the right mouse button until you lift your finger.
- `RT:0.5` pulls the right trigger halfway.
- `LS:R50` pushes the left stick 50% to the right.

Use uppercase for special commands. It is easier to read and avoids inconsistent case handling.

### Multiple actions on one Button

Separate actions with commas and no spaces:

```text
X360RB,X360A
SHIFT,W
LS:R50,X360RB,X360A
LT:1.0,RT:1.0
```

These are intended as near-simultaneous combinations. They are sent as separate network commands, so do not depend on perfect atomic timing or a guaranteed order.

### Timed combinations

Use per-command D and U to schedule presses on Android. D is the time from
activation to that command's press; U is how long that press stays down.
`X360A(U100),X360B(D400)(U100)` presses A for 100 ms, then B at 400 ms for 100 ms.
Delays run in parallel; a comma does not add a wait or release another command.
Enable Macro Mode on an ordinary Button to complete the timeline from one tap.

### Legacy WAIT commands are experimental

The receiver recognizes the form `WAIT_150`, where the number is milliseconds, but the Android app currently separates and sends each command independently. A payload such as `X360A,WAIT_150,X360B` is therefore not guaranteed to arrive or execute in that order.

Use D/U for timed payloads. Do not use `WAIT:150`, `DELAY:150`, or `DELAY_150`; those spellings are unsupported.

## Ordinary Buttons

Add a **Button**, give it a visible name, and put the action in **Payload**. In the normal mode, the action begins when your finger goes down and releases when your finger lifts.

You normally type `X360A`, `W`, or `MOUSE_LEFT_DOWN`. Do not add internal endings such as `_HOLD` or `_RELEASE`; the app handles those for you.

### Hold Toggle

Hold Toggle lets an action stay active after you remove your finger.

1. Edit a Button and enable **Hold Toggle**.
2. Set the hold time in milliseconds. The default is 500 ms.
3. In play mode, hold the Button until the phone vibrates.
4. Lift your finger. The action remains held.
5. Tap the Button again to release it.

A short tap that ends before the threshold does nothing. A very low threshold such as 50 ms makes latching quick, but it also makes accidental activation easier. Start around 300–500 ms and lower it only if that feels unnecessarily slow.

This per-Button option is the dependable way to create a latch. The separate global **Hold** switch should be treated as experimental until it has had more real-device testing.

### Macro Mode

Enable **Macro Mode** in a Button's Behavior settings to tap once and let its
payload finish after lifting. `CTRL,ALT,TAB` presses all three together for
90 ms, then releases them. Choose another duration with
`CTRL(U200),ALT(U200),TAB(U200)`.

`X360A(U100),X360A(D500)(U100),X360B(D800)(U100)` presses A during 0–100 ms,
A again during 500–600 ms, then B during 800–900 ms. Matching D values let
different buttons press together. Extra taps during a run are ignored.

Macro Mode runs once and ignores global Hold and Turbo. It is separate from
Hold Toggle, Auto-Tap, Button Aim, Button+ and directional button inputs; R repeat
commands are excluded. Release All, cancellation and normal app cleanup stop it.
With Macro Mode off, source release still cancels pending delayed commands.
See [the porting contract](MACRO_MODE_AND_PAYLOAD_PORTING.md) for all timing rules.

## Trigger pressure and Pulse payloads

Analog trigger values run from `0.0` to `1.0`:

```text
LT:0.0   left trigger released
LT:0.5   left trigger halfway
LT:1.0   left trigger fully pressed

RT:0.0   right trigger released
RT:0.5   right trigger halfway
RT:1.0   right trigger fully pressed
```

Use `LT:` and `RT:` exactly. `X360LT:` and `X360RT:` are not valid in the current app-to-receiver path.

### What Pulse does

A Pulse payload presses an analog trigger for a specific amount of time and then releases it automatically:

```text
RT:1.0P0.3
```

That breaks down as:

- `RT` — use the right trigger;
- `1.0` — press it fully;
- `P` — use Pulse behavior;
- `0.3` — pulse time in seconds.

On an ordinary Button without Hold Toggle, `RT:1.0P0.3` presses the right trigger fully for 0.3 seconds, then automatically sends `RT:0.0`.

### Repeating Pulse with Hold Toggle

Pulse becomes a repeating trigger when it is combined with **Hold Toggle**. In this mode, the number after `P` is the entire cycle, divided evenly between pressed and released.

For example, a latched:

```text
RT:1.0P0.6
```

repeats approximately like this:

```text
300 ms pressed → 300 ms released → repeat
```

A smaller number pulses faster; a larger number pulses slower. Tap the latched Button again to stop it. A dedicated `RELEASE_ALL` Button will stop it too.

For the current version, the safest Pulse payloads use full pressure and sit alone on their Button:

```text
RT:1.0P0.3
LT:1.0P0.5
```

Important Pulse limits:

- Do not combine Pulse with global Turbo or Toggle Auto-Tap. Each has its own timer, and the timers can conflict.
- Do not use Pulse inside Touch Aim stage payloads; those stages do not interpret the `P` suffix as Pulse.
- Partial-pressure pulses such as `RT:0.5P0.3` can be cut short when your finger lifts. Use `1.0` for dependable release handling in this build.
- Keep Pulse by itself. Mixing it with another held action can make that other action remain owned longer than intended.
- A delayed Button Aim or Auto-Tap interval can end a long Pulse before the Pulse timer finishes.

## Repeating and holding actions

These features sound similar, but they solve different problems.

| Feature | How it starts | How it stops | Best use |
|---|---|---|---|
| **Hold Toggle** | Hold until the threshold and vibration | Tap again | Keep sprint, aim, a direction, or another steady input held |
| **Global Turbo** | Turn Turbo on, then keep a Button physically touched | Lift your finger | Repeat ordinary buttons only while touching them |
| **Toggle Auto-Tap** | Tap a configured Button once | Tap it again | Start a persistent, evenly timed repeater without keeping your finger down |
| **Per-command R** | Activate a held payload such as `RT:1.0(R100)` | Release its source or unlatch | Repeat one command at its own interval across Buttons, stick commands, and TouchAim |

### Per-command R modifier

`RT:1.0(R100)` fully presses RT for 50 ms, releases for 50 ms, and repeats every
100 ms while its action remains held. It works without global Turbo and keeps its
own interval when global Turbo is on. Use Hold mappings for TouchAim or ring
actions; lower-stage Hold carryover preserves the repeat timer across stages.

For steady aim with repeated firing, use
`LT:1.0(I)(HRD200),RT:1.0(I)(R100)`. Release stops firing and keeps LT held for an
extra 200 ms. With Hold Toggle, repetition continues until you unlatch.
R and SOR cannot be put on the same command. See
[payload modifiers](PAYLOAD_MODIFIERS_AND_STAGE_TUNING.md) for pulse duration,
finite-action boundaries, and combining R with HRD.

### Per-command Delay and Hold Release Delay

`LT:1.0,RT:1.0(D100)` presses LT immediately and RT 100 ms later. Delays belong
to each individual command: `LT:1.0(D100),RT:1.0(D100)` presses both at 100 ms.
Each timer starts with the action source, so the delays run in parallel.

`LT:1.0(D100)(HRD200)` waits 100 ms before pressing LT, then keeps an active LT
held for 200 ms after release. Releasing before the initial delay ends cancels
the pending press. With Hold Toggle, unlatching ends the source.

In TouchAim, a held Medium payload carried through High stays active. Returning
below Medium starts its HRD timer, as does lifting directly from Medium or High.
Lifting during an already-running tail leaves that deadline unchanged. Returning
to the eligible stage before the held output expires resumes it without a gap
or another D delay. Hard cancellation and Release All still release immediately.

### Global Turbo

The Turbo value is the interval between repeats, in milliseconds. The current default is 16 ms, and the allowed range is 10–1000 ms. It affects ordinary Buttons globally while Turbo is switched on.

Turbo is best for straightforward Xbox or keyboard actions. Avoid using it with Pulse, analog trigger holds, mouse-down commands, Camera Follow, Scroll Mode, or Release All.

### Toggle Auto-Tap

Toggle Auto-Tap belongs to one Button instead of affecting the whole layout:

1. Edit a Button.
2. Enable **Toggle Auto-Tap**.
3. Choose the interval in milliseconds. The minimum is 16 ms.
4. In play mode, tap once to start and tap again to stop.

Each repeated press lasts for half the interval, up to 50 ms:

- 100 ms interval: about 50 ms down and 50 ms up;
- 40 ms interval: about 20 ms down and 20 ms up;
- 16 ms interval: about 8 ms down and 8 ms up.

Auto-Tap supports Xbox buttons, keyboard keys, mouse buttons, triggers, fixed-direction stick macros, and combinations. It cannot be combined with Hold Toggle, Button Aim, Button+, or directional button inputs. It deliberately refuses `RELEASE_ALL`, `CAMERA_FOLLOW`, and `SCROLL_MODE_TOGGLE`.

Auto-Tap also stops automatically when you use Release All, enter Edit mode, remove or reconfigure the control, switch layouts, disconnect, or leave the app.

## Sticks

This is the part of SimpleController I am proudest of, because its extra modes make many actions possible for me with one finger.

### Basic analog Stick

Add a **Stick**. Leave its payload as `STICK` for the left stick, or use `STICK_R` for the right stick.

- **Auto-center on:** the stick returns to neutral when your finger lifts.
- **Auto-center off:** the stick stays where you left it. In a game, that can let a character keep walking without continuous pressure.

Add a **Re-center Button** when Auto-center is off. Touching it immediately returns non-auto-centering sticks to neutral.

### Directional/WASD mode

Directional mode lets regions of the Stick send commands such as `W`, `A`, `S`, and `D`, which is useful for games without controller support. You can configure the command assigned to each direction and its thresholds.

The current mode may still send analog coordinates alongside the directional commands. Test it in the intended game rather than assuming it is a strictly keyboard-only stick.

### Stick+

Stick+ keeps the normal analog stick movement and adds actions depending on the direction and how far you push. This is what lets me place walking, sprinting, and jumping on one continuous movement.

One practical forward-direction setup is:

- 0% to about 49%: normal analog movement;
- about 50% to 95%: send `X360LS` to sprint;
- above 95%: send `X360A` to jump.

The exact thresholds and payloads are yours to choose. You could use the same idea for crouching, dodging, attacks, modifiers, camera actions, or keyboard commands in different directions.

**Use extended Boost thresholds** appears beside the existing Regular and Super Boost thresholds.
With it off, existing sticks behave as before. With it on, choose either:

- **Replace Regular and Super thresholds:** set independent Up, Down, Left, and Right distances for both stages.
- **Add an Outer Boost stage:** keep the shared Regular and Super thresholds, then set four independent Outer distances and commands. A blank Outer command keeps that direction's Super Boost command.

Distances are measured from the stick's center. `1.00` is its edge on that axis; a value above `1.00` requires moving the finger outside the stick. Analog output remains capped at full tilt. The enabled modes compare physical distance on all three stick types, independently of analog sensitivity and response curves. Turn Swipe off when using distances beyond the stick edge, and leave room on screen for the intended travel. A threshold set beyond the reachable screen area cannot activate.

After first enabling Directional mode or Stick+, you may need to press **OK/Save**, then long-press the Stick again in Edit mode before every nested setting becomes visible.

### Stick directional profiles

Directional/WASD and Stick+ use the same Up, Down, Left, Right, Regular Boost, and Super Boost
command fields. Use **Save changes as new stick profile** to save all 12 commands, both thresholds,
the optional extended Boost settings and Outer commands,
and whether the profile was created in Directional/WASD or Stick+ mode.

When loading a profile, choose **Apply commands only** to copy the commands and thresholds while
keeping the target stick's current mode. Choose **Apply and switch** to copy them and select the
profile's saved WASD or Stick+ mode. Both choices preserve the target stick's position, size, LS/RS
payload, sensitivity, auto-center setting, and normal/Response Curve/Radial Response Curve stick type.
Profiles work between all three stick types and can be renamed or deleted.

### Response Curve Stick

A Response Curve Stick changes how quickly analog output grows as your finger moves away from the center:

- around `0.5`: finer control near the center;
- `1.0`: linear response;
- around `2.0`: stronger center response;
- `0`: curve processing disabled.

The full outer travel still reaches 100%. This can make aiming or steering less twitchy without sacrificing full movement.

### Radial Response Curve Stick

Add **Radial Response Curve Stick** to curve the distance from center while keeping the direction
of diagonal movement. Its **Curve sensitivity** uses the same values as Response Curve Stick:
`1.0` is linear within the circular stick range, lower values soften movement near center, and
higher values strengthen it. The existing Response Curve Stick still curves X and Y separately.
The radial stick caps output to a circle, so diagonal travel can reach full output before a corner
of the rectangular control. It supports the same left/right stick payload, Auto-center, Swipe,
Directional mode, Stick+, and stick directional profiles as the existing stick types.

### Fixed-direction Stick macros on Buttons

A normal Button can also hold a stick in one direction:

```text
LS:R50
LS:UR100
RS:L75
RS:BR100
```

The format is `LS:<direction><percentage>` or `RS:<direction><percentage>`. The percentage is optional and defaults to 100.

Valid directions are `R`, `L`, `U`, `D`, `UR`, `UL`, `BR`, and `BL`. Full words such as `RIGHT` also work for the four straight directions.

The stick centers when the Button is released. Avoid holding two Button macros for the same stick at once, because releasing either Button centers that stick even if the other is still touched.

Do not type raw coordinates such as `STICK_L:0.0,-1.0` into a Button. The comma is treated as a payload separator.

## Touchpad

Add a **TouchPad** for relative mouse movement and choose its sensitivity.

The three click behaviors are:

1. **Hold left while finger is down** — touching the pad holds left click; lifting releases it.
2. **Toggle left click mode** — a tap toggles click-lock on or off. The lock begins after a short delay.
3. **Double-tap click-lock** — a clean single tap behaves like a normal click. To lock, tap and then quickly touch again and hold for about 0.4 seconds. Tap again to unlock.

Only one click behavior should be active at a time.

For a dedicated right-click Button, use:

```text
MOUSE_RIGHT_DOWN
```

The app sends the matching release when your finger lifts. Do not put both `_DOWN` and `_UP` in the same ordinary Button payload.

For scrolling, create a dedicated Button with exactly:

```text
SCROLL_MODE_TOGGLE
```

Tap it once to make all Touchpads scroll vertically. Tap it again to return to pointer movement. Do not combine this toggle with other payloads, Hold, Turbo, or Auto-Tap.

## Directional button inputs

Edit a Button and check **Add inputs as finger moves**. The ordinary **Payload** is the optional
base input; leave it blank if touching should only start the directional gesture. Set separate
Stage 1 and Stage 2 distances and
added payloads for Up, Left, Right, and Down. The distances are screen pixels from the first
finger contact, so they can extend beyond the Button. A blank added payload makes that stage
do nothing.

Moving outward holds Stage 1, then adds Stage 2. Moving back releases Stage 2 first, then
Stage 1. Changing direction releases the previous direction's additions and activates the new
direction's stages. Only the strongest direction is selected, so a diagonal move does not
activate two directions. Lifting or canceling releases all directional additions and the
standalone base payload. The Button retains the same finger outside its visible bounds; global
Swipe cannot transfer this gesture to another control.

The same payload can be assigned to the base and any number of directional stages. Crossing a
stage with an output that is already held briefly releases and presses it again, so repeated
`X360Y` assignments produce new button presses. The output stays held by whichever stages remain
active and releases when its final owner ends. Each repeated press has a short 35 ms release gap.

This option can run with Button Aim. In that combination, Button Aim keeps its configured
immediate/delayed, latch, and retained-stick behavior for the base payload and aim output;
lifting still releases the directional additions. Toggle Auto-Tap and local page actions cannot
be combined with it. Standalone directional buttons use an immediate base payload and do not use
Hold Toggle. Directional mode does not use global Turbo. Payloads must have matched releases; state toggles and Release All
are excluded from this mode.

## Button+

Edit a Button and check **Add an input from where I first touch**. The spot you first touch picks an
extra input, and it stays on until you lift. Sliding never changes it, so sliding is free for aiming.
The ordinary **Payload**, Hold Toggle, Turbo and **Aim while pressed** work as usual.

Example: a Shoot button with payload `RT:1.0`, Aim while pressed, and `LS:R60` as its Right payload.
Touch the right side and swipe far left: you walk right at 60%, shoot, and aim left.

| Setting | What it does |
| --- | --- |
| **Stick (position you touch)** | Holds the left or right stick where you landed, stronger farther from the middle. **Strongest tilt** limits it, for example 60%. |
| **4-way sections** | One payload each for Top, Right, Bottom and Left. |
| **8-way sections** | Adds the four corners, for example `LS:UR60` for Top right. |
| **Middle area that adds nothing** | Touching here sends only the ordinary payload. The default is 20% of the button; 0 turns it off. |
| **Double-tap the top to run** | See below. |

Section payloads accept any command that can be held, including `(D...)`, `(U...)` and the other
timing suffixes. A blank section adds nothing. Faint lines on the Button show the sections. **Exclude from Camera
Follow** also applies to the left-stick movement Button+ sends.

**Double-tap the top to run** holds the left stick fully forward and taps left stick click once, then
stays on after you lift so another control such as Touch Aim can steer. The Button turns green and
shows **RUN**. Both taps must be quick (180 ms or less, at most 120 ms apart) and nearly still. The next touch
on the Button ends the run and starts its normal action at once: touch the right side to go right, or
the top to go back to that section's own amount. The two taps still fire the ordinary payload, and
fast tapping on the top can start a run; tap in the middle area to avoid that.

How it fits with other controls:

- If Hold Toggle latches the Button, its direction stays on too. The tap that unlatches it stops both.
- If a stick without auto-center is still walking you, a Button+ direction on that stick replaces it, and
  you stand still after lifting. Landing in the middle area leaves that stick walking.
- Moving a stick control for the same stick, Recenter, Release All and Edit mode end a run.
- Global Swipe cannot move this touch to another control.
- It cannot be combined with Macro Mode, Auto-Tap, local page or floating actions, or **Add inputs as finger moves**.
- Button Aim and Button+ cannot use the same stick. The editor turns Button+ off and says why, keeping its settings.

A profile that stores Button+ settings, even turned off, needs controller format 20. Older app
versions refuse to open it, so duplicate a profile first if you may go back.

## Button Aim

Button Aim lets the same finger both touch a Button and move outside it to aim or steer.

1. Add or edit a normal Button.
2. Enable **Aim while pressed**.
3. Choose Mouse, right stick, left stick, D-pad, or Game Mouse output. Game Mouse uses the same relative mouse-event backend as Touch Aim (Game Mouse) and requires its matching receiver.
4. Choose **Immediate** to activate the Button payload as soon as the touch starts, or **Send on release** to decide based on the completed gesture.
5. Adjust sensitivity, dead zone, stick movement profile, and optional send-on-release delay.
6. For right-stick or left-stick output, leave **Auto-center stick on release** on for the existing behavior, or turn it off to retain the final aimed direction.

Once the gesture begins, you can slide beyond the Button's visible edge without losing it. Button Aim suppresses Swipe behavior so that a moving aim finger does not accidentally activate neighboring controls.

Button Aim is mutually exclusive with Hold Toggle and Toggle Auto-Tap.

**Game Mouse** and original **Mouse** use the same sensitivity, Y inversion,
Linear Relative/Smoothed movement profiles, and payload timing. Base and One-Shot
Alternate select their outputs independently. Existing controls retain their
chosen output. See `BUTTON_AIM_GAME_MOUSE.md` for receiver and profile compatibility.

For left- or right-stick output, **Stick movement profile** offers Linear, the existing
**Response Curve** (which shapes horizontal and vertical input separately), and **Radial Response
Curve** (which shapes distance from center while preserving the swipe direction). Each mode keeps
the same Aim sensitivity field. Base and One-Shot Alternate can choose their profiles independently.
Older layouts and saved Button Aim profiles retain their existing profile selection. Radial mode
limits the output to a circular stick range, so diagonal positions near a button corner can reach
full output before the finger reaches the corner.

### Retaining a left-stick or right-stick position

**Auto-center stick on release** is separate for Base and Alternate. It defaults to on in new and
existing layouts and in older Button Aim profiles.

- **On:** when no position is already retained, Button Aim begins and releases exactly as before.
  Touch-position mode can react on the initial touch, and the stick centers when the gesture ends.
- **Off:** the initial touch is stick-inert. Movement must pass Android's normal touch-slop distance
  before it counts as an intentional swipe. Lifting after that swipe retains and continuously
  resends the final LS or RS vector. A tap or small finger jitter activates the configured Button
  payload normally but does not move the aiming stick.

A retained position belongs to the whole canonical stick, not merely to the Button that created it.
For example, after one Button retains LS, tapping another LS Button Aim surface cannot replace or
center that position—even if the second surface has Auto-center on. Deliberately swiping the second
surface transfers LS ownership without a neutral packet between the two positions. The second
surface then centers or retains on release according to its own setting. LS and RS remain
independent.

A normal on-screen Stick or TouchAim surface can intentionally take over the same retained stick on
its initial touch. A pending delayed Button Aim action or Alternate finite-release sequence keeps
ownership until that sequence completes. A small `LS` or `RS` badge appears on the Button that owns
an ordinary retained position. Use **Re-center** to center retained Button Aim output without
changing its payload or One-Shot Alternate phase; **Release All** also centers it and performs the
rest of the normal safety cleanup.

The protection above applies to the Button Aim movement layer. A Button payload may still contain
an explicit `LS:` or `RS:` direction macro, and that macro intentionally follows the receiver's
existing priority rules. Mouse and D-pad Button Aim output do not use this Auto-center setting.
ConsoleBridge/Pico behavior for retained stick output has not been verified on hardware.

### Button Aim profiles

Use **Save changes as new Button Aim profile** to keep a named copy of the complete setup. A profile
stores the Base and Alternate aiming feel plus the Base payload, Hold behavior, payload timing, and
all one-shot Alternate payload/timing settings. It does not store the button's name, size, position,
or swipe setting.

When loading a profile, choose **Apply aiming feel only** to reuse the output, sensitivity,
Linear/Response Curve/Radial Response Curve choice, displacement, deadzone, touch-position origin, Auto-center, inversion, and haptics
without changing the target button's actions. This is useful for giving Fire and ADS islands the
same feel. Choose **Apply complete profile** to restore the saved payloads and action behavior too.
Either choice enables Button Aim and turns off conflicting Auto-Tap. A size warning appears when
the target button is substantially different from the source because touch-position aiming can
then feel different.

## One-Shot Alternate actions

Inside Button Aim, **One-Shot Alternate** gives the same control a Base payload and an Alternate payload.

1. Enable Button Aim and One-Shot Alternate.
2. Enter the Alternate payload.
3. Complete a Base gesture. This arms Alternate mode.
4. Later gestures use the Alternate action.
5. To return to Base, hold the alternate gesture for the configured return time—2 seconds by default—and release.

Despite the current name, short Alternate gestures do not automatically return to Base; they remain in Alternate mode. The long return gesture also performs the Alternate action before the mode resets.

### Touch-position Stick origin

Button Aim's stick mode can interpret the first touch in two ways:

- **Off:** the initial touch becomes neutral, and movement is relative to where your finger started.
- **On:** the center of the Button is neutral, so touching near an edge or corner immediately produces movement in that direction.

Base and Alternate modes can use different origin settings.

### Base unlatch delay

When a Base action is latched and you return from Alternate mode, **Base unlatch delay** keeps the Base action held for a chosen number of extra milliseconds after the Alternate release. Set it to `0` for immediate release.

This is useful when a game needs the Base modifier to overlap the end of the Alternate action instead of disappearing at exactly the same instant.

## Touch Aim

Sensitivity now uses a text field accepting values such as `0.001`. In Manual
three-stage mode, Aim-only, Low, Medium and High each offer an optional sensitivity
override and **Enter Stage Confirmation** in milliseconds. Blank sensitivity
inherits the main value; blank or zero confirmation enters immediately.
Confirmation keeps the previous stage active until the destination remains steady.

Action commands also accept `(I)`, `(SOR)`, `(HRD200)`, `(R100)` and `(D100)`.
HRD extends an active held TouchAim output when its stage stops being eligible
or the finger lifts. Existing lower-Hold carryover through higher stages remains
in force, and lifting during a running tail keeps its original deadline.
On Buttons HRD starts on release, or on actual unlatch for Hold Toggle.
See [payload modifiers and stage tuning](PAYLOAD_MODIFIERS_AND_STAGE_TUNING.md)
for exact timing, pulse syntax and cleanup behavior.

Touch Aim is an experimental one-finger aiming control. It can move the mouse, right stick, or left stick while also changing actions according to the finger-contact shape reported by Android.

1. Add **Touch Aim**.
2. Choose Mouse, RS, or LS movement.
3. Choose the sensor score: contact **Size**, **Major**, or **Minor**.
4. Set Low, Medium, and High thresholds and payloads.
5. Choose **Press** for a brief action or **Hold** to keep the stage active until your contact changes or lifts.
6. Optionally keep lower Hold stages active as the score rises.

One possible idea is normal aim at Low, `LT:1.0` aim-down-sights at Medium, and `RT:1.0` fire at High. That is only an example; finger size readings differ greatly by phone, screen protector, finger angle, and movement.

The Galaxy S22 does not provide useful pressure values for this purpose, so Touch Aim uses touch geometry rather than pressure. Geometry still overlaps between stages and can shift while the finger moves. Treat this as an experimental feature, tune it slowly, and keep a Release All Button available while testing.

### TouchAim stick origin

For Right-stick or Left-stick output, **Use touch position as stick position** selects how a gesture
begins:

- **On (existing behavior):** the center of the TouchAim surface is neutral. Touching away from its
  center can immediately produce stick output.
- **Off:** wherever the finger first lands becomes neutral. Movement is relative to that initial
  touch, like Button Aim with touch-position mode off.

With the setting off, **Full displacement** is the finger travel needed for 100% stick output and
**Deadzone** is the travel ignored around the initial touch. Raise displacement for finer control;
lower it if full-speed turning requires too much travel. Raise deadzone to suppress drift or jitter;
lower it if aiming feels sticky. These controls are hidden for Mouse output because mouse aiming is
already relative. Existing and older layouts default to the original surface-center behavior.

### Calibrated two-state Aim / Shoot mode

Edit a Touch Aim control and tap **Calibrate TouchAim** to calibrate only these two intended states:

1. **AIM:** touch and move the way you naturally aim.
2. **SHOOT:** keep aiming while using your intended shooting finger posture.

The wizard records each state twice. Every recording starts only after you press **Start**, uses an
adjustable preparation countdown (10 seconds by default), and records for 9 seconds by default.
Begin with a steady natural touch. Halfway through, a visual and vibration cue asks you to move
naturally. This moving portion is important because Size, TouchMajor, and TouchMinor can drop while
your finger moves.

Calibration and live validation use the outlined Touch Aim area at its actual screen position. No
gamepad, mouse, or keyboard payload is sent while the wizard is open. After each pass, choose
**Retake**, **Continue**, or **Cancel**. The result evaluates Size, TouchMajor, TouchMinor, and useful
normalized combinations using the repeated passes separately. It reports Good, Borderline, or
Unreliable, estimated false and missed activations, and whether movement reduced reliability.
The moving half must include detected finger travel; an interrupted pass or a pass without enough
actual movement must be retaken. The detector is checked with the same smoothing, hysteresis, and
confirmation timing used during normal TouchAim operation.

If the analyzer finds a consistent sensor direction but still rates the result **Unreliable**, it
shows its experimental best-guess thresholds. You may complete live validation, explicitly apply
that best guess, and then edit every value in Touch Aim properties. This is a starting point, not a
claim that the calibration is reliable. If no meaningful sensor direction exists at all, the wizard
still refuses to invent thresholds; retake it or use Manual two-state.

Two-state settings include:

- Mouse, Right stick, or Left stick aim output;
- an optional Aim-state payload such as `LT:1.0` or `MOUSE_RIGHT_DOWN`;
- a configurable Shoot payload such as `RT:1.0` or `MOUSE_LEFT_DOWN`;
- whether the Aim payload stays held while shooting;
- normal Aim sensitivity and a separate **Shoot aim sensitivity** for finer control after Shoot is
  confirmed;
- surface-center or initial-touch stick origin, with displacement and deadzone for initial-touch;
- separate Shoot-on and Shoot-off thresholds, smoothing, and confirmation times.

The property sheet hides settings that do not belong to the selected mode. Manual three-stage shows
the raw sensor and Low/Medium/High sections; Manual two-state shows the raw sensor and AIM/SHOOT
sections; Calibrated two-state shows the normalized AIM/SHOOT section. All modes retain both stick
aiming styles: leave **Response curve** off for Linear, or turn it on for Response curve.

The gap between Shoot ON and Shoot OFF is **hysteresis**. For example, with ON `1.20` and OFF
`0.90`, Shoot starts above `1.20` but does not return to Aim until the score falls below `0.90`.
This prevents small fluctuations from rapidly firing and releasing. Enter and return confirmation
times are separate: they specify how many milliseconds the score must remain beyond the relevant
threshold before the state changes.

Aim/Shoot state payloads must be fully releasable. Xbox buttons, triggers, mouse buttons, keyboard
keys, and stick-direction macros are supported; one-way actions such as Release All, camera-follow
changes, scroll-mode toggles, and raw edge commands are rejected for these state payloads.

The three Shoot activation choices are:

- **Hold while above threshold:** hold Shoot while the contact remains in Shoot.
- **Press when entering Shoot:** send one finite press after entering Shoot is confirmed.
- **Press when returning to Aim:** entering Shoot only arms the action. Relax the same finger below
  Shoot-off and keep it there for the return confirmation time to send one finite press. Completely
  lifting the finger cancels the armed action and never fires it.

Use **Save changes, then manage calibrations** to save the open property form before applying,
renaming, duplicating, deleting, or re-running named
profiles such as “Bottom of screen thresholds” or “Reclined position.” Profiles record device,
screen, control-position, sensor-normalization, threshold, timing, reliability, and compact repeated
pass information. Applying a profile copies its settings into that one control; renaming or deleting
the saved profile does not silently change the working control.
When loading a profile, choose **Calibration only** to retain the control's current output,
stick origin, sensitivities, payloads, and Shoot behavior, or explicitly choose **Apply all saved
settings** to restore those saved values too.

The original manual Low/Medium/High three-stage mode remains available in the Touch Aim properties.
There is also an explicit **Manual two-state** mode. It averages the checked Size, TouchMajor, and
TouchMinor values (after the Size multiplier), then uses its own editable raw-score ON/OFF
thresholds plus the two-state smoothing, confirmation times, payloads, and separate Shoot
sensitivity. Its thresholds are stored separately from calibrated thresholds because the two score
scales are different. The wizard does not claim
to calibrate three states because it does not record a third intended posture.
On first use in an older layout, Manual two-state starts from that control's existing High threshold
and High-minus-hysteresis rather than imposing unrelated raw-score defaults.

### Manual TouchAim profiles

Manual three-stage and Manual two-state settings can be saved as reusable named profiles. A manual
profile copies the selected manual mode, sensor choices, thresholds, aiming behavior, and that
mode's stage or AIM/SHOOT actions. It does not copy the control's name, size, or position, and it
does not change any reusable calibration saved in the wizard's separate profile list. Applying one
switches only that TouchAim control to the saved manual mode and clears that control's old copied
calibration, preventing a stale detector from being restored accidentally. Profiles can be applied,
renamed, or deleted from the TouchAim property sheet.

### Touch Sensor Test

The standalone **Touch Sensor Test** screen and its second launcher icon have been removed. Touch Aim and its built-in two-state calibration workflow remain available for tuning contact-based actions.

## Camera Follow

Camera Follow uses left-stick movement to create delayed horizontal right-stick movement, helping the camera follow turns without a second finger.

Create a dedicated Button with:

```text
CAMERA_FOLLOW
```

Tap once to enable it and again to disable it. Manual right-stick input or an `RS:` Button macro takes priority while active.

Camera Follow works only through the Python-based Windows receiver. Leave ConsoleBridge off. Release All clears the current generated right-stick output, but the Camera Follow preference remains enabled and can resume with new left-stick movement.

## Release All safety Button

I strongly recommend putting a clearly visible emergency-release Button on every experimental layout.

1. Add a normal Button.
2. Give it a name such as **RELEASE ALL**.
3. Make its entire payload:

```text
RELEASE_ALL
```

Do not combine it with any other command.

Release All runs immediately when touched, ahead of Hold, Turbo, Button Aim, and other normal behaviors. It cancels app-owned timers, latches, Pulse, Auto-Tap, Button Aim, Touch Aim stages, stick output, keyboard/mouse holds, and trigger values. The Windows receiver then resets both virtual controllers and its shared keyboard/mouse state.

The PC receiver confirms the reset back to the app. ConsoleBridge/Pico does not yet have an atomic receiver-side release, so only the Android-side cleanup is confirmed on that path.

## Snap, Swipe, and the top controls

- **Snap** remains in the top controls for compatibility, but the current Stick release behavior is determined by that Stick's own **Auto-center** setting. Do not rely on the global Snap switch for recentering.
- **Turbo** repeats ordinary Buttons at the configured interval while your finger remains down.
- **Swipe** allows a touch to activate neighboring Buttons as it moves across them. Button Aim suppresses it during an aim gesture.
- **Hold** is a global latch mode, but the current ordinary-Button implementation needs more real-device verification. Prefer each Button's own Hold Toggle.

Swipe and the other global switches are present in the current code, but combinations with advanced controls have not all been tested. Build the first layout without them, then enable one behavior at a time.

## Two-player support

The Windows receiver creates two virtual Xbox controllers.

For two phones, connect both to the same PC address and port. Choose **Player 1** on one phone and **Player 2** on the other in the Connect dialog. Choosing a Player 1 or Player 2 preset layout does not set the network player role.

The code routes Xbox output to separate virtual controllers, but this still needs broader end-to-end testing across phones and local-co-op games. Keyboard and mouse input are shared Windows input, so the meaningful player separation is for Xbox payloads.

## Payload quick reference

### Xbox controller

```text
X360A        X360B        X360X        X360Y
X360LB       X360RB
X360START    X360BACK
X360UP       X360DOWN     X360LEFT     X360RIGHT
X360LS       X360RS
```

`X360LS` and `X360RS` mean clicking the left or right stick. A Guide/Home payload is not currently supported.

### Analog triggers

```text
LT:0.0 through LT:1.0
RT:0.0 through RT:1.0

LT:1.0P0.3
RT:1.0P0.3
```

### Mouse and Touchpad state

```text
MOUSE_LEFT_DOWN
MOUSE_RIGHT_DOWN
MOUSE_MIDDLE_DOWN
SCROLL_MODE_TOGGLE
```

The matching mouse `_UP` commands exist for recovery and specialized features, but an ordinary Button sends them automatically when you lift. Use only the `_DOWN` form in a normal Button.

### Keyboard

Type the ordinary key name directly:

```text
A through Z
0 through 9
SPACE        ENTER        ESC          TAB
BACKSPACE    SHIFT        CTRL         ALT
UP           DOWN         LEFT         RIGHT
HOME         END          PAGEUP       PAGEDOWN
INSERT       DELETE
F1 through F12
```

Do not type `KEY_DOWN:W` or `KEY_UP:W` into an ordinary Button; those are internal/specialized command forms.

### Fixed Stick direction

```text
LS:R50       LS:L50       LS:U100      LS:D100
LS:UR100     LS:UL100     LS:BR100     LS:BL100
RS:R50       RS:L50       RS:U100      RS:D100
RS:UR100     RS:UL100     RS:BR100     RS:BL100
```

### App and receiver controls

```text
CAMERA_FOLLOW
SCROLL_MODE_TOGGLE
RELEASE_ALL
```

Each should be the complete payload of its own dedicated Button.

## Troubleshooting

### Nothing responds

- Confirm that the matching receiver is still running.
- Check that the phone and PC are on the same trusted network.
- Enter the receiver's displayed IP address and port `42734`; the Android app's older default of `9001` is not the current PC-receiver port.
- Make sure **Use ConsoleBridge (CBv0)** is unchecked unless you are actually using Pico hardware.
- Allow the receiver on Private networks in Windows Firewall.
- Test `W` in Notepad or `X360A` in a controller tester before blaming a particular game.
- Remember that the app's Connected label does not prove packets reached the PC.

### Keyboard or mouse works, but the Xbox controller does not

- Install or repair ViGEmBus and restart Windows.
- Reopen the receiver after installing the driver.
- Check whether the game accepts an Xbox/XInput controller.
- If a game sees duplicate input, close other controller-emulation tools temporarily and test again. ViGEm does not normally disable a physical controller, but some games can become confused by multiple devices.

### An input seems stuck

- Tap your `RELEASE_ALL` Button first.
- If necessary, disconnect the app and close the receiver.
- Reopen the receiver, reconnect, and test the suspect control by itself.
- Remove overlapping repeat systems such as Pulse plus Turbo.

### A layout or update disappeared

- Use **Load** and check the saved layout list.
- Avoid uninstalling the app, because Android removes its internal saved layouts.
- Before installing a differently signed APK, use **Export all profiles** and wait for the verified-export message.
- Keep the exported files in Downloads or a trusted cloud/document location, then import them after installing the new APK.

### Windows warns about the receiver

The receiver is an unsigned development executable, so SmartScreen may warn that the publisher is unknown. Verify that the file came from the official repository and exact release before choosing whether to run it. The source is available for independent inspection.

## Current limitations and testing status

As of September 14, 2026:

- The current feature build is usable but still a development build rather than a store release.
- Delay macros are not reliable enough for ordered action sequences.
- USB tethering, two-player play, Touch Aim tuning, global Hold, and several ConsoleBridge combinations need more real-device testing.
- ConsoleBridge/Pico does not yet provide atomic receiver-side Release All confirmation.
- Profiles remain private inside the app until deliberately exported. **Export all profiles** covers
  controller profiles/pages and all four reusable-setting libraries, but no non-profile app settings.
- Some advanced options may require saving and reopening the control before all nested fields appear.
- The visual design and spacing still have room to improve.

If you find a bug, the most useful report includes:

- phone/tablet model and Android version;
- app and receiver file/version;
- Wi-Fi, USB tether, or ConsoleBridge connection;
- layout/control type and exact payload;
- what you expected to happen;
- what actually happened and whether Release All cleared it.

I am happily accepting feedback, bug reports, visual suggestions, accessibility ideas, and feature requests. This is a project I care deeply about, and practical reports from other people are what will make it better.

## Recent additions: August 29–September 14, 2026

There were no feature commits from August 29 through September 7. The following work began on September 8, was largely committed on September 10, and continued through September 14.

### 1. Touch Sensor Test — developed September 8, committed September 10

This historical addition recorded one-finger contact Size, Major, and Minor measurements while still and moving. The standalone screen and launcher icon were removed in November 2026; Touch Aim calibration remains available.

### 2. Touch Aim — developed September 8, committed September 10

A one-finger aiming surface can move the mouse or a virtual stick while Low, Medium, and High touch-contact stages activate payloads. Add **Touch Aim**, choose its movement output and sensor score, then configure stage thresholds and Press/Hold actions.

### 3. Touch Aim stick modes and response curve — developed September 8, committed September 10

Touch Aim gained right-stick and left-stick output plus an optional response curve. Choose RS or LS instead of Mouse, then tune the curve for finer center control or stronger response.

### 4. Response Curve Stick — developed September 8, committed September 10

A new Stick type reshapes analog sensitivity while preserving full outer travel. Add **Response Curve Stick**, choose left/right output, and adjust the curve value.

### 5. Ordered analog packets — developed September 8, committed September 10

Stick, Touch Aim, and Stick-macro packets now carry ordering information so older analog coordinates cannot overwrite newer ones after network delay. There is nothing to configure; it works automatically with the matching receiver.

### 6. Camera Follow — developed September 8, committed September 10

The receiver can turn left-stick movement into delayed horizontal camera correction. Add a dedicated `CAMERA_FOLLOW` Button to toggle it. This is for the Python PC receiver, not ConsoleBridge.

### 7. USB Tether Mode — developed September 8, committed September 10

The Connect dialog can open Android tether settings and discover the PC receiver over USB networking. Connect the cable, start the receiver, select **USB Tether Mode**, enable tethering, and return to the app.

### 8. Assignable Release All — September 10

Any normal Button can become an immediate emergency reset. Make `RELEASE_ALL` its entire payload. It bypasses normal Hold/Turbo timing and clears Android plus Python-receiver output state.

### 9. Button Aim — September 10

A Button can remain active while the same finger moves outside it to aim with Mouse, RS, or LS. Enable **Aim while pressed** in Button properties and choose Immediate or Send on release.

### 10. One-Shot Alternate — September 11

Button Aim gained Base and Alternate modes. Complete a Base gesture to arm Alternate; use Alternate gestures until a long alternate hold and release returns the control to Base.

### 11. Touch-position Stick origin — September 11

Button Aim stick output can now map the Button center as neutral, making the first touch position immediately meaningful. Enable the touch-position origin option for Base and/or Alternate.

### 12. Base unlatch delay — September 12

A latched Base payload can remain held briefly after an Alternate return/reset. Set the delay in milliseconds, or use `0` for immediate unlatch.

### 13. Toggle Auto-Tap — September 12

A Button can start a persistent timed repeater with one tap and stop it with the next. Enable **Toggle Auto-Tap**, set the interval, then tap once to start and again to stop.

### 14. Controller Pages — September 14

- One saved profile can contain multiple complete, independently editable pages.
- Page-navigation Buttons support Go To, Toggle, Previous, and Home without sending page commands to a receiver.
- Every successful page change releases active output first, while the connection and player settings stay active.
- Existing one-page profiles migrate in memory as Base and remain readable.

### 15. Portable profile import/export — September 14

- A complete profile and all of its Controller Pages can be exported through Android's file picker.
- Export is reopened and checked before the app reports **Export verified**.
- Imported files are validated, saved under a new unique name, verified, and then loaded safely.
- The format is the migration path from this debug APK to a separately signed API 36 release APK.
- **Export all profiles** and **Import all** also move every saved controller profile plus reusable
  TouchAim calibration/manual, Button Aim, and Directional/Stick+ profiles.

### 16. Retained Button Aim sticks — September 21

- Base and Alternate stick aiming have separate **Auto-center stick on release** settings.
- Turning Auto-center off makes taps stick-inert and retains only deliberate swipes beyond Android's
  touch-slop threshold.
- Retained LS/RS ownership is stick-wide, supports no-center handoff to another Button Aim, normal
  Stick, or TouchAim surface, and can be cleared with Re-center or Release All.

---

Screenshots of an earlier version are available in the [SimpleController image album](https://imgur.com/a/simple-controller-app-MbGxUYt). The current interface contains newer options, so some labels and panels may look different.

### Camera Follow participation, strength and Game Mouse turning

Check **Exclude from Camera Follow** in a movement control's options to move your
character without generating Camera Follow assistance from that control. Other
participating controls still use Camera Follow. Retained movement keeps this
selection, and manual aiming keeps its existing priority.

Edit your ordinary `CAMERA_FOLLOW` button to set **Camera Follow strength (%)**.
**100%** is the existing response; **125%** increases both response and maximum
camera output by 25%. Saving applies the new strength live, and pressing the
button applies its saved strength before its normal toggle/on/off action.

If a game ignores Camera Follow while you aim with Game Mouse (Fortnite, for
example), check **Turn with Game Mouse instead of the right stick** under the
strength field. Camera Follow then turns the camera with mouse movement, at the
same strength. Aiming with TouchAim or Button Aim pauses it briefly, as manual
right-stick aiming does. Each Camera Follow button carries its own choice, so
check it on every page's Camera Follow button. A profile using it needs this
app version or newer.
See [Camera Follow controls](CAMERA_FOLLOW_CONTROLS.md) for persistence, profiles,
ConsoleBridge limitations, and verified delivery details.

### Optional release cancellation and easier editing

Inside **Aim while pressed**, enable **Cancel Send on release if finger leaves
button** to cancel a pending release action on exit. Optionally enable **Re-arm
when finger returns inside** to allow an inside release after returning. Both
default off and apply to Base and Alternate release timing; aiming continues.

Stick+ settings now appear immediately when enabled. TouchAim's 0.350 sensor
smoothing, 90 ms Enter Shoot, and 120 ms Return to Aim fields have persistent
labels and explanations. **Clear all boost commands** clears boost command boxes
while preserving movement commands and threshold distances; Save applies the
change. See [Aim control options](AIM_CONTROL_OPTIONS.md) for details.

## Floating controls

For a full plain-English explanation of the settings and suggested combinations, see [Floating ring options TXT guide](FLOATING_RING_OPTIONS_PLAIN_ENGLISH.txt).

See [FLOATING_CONTROLS.md](FLOATING_CONTROLS.md). In Edit, use Add or hold Edit to create/configure zones. In Play, hold Edit for the accessible scoped Finish list. Floating features require a compatible updated Windows receiver; existing controls retain their legacy/Pico path. No installed receiver or APK is changed by a build.

The working version adds optional closer Boost boundaries in Ring geometry, visible boost guides on the Edit canvas, **Finish ignores swipes** in zone settings, and **Start fire delay when entering Boost** in each aim knob's firing settings. Existing profiles keep their previous behavior until these options are enabled. This paragraph records an earlier development delivery; use [BRANCHES.md](../../BRANCHES.md) for current main/dev differences and [the root README](../../README.md) for the supplied artifact hashes.

Compact direct Boost taps now sit just outside visible Movement, with Boost 2 immediately beyond Boost 1. Their actions follow the ring's saved starting role. To tune the bands, open the zone's **Movement-start boost settings** or **Aim-start boost settings**, then **Custom radial geometry**. Its optional switch enables exact distance, thickness and direct-tap placement controls. **Use separate Movement / Aim boost actions** independently enables different actions for those starting touches; leaving it off uses Shared Boost settings. Full-ring presets save both banks and their geometry.

In **Ring geometry, layers and starting role**, optionally enable **Start aiming immediately on direct Boost touch** to use the destination knob and the ring's configured fine sensitivity from the initial touch. The orange **Re-center** button now centers floating Movement too, including movement held after lifting, while keeping the ring open and its Aim/ADS/fire state intact.

In the active Shared/Movement/Aim **Boost 2 settings**, optionally enable **Skip Boost 2 delay on direct touch**. Keep **Boost 2 activation delay (ms)** at your swipe delay, such as 300: a fresh direct B2 touch starts immediately, while swipe entry and later re-entry still wait 300 ms. The aim knob's separate firing delay and Tap/Repeat timing are unchanged. Save the inner dialog, the zone, and the controller profile.
