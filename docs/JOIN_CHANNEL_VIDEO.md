# JoinChannelVideo

This document explains how `JoinChannelVideo.kt` implements a basic 1:1 Agora video call in this Compose sample app.

Source: `app/src/main/java/io/agora/api/example/compose/samples/JoinChannelVideo.kt`

## Purpose

`JoinChannelVideo` is the simplest camera + microphone video-call sample. It is intended to teach the core RTC path:

1. Create an `RtcEngine`.
2. Configure audio and video.
3. Request camera and microphone permissions.
4. Start local preview.
5. Generate or fetch a token.
6. Join a channel.
7. Render local and remote video.
8. Leave and clean up.

This sample should be treated as a 1:1 communication call, not a live-streaming room.

## Current Agora SDK Calls

### Engine Creation

The sample creates the engine once inside `remember`:

```kotlin
RtcEngine.create(
    RtcEngineConfig().apply {
        mAreaCode = SettingPreferences.getArea()
        mContext = context
        mAppId = AgoraConfig.getAppId()
        mChannelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
        mEventHandler = object : IRtcEngineEventHandler() { ... }
    }
)
```

Parameters:

- `mContext`: Android context used by the SDK.
- `mAppId`: Agora RTC App ID from `local.properties`.
- `mAreaCode`: optional region routing from app settings.
- `mChannelProfile`: `CHANNEL_PROFILE_COMMUNICATION` because this is a normal call where all participants can publish and subscribe.
- `mEventHandler`: receives join, leave, remote user, video state, network, error, and stats callbacks.

### Media Configuration

After engine creation, the sample configures media:

```kotlin
setVideoEncoderConfiguration(
    VideoEncoderConfiguration(
        SettingPreferences.getVideoDimensions(),
        SettingPreferences.getVideoFrameRate(),
        VideoEncoderConfiguration.STANDARD_BITRATE,
        SettingPreferences.getOrientationMode()
    )
)
enableVideo()
enableAudio()
setAudioProfile(Constants.AUDIO_PROFILE_DEFAULT)
setAudioScenario(Constants.AUDIO_SCENARIO_DEFAULT)
```

Current default settings come from `SettingPreferences`:

- Video size: `960x540`
- Frame rate: `15fps`
- Bitrate: `STANDARD_BITRATE`
- Orientation: adaptive
- Audio profile/scenario: default

For emulator testing, `960x540` can be heavy. If video looks stuck or delayed on emulators, test with `640x360 @ 15fps` before blaming Agora.

## Join Flow

After the user taps **Join now**, the sample requests:

```kotlin
Manifest.permission.RECORD_AUDIO
Manifest.permission.CAMERA
```

When permissions are granted, the app:

1. Records `joinRequestedAt`.
2. Starts local preview with `rtcEngine.startPreview()`.
3. Adds a temporary local video tile with UID `0`.
4. Builds `ChannelMediaOptions`.
5. Requests a token.
6. Calls `joinChannel`.

```kotlin
val mediaOptions = ChannelMediaOptions().apply {
    channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
    publishCameraTrack = true
    publishMicrophoneTrack = true
    autoSubscribeAudio = true
    autoSubscribeVideo = true
}

rtcEngine.joinChannel(token, channelName, 0, mediaOptions)
```

Parameters:

- `token`: RTC token from `TokenUtils.gen`. Empty string is allowed only for test projects without App Certificate/token requirement.
- `channelName`: room name entered by the user. Both devices must use exactly the same channel name.
- `uid = 0`: asks Agora to auto-assign a numeric UID.
- `channelProfile`: communication call mode.
- `clientRoleType`: broadcaster, meaning this user can publish. In communication profile, both 1:1 participants should publish.
- `publishCameraTrack`: sends local camera video.
- `publishMicrophoneTrack`: sends microphone audio.
- `autoSubscribeAudio`: receives remote audio automatically.
- `autoSubscribeVideo`: receives remote video automatically.

## Token Flow

The sample wraps `TokenUtils.gen` in a suspend function:

```kotlin
private suspend fun requestRtcToken(channelName: String, uid: Int): String?
```

This makes the join sequence readable inside a coroutine:

```kotlin
val token = requestRtcToken(channelName, 0)
rtcEngine.joinChannel(token, channelName, 0, mediaOptions)
```

If token generation returns `null`, the sample stops preview, clears call state, and shows an error.

## Callback Timeline

The app records important API calls and callbacks in an in-app timeline. Expand **Call stats** to inspect it.

Expected healthy flow:

```text
+0ms    api startPreview()
+10ms   api TokenUtils.gen(channel=demo, uid=0)
+120ms  api joinChannel(profile=COMMUNICATION, publish camera+mic, auto subscribe)
+600ms  callback onJoinChannelSuccess(uid=...)
+900ms  callback onUserJoined(uid=...)
+1200ms callback remoteVideoDecoding(uid=...)
```

