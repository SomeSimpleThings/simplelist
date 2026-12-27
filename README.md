# SimpleList

A local Android app for notes and checklists. The original Java and XML screens
are being replaced incrementally. See [ROADMAP.md](ROADMAP.md) for the plan.

## Development

Use Android Studio with a recent Gradle JDK (JDK 21 or 25) and Android SDK
Platform 37.2. The project includes the Gradle wrapper. Debug builds run
without Firebase configuration, an account, or release signing credentials.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
```

With a test device or emulator connected, run the instrumented tests with
`./gradlew :app:connectedDebugAndroidTest`. Use a clean test device for
development. The new data model will not import data from the prototype.

The pre-modernization code is available locally under the Git tag `legacy-1.0`.
