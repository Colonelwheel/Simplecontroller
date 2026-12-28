# Payload modifiers and TouchAim stage tuning

> Development reference for `dev`. Android paths are relative to this `source/android` project. Dated delivery paths, hashes, and verification reports describe their original snapshots. Use [current downloads](../../README.md), [branch compatibility](../../BRANCHES.md), and [the source map](../../ARCHITECTURE.md) for this layout.

Modifiers belong to individual action commands, after the existing command text:

```text
LT:1.0(I)(HRD200),RT:1.0(SOR)
```

- `(I)` activates the command immediately when its source activates.
- `(SOR)` arms a command until the source's normal release, then emits one finite
  press. The default press is 90 milliseconds.
- `(HRD200)` keeps an already held output active for 200 milliseconds after its
  release. The number is whole milliseconds, from 0 to 600000.
- `(R100)` repeatedly presses and releases that command while its action source
  stays held. The number is the interval between press starts, in milliseconds.
- `(D100)` delays that command's activation by 100 milliseconds. The number is
  whole milliseconds, from 0 to 600000. Each command's delay runs independently.
- `(U100)` releases that command's owned press 100 milliseconds after activation.
  Whole durations from 1 to 600000 are accepted. This is separate from D.

An ordinary Button's **Macro Mode** checkbox lets one tap complete all timed
commands after finger-up. Commands without a duration use a finite 90 ms press.
It runs once, ignores global Hold/Turbo, and is separate from Hold Toggle,
Auto-Tap, Button Aim and directional button inputs. R is excluded from this
finite mode. Extra taps during a run are ignored. Release All and hard cleanup
cancel the run. See [Macro Mode and payload porting](MACRO_MODE_AND_PAYLOAD_PORTING.md)
for exact U interactions, compatibility, code entry points and copyable examples.

Commands without modifiers retain their existing behavior. An explicit `(I)` or
`(SOR)` overrides Button Aim's whole-payload timing for that command; undecorated
commands in the same payload inherit the existing timing. Modifier names are
case-insensitive. Conflicting, duplicate, malformed, or unsupported modifiers
are rejected before output starts. Timed modifiers require releasable outputs;
Release All and one-way actions cannot be delayed this way.

For the example above, touching holds LT, lifting activates RT for 90 ms, and LT
releases 200 ms after lift. The timers are independent.

## Release and Hold

On an ordinary Button, finger release starts HRD. With Hold Toggle, lifting while
latched does not start HRD; unlatching starts it. Existing Hold qualification,
Swipe, Turbo and Auto-Tap behavior remains owned by the original control.

Global Turbo excludes commands decorated with HRD: those activate once and stay
held until release/unlatch starts their delay. Turbo repeats immediate commands
without HRD, while SOR stays armed for one release-time pulse. For example,
`LT:1.0(HRD200),RT:1.0(I),RT:1.0(SOR)` holds LT steadily, repeats immediate RT,
then sends one RT pulse on release while LT remains held another 200 ms.
When Turbo and SOR use the same output, Turbo ends first and the SOR pulse starts
after a 35 ms release gap. Other legitimate owners still retain their normal
shared-output ownership; the modifier cannot force their held input to release.

On TouchAim, HRD starts when a held stage stops being eligible or when the finger
lifts. Existing cumulative Hold behavior remains in force: with lower-hold
carryover enabled, a held Medium payload stays held through High and back to
Medium, without starting its timer. Returning below Medium starts its HRD timer;
lifting while that timer is running leaves the original deadline unchanged.
For example, returning to Low with `(HRD2000)` and lifting 500 ms later leaves
1500 ms of the hold remaining. Re-entering the eligible Hold stage during a live
HRD tail resumes that hold without a release gap or another activation delay.
After the tail has expired, a later activation starts normally, including D.
Normal two-state Aim/Shoot threshold exits use the same HRD release rule.

