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
AGORA_TOKEN_SERVER_URL=https://your-token-server.example.com/token
AGORA_CHAT_APP_KEY=your_chat_app_key
```

## Token Generation Fails

Check:

- `AGORA_TOKEN_SERVER_URL` points to your token backend when you use a backend.
- For Android Emulator calling a server on your Mac, use `http://10.0.2.2:<port>/...`, not `localhost`.
- If you rely on the local demo fallback, `AGORA_APP_CERT` is present in `local.properties`.
- The App Certificate belongs to the same Agora project as `AGORA_APP_ID`.
- RTC token requests use the channel name and numeric UID rules for the RTC sample.
- The device has network access.

For production applications, generate RTC tokens on a backend. The sample helper is only for local media demos.

Chat SDK login tokens are different from RTC media tokens. For Chat samples, create users and issue Chat tokens from your backend or use password login only for local demos.

If logs show `organization_application_not_found` or `Could not find application for <org>/<app>`, the configured Chat app key does not point to an existing Agora Chat application. Set `AGORA_CHAT_APP_KEY` to the exact Chat app key from your Agora Chat project. Do not use `AGORA_APP_ID` for Chat SDK login.

If logs show `Unable to resolve host "service.agora.io"`, the app is using the demo toolbox fallback and the emulator cannot resolve that host. Configure `AGORA_TOKEN_SERVER_URL` to your own token server to remove that dependency.

## Chat Login Fails

Check:

- `AGORA_CHAT_APP_KEY` is configured and belongs to the same Agora Chat project as the Chat users.
- The user exists before login. Use the sample's register button only for local demos.
- Password login uses the Chat user password, not the RTC App Certificate.
- Token login uses a Chat user token, not an RTC token.
- The token is not expired.
- The emulator has working internet access.

If client registration is disabled, run `npm run chat:test-tokens` from the project root to create local test users and print fresh Chat user tokens. Paste the token for the exact same user ID into the app.

## Chat 1:1 Message Does Not Send

Check:

- Both devices are logged in to Chat successfully.
- Device A targets the exact user ID logged in on device B, and device B targets the exact user ID logged in on device A.
- Both users are from the same Agora Chat app key/project.
- The status line shows the SDK connected.
- The target user exists even if they are currently offline.

Agora Chat SDK supports offline message sync. If `a1` sends to `a2` while `a2` is offline, `a2` can receive the message after logging in, subject to your Agora Chat project settings and token/user validity.

## Chat GIF Sends But Has No Preview

Check:

- The sender shows `GIF sent` rather than only `Sending GIF`.
- The receiver logs a received `IMAGE` message and the SDK finishes `downloadAttachment`.
- The app was rebuilt with the Coil dependencies after pulling the GIF preview change.
- The selected file is a real `.gif` file and is smaller than the Chat project file-size limit.

## Chat Typing Indicator Is Late Or Missing

Typing events are online-only command messages in this sample. They are intentionally not stored for offline users.

Check:

- Both clients are logged in with opposite target IDs.
- Chat SDK is connected on both clients.
- You are using the Typing Indicator sample.
- The peer is actively typing; stale typing indicators expire after a short idle window.
- Emulator networking is stable.

## Chat Keeps Reconnecting

Logs such as:

```text
KEEP_ALIVE_TIMEOUT
HEARTBEAT_LOST
RECONNECT_TIMEOUT
```

mean the client lost heartbeat to the service. Try:

- A physical device on a stable network.
- Restarting the emulator.
- Disabling VPN/proxy/firewall rules that affect emulator traffic.
- Checking that the Chat app key and token belong to the same project.
- Waiting for the SDK to reconnect before sending critical messages.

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

Agora RTC 4.7.0 publishes multiple Maven AARs with the same namespace. The project keeps:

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
