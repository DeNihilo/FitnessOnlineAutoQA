# Android exercise regression

JUnit 5, Java 17, Appium 3 and UiAutomator2. See README_ANDROID.md for installation.
Run one server with a free system port 8251. Keep the device unlocked. Confirm the
test profile, English UI, kg, active subscription and notification permission.
Use a dedicated phone without personal notifications. Store evidence outside Git.
There is no reset, install, downgrade, registration or account deletion.

```bash
appium -a 127.0.0.1 -p 4749 --log-level warn
```

In a second terminal at the repository root:

```bash
adb devices -l
read -r FO_DEVICE
read -r FO_COURSE
export FO_DEVICE FO_COURSE
export FO_OUTPUT="$(mktemp -d)"
./mvnw test-compile
./mvnw test -Dskip.mobile.tests=false -Dtest=ExerciseRegression
./mvnw test -Dskip.mobile.tests=false '-Dtest=ExerciseRegression#g04Stop'
```

Enter the selected adb serial and the exact unique temporary course title when prompted.
Require the token R24 in the title. Start at the Workouts **days list** for this
course. Confirm no workout is active. Only use disposable data you created for this run.
The class is selected explicitly and does not match the Android profile or Unit checks.
Expect assertions to fail on affected builds. Check each failure against the corresponding
screenshots and recordings under FO_OUTPUT. A failure during setup is not a product result.

## Fixture

Create three new days in this order.

* R24A — Barbell squats 3×10 with rest 1:00, Air squats 3×20,
  Plank and Elbow side plank each 3×20 seconds. Leave working weights unset.
* R24B — Smith machine horizontal bench press followed by Plié dumbbell squat,
  linked, pyramid 12/10/8/6. Enable rest on the first exercise.
* R24C — Barbell squats then Narrow stance hack squat, linked. First exercise
  pyramid 12/10/8/6, explicitly disable No rest and save 2:00. Check the link
  visually after saving. The line's accessibility description also appears when unlinked.

The suite reuses WorkoutExecutionPage for weight, repetitions and set submission.
AndroidCustomWorkoutTest asserts workout totals. AndroidWorkoutDayEditAndDeleteTest
covers day editing. AndroidPreMadeWorkoutSelectionTest covers selection. None assert
these specific outcomes. LiveChecks for F03, F06 and F09 addresses suggestions,
unit changes and a different sheet. F07 checks stored observations. Neither source verifies a current three-field draft.

## Prepared checkpoints

Run a checkpoint alone on a disposable device. Prepare the indicated state manually.
Set FO_PREPARED to the exact method name and FO_MARKER to an exact, visible label
identifying the prepared state. Verify account and course before leaving the days
screen. The marker is an additional screen check, it cannot authenticate an account.
Variables in the table use the FO_ prefix. An absent fixture produces a JUnit skip.
Return the device to its initial network and close only the workout you created, even
after a failed assertion. The tests never toggle connectivity or install APKs.

```bash
export FO_PREPARED=g06Reconnect FO_MARKER='Barbell squats'
read -r FO_TOTAL
read -r FO_ROW21
read -r FO_OLDEST
export FO_TOTAL FO_ROW21 FO_OLDEST
./mvnw test -Dskip.mobile.tests=false "-Dtest=ExerciseRegression#$FO_PREPARED"
unset FO_PREPARED FO_MARKER FO_TOTAL FO_ROW21 FO_OLDEST
```

All methods below are new in tests.android.ExerciseRegression. Coverage describes the
assertion scope independently of execution status. Prepared methods are partial unless
specified. Verify English strings against the build when supplying parameters.