TouchAim `(SOR)` can fire on a normal stage exit or finger lift, once per stage
activation. The existing two-state **Press when returning to Aim** choice keeps
its original threshold-return meaning; unmodified actions are not changed into
finger-lift shots.

Cancellation, pointer loss, Release All, app pause, edit mode, profile/page change,
disconnect and scoped Finish are hard cleanup. They bypass HRD and cancel armed
SOR actions. A stale callback cannot release a newer activation. A legitimate
second owner can keep a shared output held after the first owner's delay ends.

## Activation delay and pulse syntax

### Per-command activation delay

```text
LT:1.0(D100)(HRD200),RT:1.0
```

RT activates immediately. LT activates 100 ms after the action source starts,
provided that source is still active. Once LT is pressed, leaving its eligible
TouchAim stage or lifting starts its 200 ms HRD tail. A lower Hold carried into
a higher stage keeps its original activation deadline and its held output.

Delays run in parallel. `LT:1.0(D100),RT:1.0(D100)` activates both at 100 ms;
`LT:1.0,RT:1.0(D100)` activates LT immediately and RT at 100 ms. Command order
does not create a sequence of waits. Modifier order does not change their meaning.

Leaving an immediate command's source before D expires cancels its pending press.
HRD cannot turn a canceled pending press into a new hold. Re-entry after that
cancellation starts a fresh delay. Hard cleanup cancels pending delays and live
outputs immediately, with stale callbacks unable to activate or release a newer
source. Other legitimate owners of the same output remain independent.

D combines with `(I)`, `(SOR)`, `(R...)`, HRD and existing trigger P syntax.
With R, D delays the first press, then the command follows its own R cadence.
With SOR, D delays the finite release shot after normal source release. The P
press duration begins when the delayed output actually activates. Global Turbo
waits for the command's initial D once, then keeps its normal repeat behavior;
HRD and explicit R commands retain their existing Turbo exclusions. Existing
finite Tap/Auto-Tap/ring action windows still bound their activations.

### Per-command repeat

```text
LT:1.0(I)(HRD200),RT:1.0(I)(R100)
```

This holds LT steadily while RT repeats. RT starts pressed immediately, releases
after 50 ms, and starts its next press at 100 ms, then 200 ms, and so on. Lifting
stops RT and leaves LT held for its configured extra 200 ms. With Hold Toggle,
the action stays active until unlatching. No global Turbo is required.

R controls each command's cadence independently. Global Turbo does not restart
it or shorten its presses; unrelated commands keep their existing behavior.
The default press duration is half the R interval, capped at 50 ms. Whole repeat
intervals from 2 to 600000 ms are accepted. Actual device/network timing remains
best effort, particularly at very short intervals.

An existing trigger P suffix can explicitly choose each press's duration:
`RT:1.0P0.03(R100)` uses 30 ms pressed and 70 ms released. The authored press must
be shorter than the repeat interval so a release interval remains.

Use a Hold mapping for continuous repetition on TouchAim, stick directions,
boosts and ring actions. TouchAim lower-stage Hold carryover keeps the same R
timer through higher stages and back. Leaving the eligible stage or direction
stops repetition. Existing finite Tap/Auto-Tap/native ring Repeat windows still
bound their individual activations; R does not convert those modes into latches.

R and HRD can be combined. On release, repetition stops immediately; HRD can
extend the final press only if it is currently ON. An OFF-phase release does
not reactivate an output. A normal TouchAim stage exit also starts this tail;
hard cleanup always stops both the timer and output immediately.

R repeats while held, so `(R100)(SOR)` on the same command is rejected. Separate
commands can repeat RT and arm an RT release shot independently. When those
commands use the same output, the release shot follows a 35 ms release gap.
If Button Aim's overall timing is Send on release, add `(I)` to the R command
to explicitly select held repetition. Repeating commands are limited to the
same reversible gamepad, trigger, keyboard, mouse-button and stick-macro outputs
as the other timing modifiers. Other legitimate held owners can mask a pulse;
R never forces their output to release.

