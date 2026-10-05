# Setup Guide

This guide walks through installing prerequisites, configuring Agora credentials, building the app, and running it on a device.

## Prerequisites

- Android Studio with JDK 17.
- Android SDK Platform 37.
- Android device or emulator running Android 7.0/API 24 or later.
- Agora project App ID from [Agora signup/login](https://sso2.agora.io/en/signup?utm=akshay) or the [Agora Console](https://console.agora.io/).
- Camera and microphone access on the test device.

The project uses:

| Item | Version |
| --- | --- |
| Android Gradle Plugin | 9.1.0 |
| Kotlin | 2.2.10 |
| Jetpack Compose BOM | 2026.06.01 |
| Agora RTC SDK | 4.7.0 |
| Agora Chat SDK | 1.4.0 |
| Agora AOSL | 1.3.7 |
| Agora token helper (`agora-token`) | 2.0.6 |
| Min SDK | 24 |
| Target SDK | 37 |
| Compile SDK | 37 |

## Configure Credentials

Create or update `local.properties` in the repository root:

```properties
sdk.dir=/path/to/Android/Sdk
AGORA_APP_ID=your_agora_app_id
AGORA_APP_CERT=your_agora_app_certificate_optional
AGORA_TOKEN_SERVER_URL=https://your-token-server.example.com/token
AGORA_CHAT_APP_KEY=your_agora_chat_app_key
```

`AGORA_APP_ID` is required at build time. If it is missing, Gradle stops with a clear configuration error.

`AGORA_APP_CERT` is optional:

- Leave it empty if your Agora project does not enable App Certificate.
- Leave it empty if your backend generates tokens.
- Set it only when you want to use the sample app's built-in token generation helper.

Important: an App Certificate is sensitive. Keep it out of source control and do not ship it in a production app.

`AGORA_CHAT_APP_KEY` is required for the Chat SDK samples. Use the Agora Chat app key from the Chat/IM project, usually in `org#app` format. Do not use the RTC App ID as the Chat app key.

`AGORA_TOKEN_SERVER_URL` is recommended for token-secured RTC samples. The app sends `appId`, `uid`, optional `channelName`, `type`, `tokenType`, and `expire`. The response can be `{ "token": "..." }`, `{ "rtcToken": "..." }`, or the same fields inside `data`.

When the token server runs on your Mac and the app runs inside Android Emulator, use the emulator host alias:

```properties
AGORA_TOKEN_SERVER_URL=http://10.0.2.2:8080/token
```

## Obtain an Agora App ID

1. Sign in or create an account at [Agora signup/login](https://sso2.agora.io/en/signup?utm=akshay).
2. Open **Project Management**.
3. Create or select a project.
4. Copy the project's **App ID**.
5. If needed for local demo token generation, copy the **App Certificate**.

## Build

```bash
./gradlew assembleDebug
```

The debug build uses Android's default debug signing. No custom keystore is required.

## Install and Run

Connect a device or start an emulator, then run:

```bash
./gradlew installDebug
```

Open **APIExample-Compose** and select a sample from the Basic, Advance, or Chat list.

Most samples require a channel name. Use the same channel name on two devices to test remote audio/video behavior.

Agora Chat uses registered Chat users. To test 1:1 chat, use two devices or emulators:

- Device 1: `User ID = a1`, `Target User ID = a2`.
- Device 2: `User ID = a2`, `Target User ID = a1`.

For local demos, use **Register demo user** once for each user when password auth is enabled, then log in on both devices. For production, create users and issue Chat user tokens from your backend. The Chat SDK handles conversations and offline message sync after login; push notification setup still belongs in your production app configuration.

To test GIF messages, log in with the same two-user setup, open **1:1 Chat** or **Group Chat**, tap the GIF button in the composer, and choose a `.gif` file from the device picker. The app copies the selected GIF into its cache and sends it with the Chat SDK `createGifImageMessage` API. The receiving device should show a **GIF image** bubble, and delivery/read ticks should update the same way as text messages.

Password and token auth are separate test paths:

- **Password** is simplest for local testing. The Chat user must exist first; tap **Register demo user** once for `a1` and once for `a2`, then log in with the same password.
- **Token** is for production-style testing. Paste a backend-issued **Chat user token** for that exact Chat user ID. Do not paste an RTC token, App Certificate, or App ID.
- **User does not exist** means the Chat user was not created in the Chat project behind `AGORA_CHAT_APP_KEY`, or you are using a token/password for a different Chat app key.

If client-side registration is disabled and you need to test immediately, use the local helper:

```bash
npm install
npm run chat:test-tokens
```

The helper reads `AGORA_APP_ID`, `AGORA_APP_CERT`, and `AGORA_CHAT_APP_KEY` from `local.properties`, creates test users `a1` and `a2` through Agora Chat REST if needed, and prints fresh Chat user tokens for the Android sample. By default it uses the REST host `a61.chat.agora.io`; set `AGORA_CHAT_REST_HOST=...` in `local.properties` if your Chat project uses a different REST region.

## Use a Local Agora SDK

By default, the app resolves Agora dependencies from Maven. RTC 4.7.0 requires the Agora Maven repository configured in `settings.gradle.kts`:

```kotlin
maven { url = uri("https://download.agora.io/maven/") }
```

The RTC dependencies share the version in `gradle.properties`:

```kotlin
implementation("io.agora.rtc:full-sdk:${agoraSdkVersion}")
implementation("io.agora.rtc:full-screen-sharing:${agoraSdkVersion}")
```

For local SDK testing, place Agora `.jar` or `.aar` files in:

```text
../../sdk
```

relative to the project root. If that folder exists, Gradle uses the local SDK files instead of Maven artifacts.

## CI Build Script

`cloud_build.sh` configures JDK 17, writes `AGORA_APP_ID` and `AGORA_APP_CERT` from environment variables, builds the release APK, and copies it to `$WORKSPACE` when available.

Expected environment variables:

```bash
APP_ID=your_agora_app_id
APP_CERT=your_agora_app_certificate_optional
```

`AGORA_APP_CERT` or `AGORA_APP_CERTIFICATE` may also be used for the certificate value.
