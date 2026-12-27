# Nodroid

[Project goal](GOAL.md) · [OS architecture and updates](docs/platform.md) · [Device tests](tests/README.md)

Nodroid explores an Android OS that people can improve by describing what they want. The first working prototype, **Nodroid Search**, lets the owner change how apps rank, inspect the effect, and undo the change. It runs as an ordinary Android app. No system image is available yet.

## Try it

Open Nodroid Search, tap **Try example**, then **Preview**. Compare the first five results. Choose **Apply change** or **Cancel**. Close and reopen the app, then tap **Undo** to restore the previous ranking. You can also search for and launch apps directly.

The offline planner accepts a small set of English requests. Use the names displayed on your device.

- `Put Camera first` promotes Camera whenever it matches.
- `Show Camera first when I type ca` only affects the exact search `ca`.
- `Prefer Firefox for fi` leaves other searches alone.

A query-specific preference takes priority over the default. Up to 32 preferences can be saved, with one level of undo. The app ranks matching labels in its own search results. It does not replace the system launcher.

## How it works

Android runs the planner as an isolated service. It receives a snapshot of the launchable app labels, the request, and the current ranking rules. It builds a candidate rule set and checks ordering, serialization, duplicate handling, and the empty catalog. Only the foreground app can persist an approved result. The APK requests no permissions and works offline.

This proves the rule-change part of the [first milestone](GOAL.md#first-milestone). Generating source patches from open-ended requests, rebuilding them on a separate worker, and deploying signed OS updates remain future work.

## Build and test

On Linux, install JDK 17 or 21, Android SDK Platform 35, Build Tools 35.0.0 and platform-tools. Set `ANDROID_HOME` to your SDK directory. The following commands use only installed tools.

```sh
scripts/test
scripts/build
scripts/benchmark
```

The build produces `build/nodroid.apk` and verifies its signature. The local test key lives at `build/debug.keystore`. Keep it to upgrade your own test install. Separate checkouts and CI jobs generate different keys.

Install on a chosen Android 8+ test device with USB debugging enabled. Replace the serial with one from `adb devices`.

```sh
adb -s emulator-5554 install -r build/nodroid.apk
scripts/benchmark emulator-5554
```

The [acceptance test](tests/README.md) runs on a disposable emulator. GitHub Actions runs the JVM checks, records paired timings, and builds a test APK on every push and pull request.