### One finite trigger pulse

`P` remains part of the trigger command, before the modifiers:

```text
RT:1.0P0.3(SOR)
```

This emits one 300 ms trigger pulse on release. `P0.3` is the duration of one
pulse, not a repetition count or a total repeated-fire window. `(P0.3)` is not a
supported modifier. Existing latched/repeating pulse behavior remains separate.

## TouchAim editor organization

The dev editor uses inline expandable sections for aiming details, stages,
detection/sensors, click lock, saved setups, and appearance. Stage summaries
describe the current field values; they never apply or normalize settings.
Low/Medium/High retain their separate commands, Press/Hold choice, sensitivity,
confirmation, both latch flags, stay-on-across-touches toggle (with Keep holding
between touches), quick-rise requirement, and movement gate.
A stage with no commands can still change aim sensitivity.

**Expand all settings** reveals inactive fields for the selected mode as well,
including both fixed and growth thresholds and dormant click-lock options.
**Use compact view** restores contextual visibility. Section expansion changes
only presentation: the same widgets, validation, Save/Cancel paths, defaults,
and conditional formats remain in use. Library/calibration actions that save
before opening continue to do so. No new saved editor state is introduced.

## Sensitivity and confirmation

The main sensitivity slider is replaced by numeric text entry, accepting values
such as `0.001`, `0.137`, and `1.000` within the existing 0–5 range.

In Manual three-stage TouchAim, Aim-only, Low, Medium and High each have:

- **Stage aim sensitivity (optional):** an independent value on the same scale.
  Blank inherits the main sensitivity, including future edits to that value.
- **Keep this stage detected for (ms, optional confirmation):** the time the detected destination
  stage must remain steady before its payload transition and sensitivity apply.
  Blank or 0 preserves immediate entry; whole values up to 600000 are accepted.

While confirmation is pending, the confirmed stage stays active. A changed
candidate restarts confirmation; returning to the confirmed stage cancels it.
Stationary contact can finish its confirmation timer without a new MOVE event.
Sensitivity changes preserve the gesture's origin and movement session.

Confirmation belongs to the destination stage. Existing cumulative lower HOLDs
apply with the confirmed destination. When confirmation is enabled, skipped
intermediate PRESS stages do not fire. With every confirmation set to zero,
legacy crossed-stage PRESS behavior is preserved.

Manual and calibrated two-state modes retain their existing Aim/Shoot
sensitivities and entry/return confirmation settings. The new four-stage fields
are shown only for Manual three-stage mode.

## Click lock, latch, growth and quick rise

Dev only, Manual three-stage TouchAim. Every option is off by default (the
click-lock tap guard is on, but only works while click lock is enabled); a control
with none of them keeps the earlier code path unchanged.

- **Smoothing when easing off (optional):** applies only while the score falls.
  Blank keeps symmetric Score smoothing. A lower value lets readings rise fast and
  fall slowly.
- **Use growth from first touch:** the starting size is the average reading over
  the last third of the **Settle time** after touch-down. No level can start
  during the settle time. Low/Medium/High then turn on at the starting size plus
  their growth amounts; Hysteresis applies as before. Fixed and growth thresholds
  are saved separately. Compact view shows the active set; Expand all settings
  also shows the inactive set without converting or replacing either.
- **Require a quick squeeze (per stage):** a stage can start only after the unsmoothed
  reading, while at or above that stage's threshold, rose at least the set amount
  within the set window. Dropping below threshold minus hysteresis requires a new
  quick rise. A blocked stage caps the target at the highest allowed lower stage.
  With growth on, the landing never counts as a rise: readings from the settle
  time are dropped when the starting size is measured, so a rise counts only from
  the first reading after it. With fixed thresholds a fast landing still counts.
  The amount and growth are separate: from a resting finger the larger of the two
  decides, so an amount at or below the growth mainly sets how fast the end of the
  squeeze must be.
