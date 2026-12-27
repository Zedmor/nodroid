# From a search prototype to a phone OS

## Current boundary

The current APK exercises app discovery, search, a restricted offline planner, isolated validation, explicit approval, and one-step undo. The only thing it installs on approval is a versioned ranking rule in private app storage. No model credentials, microphone access, remote analytics, system privileges, or background updates are involved.

## Android integration

Preserve the Linux kernel, hardware interfaces, Android Runtime (ART), application APIs, permissions, and app sandbox. Replace the user experience incrementally. For a source build, place this checkout under `packages/apps/Nodroid`, add `PRODUCT_PACKAGES += NodroidSearch` to the target product, and build `m NodroidSearch` after selecting the target. The proposed [Soong module](../Android.bp) uses public SDK APIs without privileged permissions. It still needs verification in a full Android build tree.

Candidate bases share a test plan. Boot an emulator, run the search test, recover from a failed update, and then test calling, camera, audio routes, suspend, battery, and required third-party apps on the chosen device.

| Base | Reason to evaluate | Check before committing |
| --- | --- | --- |
| [AOSP](https://source.android.com/docs/core/architecture) | Direct framework development and virtual device testing | Current device support, vendor libraries and update maintenance |
| [GrapheneOS](https://grapheneos.org/build) | Pixel release tooling and optional sandboxed Google Play | Device support tier, downstream maintenance and compatibility with the security model |
| [LineageOS](https://wiki.lineageos.org/devices/) | Device integration across vendors | Exact model support and maintenance of the selected branch |

For physical development, verify that the exact device permits OEM unlocking. SIM unlock alone is insufficient. Unlocking wipes the phone. As of December 2026, [GrapheneOS lists](https://grapheneos.org/faq#supported-devices) Pixel 10 Pro XL (`mustang`) as production supported and Pixel 11 Pro XL (`kodiak`) as experimental. These are upstream capabilities. Nodroid has not been flashed to either. Never relock a bootloader against an unverified build.

For native services, evaluate Rust with [AIDL and Binder](https://source.android.com/docs/core/architecture/aidl/aidl-backends). Keep the existing [ART execution environment](https://source.android.com/docs/core/runtime/jit-compiler) for ordinary apps. Choose rewrites using profiles from the actual device. A faster ranking loop alone cannot fix a stalled layout or an overloaded graphics pipeline.

## Update policy to implement

| Change | Activation | Recovery |
| --- | --- | --- |
| Constrained rules, layout and preferences | Validate, preview, swap locally | Keep the previous known working configuration |
| App or independent service | Signed package and process restart when idle | Preserve compatible state and prepare a signed corrective version |
| Selected Android system modules | Follow [Mainline](https://source.android.com/docs/core/ota/modular-system) compatibility and reboot requirements | Test atomic installation and module rollback |
| Framework, kernel and firmware | Signed, device-specific [Virtual A/B](https://source.android.com/docs/core/ota/virtual_ab) update, staged in the background and activated at reboot | Verify fallback on boot failure before marking the new slot successful. Prepare forward fixes after snapshot merge or rollback-index changes |

Keep an independent release signer and recovery path. A worker can propose code and run tests. It cannot sign a privileged release, change its own permissions, disable verification, or install its proposal without the owner's policy allowing that action. Pause deployments during calls, low battery, or thermal stress. Keep security patches independent of personal experiments.

## Performance feedback

The current paired benchmark replays eight query patterns over 250 synthetic labels. Each run warms up for 400 pairs, measures 2,000 pairs, alternates order, and fails on a single ordering mismatch. The reference path sorts each time. The candidate precomputes a sorted, normalized index. Run `scripts/benchmark` for JVM data or `scripts/benchmark SERIAL` to execute the same workload through Android's runtime. The latter temporarily stages a read-only test JAR via ADB and removes it on exit.

One Android 15 x86_64 emulator run measured p50 of 97.5 µs versus 5.2 µs and p95 of 305.1 µs versus 36.0 µs. This excludes index creation, rendering, IPC, app startup and power. Compare within a run. Do not extrapolate emulator timings to a phone.

Next, measure input-to-visible-result latency and missed frames. With the owner's consent, collect bounded local histograms and short traces of reproducible problems. Export only reviewed, minimized data to a remote worker. Keep app names, queries, raw audio, and personal history local by default. Reproduce on a synthetic workload, compare against the installed version, and return a patch, evidence and recovery plan. Reject regressions in correctness, energy or sustained responsiveness. Confirm meaningful changes on hardware before rolling out.

For voice, compare streaming recognition plus speech synthesis with a speech-to-speech model. Measure end-of-speech to first audible reply, interruption delay, word accuracy, peak RAM, battery loss and thermal throttling at the start and end of a 30-minute session. Repeat offline in quiet and noisy conditions and with Bluetooth. Check accelerator availability on the custom image. Keep microphone activity visible and under direct user control.
