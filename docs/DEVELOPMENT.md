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
- Keep UI implementation in Jetpack Compose.
- Prefer existing shared Composables from `ui/common`.
- Keep each sample focused on one feature or closely related group of APIs.

## RtcEngine Lifecycle Rules

Each sample that creates an `RtcEngine` should:

- Create the engine in `remember`.
- Use `DisposableEffect(lifecycleOwner)` for cleanup.
- Call `leaveChannel()` before `RtcEngine.destroy()`.
- Stop previews, media players, screen capture, relays, or custom sources before destroying the engine when the sample starts them.

Do not use `DisposableEffect(Unit)` for SDK cleanup. The lifecycle owner key makes back navigation and configuration changes more predictable.

## Chat SDK Lifecycle Rules

Samples that use `ChatClient` should:

- Initialize the SDK once before login.
- Log in before sending messages, creating groups, subscribing to presence, or sending typing signals.
- Use `ChatMessage.ChatType.Chat` for direct 1:1 chat.
- Use `ChatMessage.ChatType.GroupChat` for group chat.
- Use `ChatMessage.createGifImageMessage` for GIF image messages and handle received GIFs as image bodies with `ImageMessageBody.isGif()`.
- Treat typing as an online-only realtime signal.
- Deduplicate incoming messages by message ID.
- Mutate Compose state only from the UI coroutine scope.
- Remove message, connection, and presence listeners when the screen leaves composition.
- Use backend-issued Chat tokens for production users.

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

For Chat samples, also check:

- Login/logout behavior.
- Direct and group message delivery.
- Offline message sync after the receiver logs in.
- Typing expiry.
- Presence updates.
- Reaction callbacks.
- Chat user/token configuration and logs.

## Dependency Updates

Versions are centralized in `gradle/libs.versions.toml`, except the Agora RTC SDK version, which is stored in `gradle.properties` as:

```properties
rtc_sdk_version=4.7.0
```

After updating dependencies:

1. Run `./gradlew assembleDebug`.
2. Test at least one audio sample and one video sample.
3. Update `docs/SETUP.md` if the documented version table changes.

If updating Chat SDK dependencies, test the Chat 1:1 flow in `docs/SAMPLES.md` and update the Chat SDK version in `docs/SETUP.md`.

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