- **Only start when movement stays within (per stage, blank = off):** the stage can't start
  while the finger is more than the set distance (px) from where it was at any
  moment in the last set time (default 100 ms). A stage already on stays on and
  can still drop; when the finger stops, the stage can start without a new touch
  event. A quick rise seen while the start is blocked doesn't count, so a squeeze
  must be within the quick-rise window once the finger is still (a fast flatten at
  the start of a swipe can't bring the stage in when the swipe ends). Set it on
  every stage that shouldn't start during swipes (for example Medium and High,
  since High with Keep lower holds also holds Medium).
- **Latch until lift (per stage):** once the stage is reached for its own Enter
  Stage Confirmation time, its commands stay held until the finger lifts, even if
  the reading falls. A latchable stage confirms on its own timer even while a
  higher stage's longer confirmation is pending, so a quick squeeze can latch
  Medium while High (for example RT with 1000 ms confirmation) still requires the
  squeeze to be kept. The active level and stage sensitivity use the higher of the
  confirmed stage and the highest latched stage.
- **During click lock, latch until click lock is off (per stage):** while click
  lock is on, the stage latches and stays held across lifts until click lock turns
  off. Outside click lock this option does nothing by itself.
- **Stay on across touches (per stage):** each fresh squeeze into the stage, held
  for its own Enter Stage Confirmation time, turns it on or off, and it stays on
  across lifts and later touches until the next such squeeze. A squeeze is fresh
  after every touch-down (so a landing that already reaches the stage counts) and
  after the gated target falls below the stage (threshold minus hysteresis); a flip
  needs a new one, so holding a squeeze never flickers it, and relaxing then
  squeezing again in the same touch flips it back. Quick rise, can't-start-while-
  moving, growth, confirmation and the click-lock tap guard apply to these squeezes
  as to any stage start; a squeeze still waiting at lift, or when the lock engages,
  doesn't count. While on, the stage counts as latched (it and, with Keep lower
  holds, the stages below it stay active while touching). Turned off while still
  squeezed, its commands release at once and the active level steps down to the next
  lower stage (a toggle stage that is off is never the active level). Hysteresis comes from the finger's own level, so a
  toggle that is on doesn't lower the squeeze needed to turn it off. **Keep holding
  between touches** (default on) keeps the stage's commands held while lifted (lower
  stages carried by Keep lower holds still release at lift); off releases them at
  each lift and holds them again at the next touch-down. Latch until lift and the
  click-lock latch do nothing on a toggle stage. Click lock lock/unlock leaves
  toggles alone; edit mode, leaving the app, page changes, Release All and a
  cancelled touch turn every toggle off. The control tints in the top toggled
  stage's color and shows, for example, `HIGH ON`; turning on vibrates 25 ms and off
  15 ms.
  - **Turn off only at the start of a touch** (default off; **...squeeze within**,
    default 600 ms, 1-5000): while the stage is on, a squeeze turns it off only if
    the flip registers (after the tap guard and its confirmation) within that time
    of touch-down; later squeezes in the touch do nothing. Once the stage flips in a
    touch it isn't re-armed by relaxing, so it changes at most once per touch
    (turning on has no time limit). With the click-lock tap guard (180 ms) and a
    100 ms confirmation, the earliest off is about 280 ms after touch-down.
  - **Turn off by itself after not touching for** (seconds, blank or 0 = never,
    0.1-600): the countdown starts at a natural lift and stops at the next
    touch-down; when it runs out the stage turns off, its commands release if Keep
    holding kept them held, and it vibrates 15 ms. Each stage uses its own time.
  - **Turn back on if I keep squeezing for** (ms, blank or 0 = never, 1-5000): when
    a squeeze flips the stage off, a timer starts at that flip; if the gated target
    stays at or above the stage until it runs out, the stage flips back on (25 ms
    vibration) and its commands hold again. Relaxing below the stage, lifting, or a
    click-lock engage first keeps the turn-off; while the tap guard holds stages off
    it waits. Coming back on doesn't count as the touch's one change, so with Turn
    off only at the start of a touch it can't be turned off again in that touch.
    Turning on is always immediate. Each stage uses its own time.