|Case|Method|Setup and remaining manual checks|
|---|---|---|
|5|g05EditPage|Prepare fresh first page with unique values, EDIT_SET visible, EDIT_RESULT after WEIGHT change, TOTAL, ROW21, OLDEST from a separate session. Verify no prefetch.|
|6|g06Reconnect|Cache only page one, block app traffic, reopen, restore on same screen. Provide TOTAL (>21 unique rows), ROW21 and OLDEST from a separate session. Verify traffic externally. Start at the top of the card.|
|7|g07Offline|Separate clean install, first open offline. Add one FRESH row, restore, supply RESTORED_MS epoch and OLDEST. Both must fit viewport. Confirm server sync separately.|
|8|g08Loading|Throttle app only. Position above next page with ROW21 not visible. Inspect video during verified transfer for bottom spinner.|
|11|g11Upgrade|Capture Side 2 and versions before and after real in-place update. Supply OLD_VERSION and NEW_VERSION. Reopen same exercise.|
|12|g12Upgrade|Upgrade during five-minute rest. Supply same version parameters and END_MS epoch. Confirm day identity separately.|
|17|g17Restart|Final day with a set. Supply RESTART label and FINISH_PROMPT. Checks first dialog and cancellation. Verify report and subsequent reset dialog manually.|
|18|g18Warning|Clean install, first entry in dedicated workout. Supply exact WARNING text. Review prompt action before running.|
|23|g23Restart|Record confirmation, process survival and results manually on expendable program. Reopen days with PROGRAM, PREVIOUS_PROGRESS and RESET_PROGRESS. Checks visible progress only.|
|19|g19History|Start at the older custom course days list. Supply MARKER, visible previous DATE, unique EXERCISE and GROUP. No history changes.|
|AW-04|aw04Replacement|After a real replacement without reps or pyramid compare MASTER_PERCENT with the displayed value.|
|AW-05|aw05Access|Prepare a paid trainer template and specify DAY to check for access.|
|F13|f13Switch|On a low-end phone prepare transition FROM exercise TO exercise. Verify hardware eligibility.|
|AW-15|aw15Reset|After resetting the day and then the whole disposable course reopen DAY. Compare master manually.|
|AW-16|aw16Atomic|After a genuine recalculation failure supply ERROR_TEXT, NEW_SET, OLD_SET, OLD_COUNT. Checks atomic UI state, not server persistence.|
|AW-17|aw17Duplicate|After interruption supply END_NOTIFICATION. Checks simultaneous visible duplicates only, verify sequential arrivals externally.|
|AW-18|aw18Rapid|Use an active dedicated plank workout. Five timed cycles, review latency manually.|
|F18|f18MissingCourse|After an edit with missing local course supply ERROR_TEXT, OLD_SET and EDITED_SET. Checks consistency if an error is returned.|
|Slow deletion|slowDelete|After deleting DELETED on slow network supply CONTROL and SYNC_COMPLETE. Confirm synchronization externally.|
|Offline sheet|offlineSheet|Open sheet, isolate app traffic, supply ERROR_TEXT and ORIGINAL rest. Restore connectivity manually.|

These observations do not establish that a hypothesis is a bug. For server, upgrade
and connectivity cases use a separate controlled environment. Do not clear the primary
installation or change shared connectivity. Confirm the original and new builds and
the app's actual loss and recovery of traffic independently.

## Main suite

