# SimpleList

SimpleList is an offline Android app for notes and checklists. It uses Kotlin,
Jetpack Compose, Material 3 and Navigation 3. Room stores the notes and DataStore
stores appearance preferences. See [ROADMAP.md](ROADMAP.md) for the plan.

## Development

Use Android Studio with a recent Gradle JDK (JDK 21 or 25) and Android SDK
Platform 37.2. The project includes the Gradle wrapper. Debug builds run
without Firebase configuration, an account, or release signing credentials.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

With a test device or emulator connected, run the instrumented tests with
`./gradlew :app:connectedDebugAndroidTest`. Use a clean test device for
development. The new data model will not import data from the prototype.

## Android CI

Pushes to `master` and `modernization`, pull requests and manual runs build the
debug APK and unsigned release bundle, run lint for both variants and execute
the test suite. Room, DataStore and Compose tests run on a clean Gradle-managed
Pixel 2 (API 35). To run the same checks locally with virtualization enabled, use

```sh
./gradlew :app:assembleDebug :app:bundleRelease :app:lintDebug :app:lintRelease :app:testDebugUnitTest
./gradlew :app:pixel2api35DebugAndroidTest
```

GitHub Actions keeps the debug APK and reports for seven days. The workflow
does not use release credentials or publish to Google Play.

The pre-modernization code is available locally under the Git tag `legacy-1.0`.