- **Click lock:** ported from the touchpad's UR-style click lock. Tap (at most
  **Tap max time**, default 180 ms, and **Tap max movement**, default 20 px), touch
  again within the **Second-touch gap** (default 120 ms) and hold still for **Hold
  still to lock** (default 380 ms; 0 locks on the second touch-down). A clean tap
  unlocks; an unlock tap never primes a new lock and a 120 ms cooldown follows.
  Movement is the largest per-axis distance during the touch. The **Click lock
  command** accepts several commands and the same modifiers as stage payloads
  (releasable outputs only). With **Keep holding between touches** it stays held
  until unlock; without it the command is held only while touching and released
  at each lift (an unlock tap therefore holds it briefly before release). The
  control tints and shows `LOCK`; lock vibrates 25 ms and unlock 15 ms. Edit
  mode, leaving the app, page changes, Release All and a cancelled touch hard-
  release the lock and cancel pending tails.
- **Hold off stages during click-lock taps** (on by default; only active with
  click lock): no new stage starts while a still touch could still be a clean
  tap (until **Tap max time** passes or it moves more than **Tap max movement**),
  or while an armed second touch waits to lock. Confirmation and latch timing run
  underneath, so a squeeze already held when the tap time ends or the finger moves
  applies at once; a tap's lift discards it. Latches kept from earlier touches
  ("until click lock is off") stay held. When the lock engages, everything from
  that touch is discarded: growth starts a new settle from the lock moment and
  quick rise counts only later readings, so the press used to hold still is not
  ADS. Cost: a still, fresh touch can't start a stage before Tap max time.
- **Medium (ADS) growth while locked** (growth mode, blank = normal): replaces
  Medium growth while click lock is on, including the locking touch after it locks
  and every retouch. High never sits below it, so reaching High (with Keep lower
  holds) can't bring Medium in earlier.
- **Aim sensitivity while locked** (blank = normal, 0 to 5 like other
  sensitivities, for example 0.017): while click lock is on, every stage
  (Aim-only, Low, Medium, High) aims with this one value instead of the main and
  per-stage sensitivities. It switches the moment the lock engages, during the
  locking touch, without resetting the aim origin. After an unlock or hard release
  the next touch aims normally.

Latches, toggles and click lock use the reversible leased stage path, so every
stage command must be releasable while any of them is enabled. The click lock command is
an ALTERNATE lease: if it shares an output with a stage (for example RT), the
output stays held until both release it. `D` counts from lock-on, `R` repeats
while locked, `HRD`/`SOR` run at a normal unlock (or each lift in only-while-
touching mode), and hard release cancels them.

## Saved data and transport

Old layouts default to inherited sensitivities and zero new confirmations.
Full layouts, duplicate controls/pages, portable transfers, backups and reusable
manual profiles preserve the new settings. Profiles with new tuning or modifier
syntax require controller format 14, format 15 when R is stored, or format 16
when D is stored, or format 17 when U or Macro Mode is stored. Dev's click lock,
latch, stay-on-across-touches (including its touch-start and not-touching turn-off and turn-back-on settings), growth, quick-rise, can't-start-while-moving and easing-off options require format 19 and manual
TouchAim profile schema 7 (format 18 and schema 6 belong to the Wizard test build
and are rejected). Reusable libraries use conditional schema
versions so older apps reject unsupported features before silently dropping them.

Modifiers execute in Android. Receivers receive the existing plain commands;
no new Pico firmware or receiver command syntax is required. Source/build tests
do not establish physical phone feel, network timing, or game acceptance.

## October 25 verification and delivery