|Case|Method|Scope after preparation|
|---|---|---|
|1|g01Cancel|Both records after reopening. Set FO_CONTROL_SET and FO_CONTROL_TIME to the exact visible text of a disposable row from this run. Keep both records visible, with no matching 41 × 3 or modified row beforehand.|
|2 information, chart, bottom tab|g02Info, g02Chart, g02Tab|All fields, separate drafts. Chart needs history.|
|3|g03Rest|Both fields and persisted rest. Alternates 1:00 and 2:00. Repeat once to restore the initial value.|
|4 stop, expiration|g04Stop, g04Zero|Two 20 second starts with a draft of 5. Check recorded frames against the printed device intervals.|
|9|g09Switch|Side after completing one countdown and interrupting the neighboring timer.|
|10|g10Label|Partial when the app adds the set automatically. Stop rest and verify the next start. A pre-save label cannot be assumed in automatic mode.|
|13|g13Report|Today's last entry before and after, results screen, both days and count delta. Use empty day A, calendar tutorial dismissed, at least two earlier entries.|
|14|g14Back|Actual notification during rest, opened exercise, day after system Back. Check the advertised name if auto-switch changed the target.|
|15|g15Target|Exercise 2, then 1. After rest remove the unique 17 rep row from exercise 2. Compare notification and destination. Use no other Air squats today.|
|16|g16Phases|Partial. Notification contents and control row. Compare bar semantics, header time and feature flag manually.|
|20|g20Dot|Check literal dot, count and reopened history. Inspect validation message and keyboard locale separately.|
|21|g21Average|Timed 6 and 14 seconds, visible field and history. Review rounding if measured times differ.|
|22|g22Quick|Device uptime covers both taps. Require less than a second and one recorded second in the input.|
|24|g24Pyramid|Partial. Checks pyramid, first position, 2:00 and Rest twice. Verify the actual link and saved picker state manually.|

For case 5, seedHistory is an optional prepared test. Start a dedicated Barbell squats
workout with a high enough set target, rest off, and no existing sets in the test range.
Set SEED_KG and SEED_COUNT. Close that workout, record the reference list separately
and start a new session before testing pagination. Do not warm later pages in that session.

## Isolation, order and cleanup

Run prepared checkpoints **separately**. Unset FO_PREPARED for the regular suite.
Use an account and a unique R24 course reserved for this run. Keep credentials, actual
device identifiers, fixture labels and output outside the checkout. The driver connects
to the running app with noReset and verifies the visible course and three day names.
A prepared checkpoint starts on the operator-selected screen instead. For migration
checks supply FIRST_INSTALL from the original package's firstInstallTime as well.
For case 1 capture the control after creating a disposable row. Supply FO_CONTROL_SET
and FO_CONTROL_TIME, then use the single-method command. Never select another user's row.
For case 5 the edited row must be visible without paging past the initial results.
Enter FO_WEIGHT as the new numeric weight. FO_EDIT_RESULT must be the full formatted row.

The regular sequence expects isolated data. Recreate the initial day state if an earlier
case changed its preconditions. For repeat runs allow the repeat-workout confirmation.
Use aw15Cycle only with FO_PREPARED=aw15Cycle, FO_MARKER=R24A and FO_RESET_COURSE
equal to the exact temporary course. This resets its day A and then the whole course.
Never supply a shared or existing course. Start with progress on A and another day.
Compare the before, dayReset and courseReset screenshots. A percentage comparison
between versions requires a second, matching baseline.

The session checks for a workout it started and finishes it when the day is identifiable.
If a system dialog, notification shade, driver failure or changed navigation prevents
cleanup, return to that same test day and finish only that workout. Verify no active
timer remains. Check the evidence before removing the disposable course through its
editor. Restore the original selection. Prepared checkpoints that start in a workout
do not assume that they own it. The operator closes those workouts. No reset of app
data or bulk deletion of history is performed.

## Coverage boundaries and build

Automated after setup: 1, all three routes in 2, 3, 4 (stop and expiry), 5, 9,
13, 14, 15, 19, 20, 21 and 22. Video timing, the validation copy in 20, and
any disputed product requirements need review even where data assertions are automated.
10, 16 and 24 retain the manual checks above. 6–8, 11–12, 17–18 and 23 are
partial prepared checks. There is no automated traffic shaping, replacement of app
installations, migration or confirmation of a ready-made program reset. The eight
hypotheses and two old issues have partial checkpoints, not standalone environment setup.
Use the logs and actual Surefire counts to distinguish a skip from an executed scenario.

The device-free build uses the same command as Unit checks:

```bash
./mvnw test -Dskip.mobile.tests=false -Dtest=FeedPostLocatorTest,DeviceQuarantineTest,CleanupRecoveryTest,PasswordManagerPromptLocatorTest,AutoWeightContractTest
```
