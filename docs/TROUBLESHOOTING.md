# Troubleshooting

## `AGORA_APP_ID` Build Error

If Gradle fails with:

```text
Please configure correctly in the local.properties file in the project root directory: AGORA_APP_ID=<Your Agora AppId>
```

create or update `local.properties`:

```properties
AGORA_APP_ID=your_agora_app_id
AGORA_APP_CERT=your_agora_app_certificate_optional
```

## Token Generation Fails

Check:

- `AGORA_APP_CERT` is present in `local.properties`.
- The App Certificate belongs to the same Agora project as `AGORA_APP_ID`.
- The channel name is not empty.
- The device has network access.

For production applications, generate RTC tokens on a backend. The sample helper is only for local demos.

## No Remote Audio or Video

Check:

- Both devices use the same App ID.
- Both devices joined the same channel name.
- Runtime microphone/camera permissions were granted.
- Tokens are valid for the channel and UID.
- One device is publishing the expected camera, microphone, screen, or custom track.

## Camera Preview Is Blank

Check:

- Camera permission is granted.
- No other app is using the camera.
- The selected sample calls `enableVideo()` and starts preview/rendering.
- The emulator supports camera input, or use a physical device.

## Screen Sharing Does Not Start

Check:

- The Android screen capture consent dialog was accepted.
- The device supports MediaProjection.
- Foreground service and capture permissions are available for the Android version being tested.
- The sample has not already stopped screen capture from the system status bar.

## Build Warning: Unsupported Compile SDK

You may see a warning that the Android Gradle Plugin was tested up to an earlier compile SDK. The project currently uses `compileSdk = 37`.

If the build succeeds, this warning is informational. To suppress it, add the matching Android Gradle Plugin suppress flag recommended by the build output. Prefer upgrading AGP when a compatible version is available.

## Duplicate Agora Namespace Warning

Agora RTC 4.6.3 publishes multiple Maven AARs with the same namespace. The project keeps:

```properties
android.uniquePackageNames=false
```

in `gradle.properties` so AGP treats this as a warning instead of a manifest error.

## Local SDK Files Are Not Used

The app only uses local SDK files when this folder exists:

```text
../../sdk
```

relative to the project root. Put `.jar` or `.aar` files there, then sync Gradle.

## Release Build Needs Signing

The repository does not include a signing config. Configure release signing with local Gradle properties or your CI/CD secret store before publishing a release artifact.

Debug builds do not need this; Android's default debug signing is used automatically.