Important callbacks:

- `onJoinChannelSuccess`: local user successfully joined.
- `onUserJoined`: remote user joined the channel. This does not guarantee that video is already decoded.
- `onRemoteVideoStateChanged`: remote video state changed.
- `REMOTE_VIDEO_STATE_DECODING`: remote video is actually being decoded. This is the best signal that video frames are flowing.
- `onUserOffline`: remote user left or went offline.
- `onNetworkQuality`: network quality per UID.
- `onRtcStats`: call-level stats.
- `onLocalVideoStats`: local encoder/capture stats.
- `onRemoteVideoStats`: remote received video stats.
- `onError`: SDK error callback.

## Rendering

The UI calls:

```kotlin
rtcEngine.setupLocalVideo(VideoCanvas(view, Constants.RENDER_MODE_HIDDEN, localUid))
rtcEngine.setupRemoteVideo(VideoCanvas(view, Constants.RENDER_MODE_HIDDEN, remoteUid))
```

The sample renders tiles through `VideoCell`.

Local preview starts before joining so the user sees their own camera quickly. Remote tiles can appear before remote frames decode. This is why the timeline separates:

- `onUserJoined`: remote user exists.
- `remoteVideoDecoding`: remote video is actually flowing.

## Leave Flow

When the user taps the red call button:

```kotlin
rtcEngine.stopPreview()
rtcEngine.leaveChannel()
```

On screen disposal:

```kotlin
rtcEngine.stopPreview()
rtcEngine.leaveChannel()
RtcEngine.destroy()
```

The peer should receive `onUserOffline`. If this is delayed, check the API timeline and network quality on both devices.

## Why A Second User Can Appear Before Video

Seeing two cards means the app received RTC user/channel state and created a video tile. It does not mean media has decoded.

Use this interpretation:

- `onUserJoined` fast, `remoteVideoDecoding` slow: remote video publish/subscribe/decoder/render/network/device issue.
- `onUserJoined` slow: channel join/signaling/network issue.
- `remoteVideoDecoding` fast but blank tile: rendering/view binding issue.
- Stats show low bitrate or high loss: network/emulator/device issue.
- Local stats are missing: local camera capture or publish issue.

## Parameters Still Worth Adding

The current sample is now explicit enough for a basic 1:1 call, but these parameters are useful next:

- `enableLocalAudio(true)`
- `enableLocalVideo(true)`
- `setDefaultAudioRoutetoSpeakerphone(true)` or `setEnableSpeakerphone(true)`
- `enableDualStreamMode(true)` when testing more than two users or mixed layouts.
- `setRemoteVideoStreamType(uid, Constants.VIDEO_STREAM_HIGH)` for 1:1 when dual stream is enabled.
- `onTokenPrivilegeWillExpire` plus `renewToken(newToken)` for production token renewal.
- Local audio/video state callbacks to diagnose camera/microphone capture startup.
- Explicit UID entry instead of `uid = 0` for easier two-device debugging.

## Testing Checklist

Use two physical devices if possible. Emulators often add camera and decode latency.

1. Install the same APK on both devices.
2. Use the same `AGORA_APP_ID`.
3. Open **Join Video Channel**.
4. Enter the same channel name.
5. Join device A.
6. Join device B.
7. Expand **Call stats** on both devices.
8. Compare:
   - token elapsed time
   - local join elapsed time
   - remote `onUserJoined`
   - remote `remoteVideoDecoding`
   - packet loss
   - bitrate
   - last-mile delay

## Common Failure Patterns

### Two Cards Show, But Video Is Blank

Likely causes:

- Remote video has not reached `REMOTE_VIDEO_STATE_DECODING`.
- Remote camera is muted.
- Remote device camera is slow or unavailable.
- Renderer was created before video was ready and did not rebind correctly.
- Emulator camera/decoder is lagging.

### Leave Takes Too Long To Reflect

Likely causes:

- `leaveChannel` callback propagation is delayed by network.
- App process was killed or backgrounded without clean leave.
- Emulator network is unstable.
- Peer is showing stale UI until `onUserOffline`.

### Token Step Is Slow

Likely causes:

- App is using remote token server.
- Token server DNS/network is slow.
- App falls back to the demo toolbox endpoint.

For production, use a nearby backend token service and log token request latency.

## Logcat Filter

Use:

```text
JoinChannelVideo
```

Key log lines:

- `Token request started`
- `Token returned`
- `joinChannel requested`
- `onJoinChannelSuccess`
- `onUserJoined`
- `remoteVideoDecoding`
- `onUserOffline`
- `onNetworkQuality`
- `onError`
