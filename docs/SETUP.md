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
| Agora RTC SDK | 4.6.3 |
| Min SDK | 24 |
| Target SDK | 37 |
| Compile SDK | 37 |

## Configure Credentials

Create or update `local.properties` in the repository root:

```properties
sdk.dir=/path/to/Android/Sdk
AGORA_APP_ID=your_agora_app_id
AGORA_APP_CERT=your_agora_app_certificate_optional
```

`AGORA_APP_ID` is required at build time. If it is missing, Gradle stops with a clear configuration error.

`AGORA_APP_CERT` is optional:

- Leave it empty if your Agora project does not enable App Certificate.
- Leave it empty if your backend generates tokens.
- Set it only when you want to use the sample app's built-in token generation helper.

Important: an App Certificate is sensitive. Keep it out of source control and do not ship it in a production app.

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

Open **APIExample-Compose** and select a sample from the Basic or Advance list.

Most samples require a channel name. Use the same channel name on two devices to test remote audio/video behavior.

## Use a Local Agora SDK

By default, the app resolves Agora dependencies from Maven:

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
