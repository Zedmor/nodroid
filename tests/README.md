# Device acceptance test

Use a disposable, unlocked Android emulator with a fresh install of Nodroid Search and at least two other launchable apps. Keep its screen on and complete or dismiss any first-run keyboard prompts. The test taps controls, types a request, changes a preference and force-stops Nodroid several times. It never clears app data. A failed run may leave the test preference applied.

Run from the repository root with Python 3.8+ and Android platform tools. Specify the serial from `adb devices` explicitly. Set `ADB` or pass `--adb` if the executable is outside your path.

```sh
python3 tests/device.py emulator-5554
```

The test uses Android UI Automator and the same controls as a user. It checks that an unsupported request shows an error, compares the preview against actual installed apps, cancels once, accepts the repeated proposal, restarts the app, and verifies that undo also survives a restart.

The test leaves the emulator's network settings alone. For an offline run, disconnect networking before starting the test. The script prints the names of the first two test apps, so use a synthetic test environment.
