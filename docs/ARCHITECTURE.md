# Architecture

This project is a Compose-first version of the Agora API example app. It avoids XML layouts, Fragments, and ViewBinding. Each sample is a standalone Composable screen that creates its own `RtcEngine`, joins or controls a channel, and releases resources when the screen leaves composition.

## Directory Layout

```text
app/src/main/java/io/agora/api/example/compose/
├── APIExampleApp.kt
├── MainActivity.kt
├── NavGraph.kt
├── data/
│   └── SettingPreferences.kt
├── model/
│   ├── Components.kt
│   └── Examples.kt
├── samples/
│   ├── JoinChannelVideo.kt
│   ├── JoinChannelAudio.kt
│   └── ...
├── ui/
│   ├── common/
│   ├── example/
│   ├── home/
│   ├── settings/
│   └── theme/
└── utils/
    ├── AgoraConfig.java
    ├── TokenUtils.java
    └── media/render helpers
```

## App Flow

1. `MainActivity` hosts the Compose app.
2. `APIExampleApp` applies the app theme and calls `NavGraph`.
3. `NavGraph` starts on the home route.
4. `Home` renders the registered components from `Components`.
5. Selecting an example navigates by component ID and example index.
6. `Example` renders the selected sample Composable.

## Example Registration

Examples are registered manually in `app/src/main/java/io/agora/api/example/compose/model/Examples.kt`.

```kotlin
val BasicExampleList = listOf(
    Example(R.string.example_join_channel_video_token) { JoinChannelVideoToken() },
    Example(R.string.example_join_channel_video) { JoinChannelVideo() },
    Example(R.string.example_join_channel_audio) { JoinChannelAudio() }
)
```

The display name comes from `app/src/main/res/values/strings.xml`. The list position is the display order on the home screen.

Components are grouped in `Components.kt`:

```kotlin
val Components = listOf(
    basicComponent,
    advanceComponent
)
```

## Sample Screen Pattern

Most sample screens follow this structure:

1. Read `LocalContext` and `LocalLifecycleOwner`.
2. Hold UI/session state with `rememberSaveable`.
3. Create `RtcEngine` inside `remember`.
4. Request runtime permissions with `rememberLauncherForActivityResult`.
5. Join or control the channel after permissions are granted.
6. Release the SDK in `DisposableEffect(lifecycleOwner)`.

The important lifecycle pattern is:

```kotlin
DisposableEffect(lifecycleOwner) {
    onDispose {
        rtcEngine.leaveChannel()
        RtcEngine.destroy()
    }
}
```

Always leave the channel before destroying the engine.

## State Guidelines

Use `rememberSaveable` for primitive UI and session state that should survive rotation:

- Channel name.
- Join state.
- UID values.
- Selected options.
- Visible local/remote user lists.

Use `remember` for SDK objects and helpers that are not serializable:

- `RtcEngine`.
- `IRtcEngineEventHandler`.
- Media player/source helper classes.
- File readers and render helpers.

## Settings

The Settings screen writes values into `SettingPreferences`, an in-memory object used by the samples:

- Video dimensions.
- Frame rate.
- Orientation mode.
- Agora area code.

Samples read these values when configuring `RtcEngineConfig` and `VideoEncoderConfiguration`.

## Permissions

Permissions are declared in `AndroidManifest.xml` and requested at runtime by sample screens as needed.

Common permissions include:

- `CAMERA`
- `RECORD_AUDIO`
- `INTERNET`
- `MODIFY_AUDIO_SETTINGS`
- `BLUETOOTH_CONNECT`
- `FOREGROUND_SERVICE`

Video samples request camera and microphone permissions. Audio-only samples request microphone permission.

## Token Flow

`AgoraConfig.java` exposes `BuildConfig.AGORA_APP_ID` and `BuildConfig.AGORA_APP_CERT`.

`TokenUtils.java` supports demo token generation when an App Certificate is configured. This helper is convenient for local examples, but production apps should generate tokens on a backend service.

## Local SDK Override

`app/build.gradle.kts` checks for `../../sdk`. If the folder exists, local `.jar` and `.aar` files are used. Otherwise, the project downloads Agora SDK artifacts from Maven.

## Signing

Debug builds use Android's default debug signing. Release builds do not define a repository-owned signing config. Add release signing through local Gradle properties or your CI/CD secret store when publishing an APK or AAB.
