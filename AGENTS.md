# AGENTS.md

## Project scope
- This repository is a multi-module Android project (`settings.gradle`) with:
  - `usbSerialForAndroid`: serial driver library (`com.android.library`, namespace `com.hoho.android.usbserial`)
  - `usbSerialExamples`: sample app that depends on the library (`com.android.application`, namespace `com.hoho.android.usbserial.examples`)
- Primary code to change for protocol/driver behavior is under `usbSerialForAndroid/src/main/java/com/hoho/android/usbserial/driver`.
- App-level usage patterns and UI flows live in `usbSerialExamples/src/main/java/com/hoho/android/usbserial/examples`.

## Build and environment
- Follow `README.md`: use JDK 21 for local Gradle runs (Gradle daemon criteria expects Java 21).
- Main local validation command used by CI workflow is:
  - `./gradlew assembleDebug`
- Library publishing task used by JitPack config (`jitpack.yml`):
  - `./gradlew :usbSerialForAndroid:publishToMavenLocal`
- Repositories are declared at root (`build.gradle`): `mavenCentral()` and `google()`.

## Testing workflow in this repo
- Unit tests: `usbSerialForAndroid/src/test/...` (example: `FtdiSerialDriverTest.java`).
- Instrumented/device tests: `usbSerialForAndroid/src/androidTest/...`.
- The library module sets instrumentation args for RFC2217 host defaults in `usbSerialForAndroid/build.gradle` (`rfc2217_server_host`, `rfc2217_server_nonstandard_baudrates`).
- Coverage flavor matrix exists in `usbSerialForAndroid/coverage.gradle` but is not enabled by default (`//apply from: 'coverage.gradle'` is commented in `usbSerialForAndroid/build.gradle`).

## Code conventions visible in this codebase
- Driver implementations follow the shared port base class pattern:
  - Extend `CommonUsbSerialPort` in `usbSerialForAndroid/src/main/java/com/hoho/android/usbserial/driver`.
  - Keep read/write behavior compatible with the existing `UsbSerialPort` interface contract.
- Device probing conventions:
  - Default probing through `UsbSerialProber.getDefaultProber()`.
  - Custom VID/PID mapping through `ProbeTable` (documented in `README.md`, "Probing for Unrecognized Devices").
- Example app integration conventions:
  - `usbSerialExamples` references the library via `implementation project(':usbSerialForAndroid')`.
  - USB attach handling pattern and `device_filter.xml` usage are documented in `README.md` and implemented in example app sources.

## Dependency and compatibility notes
- `usbSerialForAndroid` keeps `minSdkVersion 17`; `usbSerialExamples` keeps `minSdkVersion 23`.
- Both modules currently compile/target SDK 35.
- `usbSerialExamples/build.gradle` contains an explicit exclusion for duplicate `androidx.graphics.shapes.R`; preserve this unless dependency graph changes.
- Library consumer ProGuard keep-rules are in `usbSerialForAndroid/proguard-rules.pro`.

## Change guidance for agents
- Prefer minimal edits in the module where behavior belongs:
  - Driver/protocol logic -> `usbSerialForAndroid`
  - Demo UX / manual testing helpers -> `usbSerialExamples`
- When adding support for a new serial chip or VID/PID combination, update both:
  - Driver/prober logic in `usbSerialForAndroid/src/main/java/com/hoho/android/usbserial/driver`
  - Usage or validation paths (tests and/or sample app paths) that mirror existing chip-specific patterns.
- Do not remove or "simplify" RFC2217 and device-flavor test hooks unless explicitly requested; they are used for hardware-oriented validation in this repo.

