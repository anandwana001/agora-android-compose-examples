# Development Guide

This guide covers day-to-day commands, conventions, and the process for adding or modifying samples.

## Common Commands

```bash
./gradlew assembleDebug
./gradlew installDebug
./gradlew test
./gradlew connectedAndroidTest
```

Use `assembleDebug` before opening a pull request or pushing a meaningful change.

## Code Style

- Kotlin code uses the official Kotlin style.
- UI is Jetpack Compose only.
- Do not add XML layouts, Fragments, or ViewBinding.
- Prefer existing shared Composables from `ui/common`.
- Keep each sample focused on one feature or closely related group of APIs.

## RtcEngine Lifecycle Rules

Each sample that creates an `RtcEngine` should:

- Create the engine in `remember`.
- Use `DisposableEffect(lifecycleOwner)` for cleanup.
- Call `leaveChannel()` before `RtcEngine.destroy()`.
- Stop previews, media players, screen capture, relays, or custom sources before destroying the engine when the sample starts them.

Do not use `DisposableEffect(Unit)` for SDK cleanup. The lifecycle owner key makes back navigation and configuration changes more predictable.

## Runtime Permissions

Use `rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions())` for runtime permissions.

Typical permission sets:

- Audio-only sample: `RECORD_AUDIO`.
- Video sample: `RECORD_AUDIO` and `CAMERA`.
- Screen sharing: screen capture flow plus audio/video permissions as required.

Only join or start publishing after required permissions are granted.

## Add a New Sample

1. Create a new file in:

   ```text
   app/src/main/java/io/agora/api/example/compose/samples/
   ```

2. Implement a public sample Composable:

   ```kotlin
   @Composable
   fun YourSample() {
       // SDK setup, permissions, state, and UI
   }
   ```

3. Add a string resource in `app/src/main/res/values/strings.xml`:

   ```xml
   <string name="example_your_sample">Your Sample</string>
   ```

4. Register it in `Examples.kt`:

   ```kotlin
   Example(R.string.example_your_sample) { YourSample() }
   ```

5. Add it to the correct section in `docs/SAMPLES.md`.

6. Build:

   ```bash
   ./gradlew assembleDebug
   ```

## Modify an Existing Sample

When updating a sample, check:

- Join and leave behavior.
- Permission request path.
- Rotation behavior for saved UI state.
- Back navigation cleanup.
- Remote user state updates.
- Any matching documentation row in `docs/SAMPLES.md`.

## Dependency Updates

Versions are centralized in `gradle/libs.versions.toml`, except the Agora RTC SDK version, which is stored in `gradle.properties` as:

```properties
rtc_sdk_version=4.6.3
```

After updating dependencies:

1. Run `./gradlew assembleDebug`.
2. Test at least one audio sample and one video sample.
3. Update `docs/SETUP.md` if the documented version table changes.

## Release Builds

Release builds enable minification and resource shrinking:

```kotlin
release {
    isMinifyEnabled = true
    isShrinkResources = true
}
```

The repository does not store signing credentials. Configure release signing in your local environment or CI/CD system.

## What Not To Commit

Do not commit:

- `local.properties`
- `.gradle/`
- `.idea/`
- `build/`
- `app/build/`
- Keystores or `*.key`
- Generated APK/AAB files
- Real App Certificates or tokens
