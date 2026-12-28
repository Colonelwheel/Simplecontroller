# SimpleController User Guide

SimpleController turns an Android phone or tablet into a customizable controller for a Windows PC. The phone sends commands over your local network to the Windows receiver, which produces keyboard, mouse, or virtual Xbox-controller input. Buttons, sticks, aiming surfaces, and floating controls can be arranged around your comfortable reach and operated with one finger.

This guide covers **`dev`, the development version**, including Macro Mode and the `(U...)` timed-release modifier. The [`main` public release](https://github.com/Colonelwheel/Simplecontroller/tree/main) includes Macro Mode/U and format-17 support, promoted from dev `632447c`. Dev additionally restores the selected USB/Wi-Fi connection method on reopen. Older format-16 APKs still reject profiles or backups requiring those newer settings. Keep a verified backup before moving between app versions; see [branches and compatibility](BRANCHES.md).

## Install and connect

### What you need

- An Android device running Android 7.0 or newer.
- A Windows PC; Windows 10 or 11 is recommended.
- A shared local network, or a USB connection with Android USB tethering.
- The [Android APK](SimpleController.apk), [Windows receiver](<Simple Controller Receiver.exe>), and [ViGEmBus driver installer](ViGEmBus_1.22.0_x64_x86_arm64.exe).

Install **ViGEmBus once on the PC before starting the receiver**. Run its installer and restart Windows if requested. The receiver creates virtual Xbox controllers at startup, even if your first test uses keyboard input. The receiver EXE does **not** install this driver for you. You do not need to reinstall the driver for each app update.

Open the APK on Android and allow installation from that browser or file manager when Android asks. Start the receiver on Windows and leave it running. The packaged EXE does not require a separate Python installation. Run only one SimpleController receiver at a time: different receiver versions use the same port and can create additional virtual controllers.

Allow the receiver through Windows Firewall on your trusted **Private** network. Keep the firewall enabled and do not forward the controller port through your router. Guest networks often prevent the phone from reaching the PC.

### Wi-Fi or a shared home network

1. Start the receiver and read its console's **IP Address** and **Port**.
2. Connect the phone and PC to the same local network. The PC can use Ethernet while the phone uses Wi-Fi.
3. On the phone, tap **Connect**. Enter the displayed PC address and port **42734**.
4. Leave **Use ConsoleBridge (CBv0)** unchecked for the Windows receiver. Choose **Player 1** for your first test, then connect.
5. Test a simple Button such as `X360A`, or a keyboard Button such as `W` in Notepad.

Enter `42734` explicitly if an older saved setting or the initial port field shows `9001`. The Windows receiver uses **UDP 42734**. Wi-Fi setup uses the address you enter; tapping Connect does not perform general Wi-Fi receiver discovery.

The **Connected** label means the app started its UDP connection; it does not prove that a game received input. Confirm receiver activity and test a simple command before making a complicated layout.

### USB tethering

Connect the phone to the PC with USB and start the receiver. On the phone, choose **Connect → USB Tether Mode**, enable USB tethering in Android's settings, then return to SimpleController. Allow about 12 seconds for receiver discovery. This discovery path finds the tether-network address without replacing your saved Wi-Fi address.

With **Auto Reconnect** enabled, reopening remembers the selected connection method: USB Tether Mode rediscovers the USB receiver, while normal Connect reconnects to your saved Wi-Fi address. Choosing normal Connect switches back to Wi-Fi. USB discovery does not automatically fall back to Wi-Fi. If no method has been saved yet, an observed active USB network selects USB for the first reconnect. Returning explicitly from tether settings still starts discovery when Auto Reconnect is off.

USB tethering creates a network connection; USB debugging is not required. If Windows classifies that connection as Public, allow this receiver and port specifically rather than opening broad Public-network access.

## Create and save your controller

The app calls a complete saved controller a **profile** or **layout**. It can contain several pages and independent Portrait and Landscape arrangements.

1. Tap **Edit**; it changes to **Done**.
2. To start empty, choose **Load → New Layout**. To adapt an existing profile, load it first.
3. Tap **+** and choose a control. A new control opens its properties automatically.
4. Give it a recognizable label, set its payload, and adjust its size and behavior.
5. Drag controls to move them. Long-press an existing control in Edit mode to reopen its properties.
6. Tap **Save**, then **Done** to play.

Use large targets and put frequently used actions near your easiest resting position. Build and test one control at a time. Keep a reachable Button with payload `RELEASE_ALL` in every playing layout.

**Saving.** A saved profile changes only when you tap **Save**. The Save box starts with the open profile's name: tap **Save** to save over it, or type a new name to save your changes as a new profile, leaving the original as it was last saved. If the new name belongs to another saved profile, the app asks before replacing it. Until you save, your changes are kept separately: leaving the app, the screen turning off, or Android closing the app doesn't lose them or change the saved profile, and they come back the next time the app opens. A finished TouchAim calibration is an unsaved change like any other.

**Load** switches saved profiles. If the open profile has unsaved changes, Load, **New Layout** and **Import and load** first ask: **Save** (save them to the open profile, then continue), **Discard** (drop them; the profile stays as last saved), or **Cancel**. To go back to the saved version of the open profile, Load it and choose Discard. Long-press a saved profile for Rename, Duplicate, Export, or Delete. These use the saved version; the open profile's unsaved changes aren't copied, and renaming the open profile keeps them unsaved under its new name. Rename and Duplicate ask before replacing another saved profile, and can't replace the open one.

### Pages and orientation

In Edit, tap **Editing page: Base ▾** to duplicate the current page, add a blank page, import a saved profile's page, rename a page, or choose Home. Each page has its own complete controls. Duplicated pages are independent copies.

An ordinary Button's **Local page action** can Go to a page, Toggle a page, Return to the previous page, or Go Home. Choose the destination in the editor. Page actions are local navigation, and cannot combine with Hold Toggle, Turbo, Auto-Tap, Button Aim, Button+, or directional Button behavior. A page change cleans up active output; arrange navigation so every playing page has an easy return route. Reopening a profile starts on Home.

Use **Edit in Landscape / Edit in Portrait** to edit without physically rotating the phone. Each page keeps separate positions and sizes for the two orientations. **Play lock: Portrait / Landscape** chooses the orientation applied when you tap Done. Orientation changes release active output. The first switch of an older profile creates a fitted arrangement for its missing orientation.

### Export, backup, and import

To export one saved profile, choose **Edit → Load**, long-press its name, then **Export to file**. Choose a location outside the app and wait for **Export verified**.

For a complete backup, choose **Edit → Load → Export all profiles** and wait for **All-profile export verified**. Exports hold saved versions, so Save first if you want the open profile's unsaved changes included (a never-saved open profile is included as it is). This includes saved controller profiles and pages, TouchAim calibration/manual profiles, Button Aim and stick profiles, boost profiles, and full floating-ring presets. Network, player, transport, and theme preferences are separate and are not included.

Use **Load → Import profile file** to select a `.simplecontroller-profile.json` or `.simplecontroller-profiles-backup.json` file. A single-profile import offers a unique name and **Import and load**. A full backup offers **Import all**, adds independent copies with unique names, and keeps the currently loaded profile in place. Older single-page layout JSON can also be imported.

Keep a verified external backup before changing installations. If Android reports a signature mismatch, preserve the existing app and its profiles while resolving it; uninstalling removes private app data.

## Payload syntax

A payload says what a Button should do. Use the spellings below; uppercase special commands avoid case-handling differences. Ordinary Buttons handle their matching release when you lift. You usually do not need to type `_HOLD`, `_RELEASE`, or a separate release command.

| Action | Button payload |
| --- | --- |
| Keyboard key | `W`, `SPACE`, `ENTER`, `SHIFT`, `CTRL`, `F1` |
| Xbox face button | `X360A`, `X360B`, `X360X`, `X360Y` |
| Shoulder button | `X360LB`, `X360RB` |
| Back / Start | `X360BACK`, `X360START` |
| Stick click | `X360LS`, `X360RS` |
| D-pad | `X360UP`, `X360DOWN`, `X360LEFT`, `X360RIGHT` |
| Analog trigger | `LT:1.0`, `RT:0.5` |
| Left / right mouse button | `MOUSE_LEFT_DOWN`, `MOUSE_RIGHT_DOWN` |
| Fixed stick direction | `LS:R50`, `LS:UR100`, `RS:L75` |
| Stop active input | `RELEASE_ALL` |
| Toggle Touchpad scrolling | `SCROLL_MODE_TOGGLE` |
| Toggle / enable / disable Camera Follow | `CAMERA_FOLLOW`, `CAMERA_FOLLOW:1`, `CAMERA_FOLLOW:0` |

Trigger values run from `0.0` to `1.0`: zero releases, `0.5` is half pull, and `1.0` is full pull. Use `LT:` and `RT:`, without an `X360` prefix.

Fixed-direction Button macros use `LS:<direction><percent>` or `RS:<direction><percent>`. Directions are `R`, `L`, `U`, `D`, `UR`, `UL`, `BR`, and `BL`; `BR` and `BL` mean down-right and down-left. The optional percentage defaults to 100. These are different from an ordinary Stick control's payload selector: use `STICK` for its left stick or `STICK_R` for its right stick.

Separate combined actions with commas:

```text
SHIFT,W
X360RB,X360A
LS:R50,X360RB,X360A
LT:1.0,RT:1.0
```

Combinations are not guaranteed timed scripts. Do not use `WAIT:` or `DELAY:` commands. Although the receiver recognizes `WAIT_150`, Android normally sends split commands separately, so a Button payload does not guarantee an ordered press-wait-press sequence. Do not put mouse DOWN and UP together on a normal hold Button. Keep Release All, Camera Follow, and Scroll Mode toggles on dedicated Buttons.

### Per-command timing modifiers

Modifiers follow the individual command. For example, `LT:1.0,RT:1.0(D100)` presses LT immediately and RT 100 ms later while the source stays active. `LT:1.0(D100),RT:1.0(D100)` presses both at 100 ms: their delays run in parallel. These examples assume Immediate whole-payload timing; add `(I)` to select activation-time behavior for an individual command when the control uses Send on release.

| Modifier | Meaning |
| --- | --- |
| `(I)` | Start from source activation, overriding whole-payload Send on release timing. D still applies if present. |
| `(SOR)` | Send one finite press after normal source release; the default press lasts 90 ms. |
| `(D100)` | Wait 100 ms before activating this command. |
| `(U100)` | Release this command 100 ms after its actual activation. |
| `(HRD200)` | Keep an already pressed output held for 200 ms after its source ends. |
| `(R100)` | Repeat this command every 100 ms while held, normally 50 ms pressed and 50 ms released. |

Use Hold mappings for sustained TouchAim or ring actions. With lower-Hold carryover enabled, Medium `LT:1.0(D100)(HRD200)` stays active through High and back to Medium. Returning below Medium or lifting starts its 200 ms release tail. Lifting during a running tail keeps the original deadline; re-entering the eligible stage while the hold is live resumes it without a gap or another Delay. An immediate command released before D expires is canceled without pressing. With Hold Toggle, unlatching ends the source.

D delays only the first R press, or delays a SOR shot after release. R does not require global Turbo. Global Turbo preserves explicit R cadence and keeps HRD commands steady. R and SOR cannot decorate the same command. Hard cancellation, Release All, disconnect and lifecycle cleanup cancel pending modifiers and release outputs immediately. See [modifier details](source/android/PAYLOAD_MODIFIERS_AND_STAGE_TUNING.md) for limits and finite-action timing.

TouchAim sensitivity accepts numeric values such as `0.001`. Manual three-stage mode also offers optional sensitivity and Enter Stage Confirmation milliseconds for Aim-only, Low, Medium and High; blank sensitivity inherits the main value, and blank or zero confirmation preserves immediate entry.

### Button Macro Mode

In an ordinary Button's Behavior settings, enable **Macro Mode** to tap once and complete a finite payload after normal source release. Commands without a duration use a 90 ms press. SOR fires on normal source release; when global Swipe hands the gesture to another control, its synthesized UP qualifies even while your finger remains down. Finite immediate steps continue after that release. For example:

```text
CTRL,ALT,TAB
X360A(U100),X360A(D500)(U100),X360B(D800)(U100)
```

The first payload presses Ctrl+Alt+Tab together for 90 ms. The second presses A during 0–100 ms, A again during 500–600 ms, and B during 800–900 ms. Each D is measured independently from initial activation; commas do not add waits or release another command.

Macro Mode ignores global Hold/Turbo, rejects R repetition, and cannot combine with Hold Toggle, Auto-Tap, Button Aim, Button+, or directional button inputs. Additional taps while it runs are ignored. Release All and hard cancellation stop pending and active commands. Outside Macro Mode, U caps an individual press duration; releasing its source early still follows normal cancellation rules. See [the complete timing contract](source/android/MACRO_MODE_AND_PAYLOAD_PORTING.md).

## Holding, repeating, and sliding

**Hold Toggle** keeps one Button's action held after lift. Enable it in the Button's properties and set its hold time. Hold until the threshold and vibration, then lift; tap again to release. A short touch ending before the threshold does nothing. The default threshold is 500 ms; adjust it to your comfortable timing.

**Turbo** repeats compatible ordinary Buttons while your finger remains down. Its interval is in milliseconds. **Toggle Auto-Tap** is a per-Button alternative: tap once to start repeating and tap again to stop. It cannot combine with Hold Toggle, Button Aim, Button+, or directional Button inputs. Avoid stacking repeat methods on one control.

For a timed trigger pulse, `RT:1.0P0.3` requests a full right-trigger press for 0.3 seconds. On an ordinary nonlatched Button it is a finite pulse; lifting can release it earlier. With Hold Toggle, the duration becomes the whole repeating cycle, divided between pressed and released. Keep Pulse separate from Turbo and Auto-Tap.

**Swipe** lets a continuous touch transfer between compatible controls. Start on a control and slide across its neighbors. Button Aim, Button+ and directional Buttons keep their own captured gestures. Disable Swipe when a stick gesture needs to travel beyond its visible boundary.

**Button+** adds a second input chosen by where you first touch a Button, so one finger can walk, aim and shoot. Land on the right side of a Shoot button with `LS:R60` there and you walk right while shooting; sliding only aims. Lifting stops both. Choose a true stick, 4-way or 8-way sections, and optionally **Double-tap the top to run**. See [Button+ in the Android guide](source/android/SIMPLECONTROLLER_USER_GUIDE.md#button).

## Movement and aiming controls

### Sticks and Stick+

An ordinary **Stick** produces analog movement. **Auto-center** returns it to neutral on lift; disabling Auto-center retains the last position. Add a **Re-center Button** when using retention. Re-centering stick movement does not replace Release All for latched buttons or triggers.

**Response Curve Stick** shapes the axes; **Radial Response Curve Stick** shapes distance from center while preserving direction. Choose the response that suits your travel and game settings.

**Directional/WASD mode** assigns direction commands such as `W`, `A`, `S`, and `D`. **Stick+** retains analog movement and adds actions at configured direction/distance thresholds. For example, use `X360LS` for sprint at Regular Boost and `X360A` for jump at Super Boost. Thresholds and commands are yours to choose.

Extended Boost settings can replace shared thresholds with per-direction values or add an Outer stage. Distances above `1.00` require travel outside the stick; leave enough reachable screen space. Save reusable stick profiles to copy commands/thresholds, with an explicit choice whether to switch the target's mode.

### Touchpad and Button Aim

A **TouchPad** moves the mouse relatively. Its click options include holding left click while touching, a toggle lock, and a double-tap click-lock gesture. Use one click behavior at a time. A dedicated `SCROLL_MODE_TOGGLE` Button switches Touchpads between pointer movement and vertical scrolling.

On a normal Button, enable **Aim while pressed** to aim or steer while handling its payload. Choose Mouse, Game Mouse, right stick, left stick, or D-pad output. Immediate timing activates the payload on touch; Send on release uses the completed gesture, with optional delay and boundary cancellation/re-arming. The gesture can continue beyond the Button's edge.

Tune sensitivity, deadzone, displacement, inversion, and stick centering as appropriate. Base and One-Shot Alternate have separate aiming/action settings. Start with Base before adding Alternate behavior. Saved Button Aim profiles offer aiming-feel-only or complete application; these choices intentionally copy different settings.

### Touch Aim and Camera Follow

**Touch Aim** combines movement with actions selected by finger-contact geometry. It offers contact-score thresholds and a calibrated two-state Aim/Shoot workflow. Contact Size, Major, and Minor are not dependable force measurements: phones and finger angles differ. Use Touch Aim calibration to see whether Aim and Shoot are distinguishable for you. Keep Release All available while tuning this experimental input.

The current dev source groups Touch Aim properties into Setup, Aim, stage actions, Detection and sensors, Click lock, Saved setups, and Appearance. Tap **Show** on a section to adjust it in the same editor. Stage summaries show commands, the active threshold, sensitivity, confirmation, and enabled extras; **No commands** does not disable a stage's sensitivity. **Expand all settings** also reveals stored inactive fields for the selected mode, including both fixed and growth thresholds. **Use compact view** hides those details again. Expanding, collapsing, and switching views do not save or reset values. The existing Save, Cancel, calibration, and profile-application choices retain their meanings; actions labeled **Save changes, then…** still save before opening the next window. This source update does not replace the published root APK.

Manual three-stage Touch Aim also has optional extras in its expanded settings (all off by default): **Smoothing when easing off**, **Use growth from first touch** (levels measured as growth from your settled landing size), and per level **Latch until lift**, **During click lock, latch until click lock is off**, **Stay on across touches**, **Require a quick squeeze**, and **Only start when movement stays within**. **Stay on across touches** makes a level a toggle: each new squeeze to that level (held for its confirmation time) turns it on or off, and it stays on through lifts and later touches until the next squeeze. Relax below the level before squeezing again; holding a squeeze never flips it twice. With **Keep holding between touches** (on by default) its commands stay held while your finger is up; without it they are held only while you touch. While a level is on, the control is tinted in that level's color and shows, for example, HIGH ON; turning on vibrates 25 ms and off 15 ms. **Turn off only at the start of a touch** makes a squeeze turn the level off only within a set time after you touch down (default 600 ms), and the level changes at most once per touch, so relaxing to fine-tune and big turns can't turn it off; to turn it off, lift, touch again and squeeze right away. **Turn off by itself after not touching for** (seconds, blank = never) turns the level off once your finger has been off Touch Aim that long, with the 15 ms buzz; touching again before then restarts the countdown at the next lift. **Turn back on if I keep squeezing for** (ms, blank = never) undoes an accidental turn-off: if a squeeze turns the level off but you keep squeezing at that level for the set time, it turns back on (15 ms buzz, then 25 ms). Relax below the level or lift sooner and it stays off, so to turn it off on purpose squeeze briefly and relax. Turning on is always immediate, and once it is back on you can relax freely; with Turn off only at the start of a touch nothing turns it off again until a later touch. Release All, edit mode, page changes and leaving the app turn every toggle off; click lock does not. The movement requirement blocks a new stage when the finger is farther than the configured distance from any remembered position in the configured time window; it does not cancel a stage already on. **Click lock** works like the touchpad's double-tap click lock: tap, then touch again and hold still to lock its command (for example `RT:1.0`, with multiple commands and modifiers allowed); a clean tap unlocks. While locked the control is tinted and shows LOCK. **Hold off stages during click-lock taps** (on by default) keeps taps and the touch that locks from starting ADS or other levels, **Medium (ADS) growth while locked** lets ADS need a bigger squeeze while hip-firing, and **Aim sensitivity while locked** (blank = normal) makes every level aim with one sensitivity, such as 0.017, only while click lock is on. Profiles using these extras need format 19 and can't be opened by older app versions. See [stage tuning](source/android/PAYLOAD_MODIFIERS_AND_STAGE_TUNING.md#click-lock-latch-growth-and-quick-rise) for exact timing.

**Camera Follow** generates horizontal right-stick assistance from eligible left-stick movement through the Windows receiver. A dedicated Camera Follow Button can set strength, and can turn with Game Mouse instead of the right stick for games that ignore the virtual right stick while you mouse-aim. Movement controls can opt out with **Exclude from Camera Follow**; manual right-stick input takes priority. Optional mouse-engagement suppression is available in Floating / Camera Follow options. Game settings still affect the resulting camera motion.

## Floating rings, Buttons, and groups

Floating controls let a saved target appear under an intentional touch in an activation zone, reducing travel to a fixed control. They require the matching Windows receiver's scoped-output support; ConsoleBridge and older receivers do not provide this feature.

In Edit, choose **+ → Floating ring → New**. Configure its activation rectangle, starting role, enabled layers, movement, aiming knobs, firing, and Boost stages. **+ → Manage floating controls** lists zones by name, including zones hidden beneath other controls. Drag an outline to move it, or open its settings for position/size sliders and exact fields. Changing the activation rectangle does not resize the ring or group members.

New rings have movement and aiming enabled, boosts disabled, and Fire mode None. Up to three aiming knobs can have independent ADS/fire bindings and None, Hold, Tap, Release-shot, or Repeat behavior. Boost 1/2 add direction-dependent actions; return-fire and fine sensitivity are optional. Movement stays movement during its captured gesture; lift and intentionally touch an aim knob to begin aiming. Direct Boost 2 initially starts only its own stage. Enable **Activate Boost 1 when returning from direct Boost 2** if an inward return should also activate Boost 1.

In Play, touch unused space inside the invisible activation zone. Existing visible controls and app UI take priority. If connection preparation is still running, keep that finger down: the app waits up to 1.5 seconds and, when ready, activates at its latest position. Lifting first cancels the waiting contact. A failed or timed-out connection can require another touch.

The revealed instance remains after lift. Use its **Finish** target, or hold **Edit** in Play to choose it from the Finish list. Finish ends that instance's owned actions and timers and hides it without deleting its saved configuration. Other instances can remain active. Release All is the broader cleanup action.

To convert existing Buttons, choose **+ → Floating Button / group from selection**, draw a rectangle, and lift. Adjust the preview checkboxes and configure an initial Button or Reveal only. Android Back cancels selection even before drawing. Conversion is an unsaved change like any other; it offers Save a copy so you can keep both the converted and the previous saved profile. Ungroup restores original member positions while retaining their latest behavior settings.

To reuse a complete ring, open its zone settings and **Save full ring / activation zone preset**. In another profile choose **+ → Floating ring → Saved Presets → Add a new ring to this profile**. Review and Save the zone, then save the controller profile. Full presets include both saved orientation rectangles and ring configuration; grouped Buttons are excluded. Boost-only profiles are narrower and preserve the target's movement and aiming feel.

## Optional facial input

[Download FacialInput.exe](https://github.com/Colonelwheel/Simplecontroller/releases/download/facial-input-windows-2026-10-16/FacialInput.exe) for Windows 10/11 x64 to add expression buttons and optional face movement through the same receiver. The standalone app includes Python 3.12, MediaPipe, OpenCV, the Qt GUI, and its verified Face Landmarker model. After download, launch is offline: no separate Python installation, pip, model download, or administrator access is required. Install ViGEmBus separately and keep one matching SimpleController receiver running; the facial app creates no additional virtual controller.

1. Open `FacialInput.exe`; it starts **paused**.
2. Choose **Standalone webcam**, select your camera, then **Apply camera / retry**. A compatible local shared-camera publisher is an optional alternative. Select the face region with two separate corner taps if needed.
3. Use **Calibrate** to collect neutral samples and comfortable expressions. Review thresholds, then use **Test (no output)** to check deliberate actions and ordinary speech/blinking without sending game input.
4. Choose a binding, Tap or Hold, and Player. Select **Start** when ready; fresh tracking, receiver readiness, and neutral checks still apply. **Pause** stops facial output.
5. Use **Save Settings** to keep your changes. Existing settings and saved profiles stay under `%LOCALAPPDATA%\FacialGamingInput`; updating the EXE does not require deleting them.

Processing stays local; camera images are not recorded or uploaded. Closing the window quits; **Minimize to tray** leaves it running. Optional movement, wink and boost settings need deliberate setup. Phone and face inputs can overlap, so another held source may mask a facial tap's release edge. Tune and test a simple binding first.

The [facial-input guide](facial-input/README.md) covers source installation, developer packaging, synthetic package checks, and troubleshooting. Package checks do not establish webcam recognition, comfort, or game compatibility.

## Troubleshooting

- **Nothing reaches the PC:** check that exactly one receiver is running, the displayed IP is correct, the phone uses UDP `42734`, and Firewall permits this receiver. Confirm the devices share a reachable network rather than an isolated guest network.
- **Connected, but no game input:** test `W` in Notepad or `X360A` in a controller tester. Focus the game, check its input mode, and try starting it after the receiver. Some games restrict simulated input; successful desktop input does not establish game compatibility.
- **Receiver exits or no Xbox controller appears:** check the ViGEmBus installation and restart if its installer requests it. Starting the EXE alone does not install the driver.
- **Held or repeating input remains:** use Release All. Check Hold Toggle, Auto-Tap, retained stick output, and overlapping repeat settings before changing the layout.
- **A right-click menu opens on the PC when you leave the app or use Release All:** receivers built before December 23, 2026, including the current `Simple Controller Receiver.exe` download, send Windows a right mouse-button release during Release All even when nothing was pressed, and many programs open their right-click menu on that release. Current dev receiver source fixes this; use a receiver built from it.
- **Floating control does not appear:** leave ConsoleBridge unchecked, use the matching receiver, enable its zone/layers, and touch free zone space. Check that the ring fits on screen and its saved starting role is enabled.
- **Aim drifts or feels too fast:** reduce sensitivity, adjust deadzone/displacement, and check Auto-center or retained movement. Tune one setting at a time in the intended application.
- **Installation/update problem:** preserve the old app and export verified profiles before any uninstall. Keep your previous APK and backup while resolving signing or compatibility issues.

Receiver logs are under `%LOCALAPPDATA%\SimpleControllerReceiver\touchpad_logs`. Dev's `Simple Controller Receiver.exe` also records hang diagnostics in `hang-diagnostics` beside the EXE (or `SC_RECEIVER_TIMING_DIR` when set). Each launch retains up to 64 MiB of its own diagnostic files; prior launches are preserved. See [capture details](source/receiver/RECEIVER_TIMING_DIAGNOSTICS.md). When reporting an issue, include app/receiver versions, connection type, a minimal payload example, and what happened. Separate controller-tester results from game behavior.

Public Android and receiver source is under [source/android](source/android/) and [source/receiver](source/receiver/). The [detailed development guide](source/android/SIMPLECONTROLLER_USER_GUIDE.md) and [source map](ARCHITECTURE.md) cover additional settings and implementation locations. The [VoiceAttack guide](voiceattack/USER_GUIDE.md) covers optional voice commands through the receiver. Compilation and automated checks do not establish touch comfort, camera behavior, or compatibility with every game.
