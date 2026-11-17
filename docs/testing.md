# BiteReal testing strategy

## Local checks

Run the unit tests and lint:

```bash
./gradlew testDebugUnitTest lintDebug
```

Run the Compose instrumented smoke tests on an emulator or connected device:

```bash
./gradlew connectedDebugAndroidTest
```

Build the release bundle:

```bash
./gradlew bundleRelease
```

## Test coverage

- `app/src/test`: fast JVM tests for models and business logic.
- `app/src/androidTest`: device-level Compose behavior and smoke tests.
- `BiteRealSmokeTest`: validates the guest authentication flow, feed entry, and navigation to create-post.

The project does not use Playwright because it is a native Android app with no browser runtime. Compose semantics provide stable, accessibility-oriented selectors for equivalent end-to-end coverage.

## CI

GitHub Actions runs formatting, unit tests, lint, an API 35 emulator smoke test, and debug/release artifact builds. Add the four `BITEREAL_RELEASE_*` repository secrets to sign the release bundle with the protected upload key.

## Release test data

CI creates a temporary Firebase configuration only when `app/google-services.json` is absent. Production tests must use a separate Firebase project and must never run against production data.