Before the final Turbo exclusion refinement, both Android variants passed 533 JVM
tests each, with no failures, errors or skips. After that final change, 76 focused
modifier, executor, TouchAim-stage, ring and scoped-ownership tests passed. Both
the Sideload Debug APK and Play Release AAB built successfully. Lint reported zero
errors in both variants (208 and 206 warnings respectively).

The signing-compatible `adb install -r` update succeeded on the Galaxy S22.
Two fresh pre-install snapshots matched, and all 127 app files remained
byte-identical after installation. The installed APK matched the delivered APK:
`32A3E7E04F644706B0D36846FF24CADE3A204364DF8BDBCD1A97CFB7E29F494C`.
The previous installed APK and read-only native app snapshots remain in the
separate local build records. No uninstall, clear-data command, connected Gradle
test, backup restore, automatic app launch or live game-input test was performed.

## October 30 repeat modifier verification and delivery

Both Android variants passed all 581 JVM tests with no failures, errors or skips.
Coverage includes independent repeat intervals, ON/OFF release, HRD, global Turbo,
same-output SOR, shared owners, canceled callbacks, directional reentry, TouchAim
Hold carryover and PRESS entry rules, ring ownership and profile compatibility.
The Sideload Debug APK and Play Release AAB built successfully. Lint reported zero
errors in both variants, with the existing 208 and 206 warnings respectively.

The signing-compatible `adb install -r` update succeeded on the Galaxy S22.
Two fresh pre-install snapshots matched, and all 127 app-data files remained
byte-identical after installation. The installed APK matched the tested APK:
`2C145B1964D991E5A597526A04C439C4C80F583077A9487797D4E309225F15B2`.
The working October 25 APK, native app snapshots and new delivery artifacts are
preserved in separate local build records. No uninstall, clear-data command,
connected Gradle test, backup restore, automatic app launch or live game-input
test was performed.

## November 2 Delay and TouchAim HRD verification and delivery

Both Android variants passed all 626 JVM tests with no failures, errors or skips.
The added checks cover parallel command delays, early release, pulse/repeat/Turbo
timing, HRD threshold exit and reentry, stale callbacks, shared owners, ring
reservations, directional sources and conditional profile/library versions.
The Sideload Debug APK and Play Release AAB built successfully. Lint reported
zero errors, with the existing 208 Sideload and 206 Play warnings.

The signing-compatible `adb install -r` update succeeded on the Galaxy S22.
Two fresh pre-install snapshots matched, and all 127 app-data files remained
byte-identical after installation. The installed APK matched the tested APK:
`9C378F407503FBA6D161B5C4384BA15D6DA4A8518A72BA5FB90B5CE264E28B3B`.
The previous working APK, native app snapshots and new delivery artifacts remain
in separate local build records. No uninstall, clear-data command, connected
Gradle test, backup restore, automatic app launch or live game-input test was
performed. Receiver command syntax and receiver executables are unchanged.

## November 6 Macro Mode and U verification and delivery

Both Android variants passed all 678 JVM tests with zero failures, errors or
skips. APK and AAB packaging passed. Lint reported zero errors (209 Sideload
warnings and 207 Play warnings, including one new translation warning for the
Macro Mode help text). The added tests cover finite U deadlines, macro tap
completion, Ctrl+Alt+Tab, simultaneous buttons, D origins, HRD reentry, SOR,
R/Turbo interactions, shared ownership, cleanup and profile compatibility.

The signing-compatible `adb install -r` succeeded. Both fresh pre-install
snapshots matched, and all 127 saved app-data files remained byte-identical
after installation. Installed APK SHA-256:
`478178571B1606AEC51A61900C127EFA2C5C7370832E0B48E32E01B7DDF20203`.
The previous APK and native app snapshots remain in separate local records.
No uninstall, data clearing, restore, connected tests, automatic app launch or
live game-input test was performed. Receiver files remain unchanged.
