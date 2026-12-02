# Agora Feature Guide For Android Engineers

This guide explains the Agora concepts currently implemented in this Compose sample app. It is written for Android engineers who are comfortable with Kotlin, Compose, lifecycle, permissions, and media APIs, but may not yet know Agora vocabulary.

Use this alongside:

- `docs/SAMPLES.md` for the file catalog.
- `docs/ARCHITECTURE.md` for app structure and Compose lifecycle patterns.
- `docs/TROUBLESHOOTING.md` for common setup and runtime issues.

## Core Vocabulary

| Term | Meaning In Agora | Android/Compose Mental Model |
| --- | --- | --- |
| App ID | Public project identifier from Agora Console. | Similar to a Firebase app ID: needed to initialize SDK features. |
| App Certificate | Secret used to generate tokens. | Never belongs in production client code. This sample can use it for local demo token generation only. |
| Token | Time-limited credential for joining or using Agora services. | Similar to a short-lived session credential. The token must match the channel and UID rules. |
| Channel | Realtime room where users exchange audio, video, and data. | Similar to a call room ID. Created when the first user joins and ends when the last user leaves. |
| UID | Numeric user ID inside an RTC channel. | The per-channel identity used by RTC callbacks and video rendering. |
| RTC | Real-Time Communication. Audio, video, screen share, media publishing, and data stream. | The media engine in this repo: `RtcEngine`. |
| RTM | Realtime Messaging/Signaling. Text, presence, metadata, locks, and control messages. | A companion realtime data layer for room state and non-chat coordination outside the media stream. Use Agora Chat SDK for WhatsApp-like messaging. |
| Publisher | User who sends audio/video/data into the channel. | A broadcaster or call participant with microphone/camera/screen/custom track enabled. |
| Subscriber | User who receives remote audio/video/data. | A viewer/listener rendering remote streams. |
| Broadcaster | Live-streaming role that can publish and subscribe. | Host/co-host. |
| Audience | Live-streaming role that normally subscribes but does not publish. | Viewer. Can become co-host if role changes. |
| Track | A media stream such as microphone, camera, screen, custom audio, or custom video. | Controlled through `ChannelMediaOptions` and Agora APIs. |
| Local video | The current device's camera/screen/custom video. | Usually rendered with `setupLocalVideo`. |
| Remote video | Another user's published video. | Usually rendered after `onUserJoined` or video state callbacks. |
| Media options | Join-time publish/subscribe flags. | `ChannelMediaOptions`, where Android engineers decide which tracks are active. |
| Raw data | Audio/video frames before or after normal encoding/rendering. | Frame observer callbacks for processing, saving, rewriting, or custom rendering. |
| Extension | SDK plugin-style processing module. | Used for video effects such as beauty, denoise, virtual background, or custom extensions. |
| Simulcast | Publishing multiple video quality layers at the same time. | Lets receivers choose high quality for large views and lower quality for thumbnails or weak networks. |
| Multipath | Using multiple network paths to improve media reliability. | Helps RTC survive changing network conditions, such as Wi-Fi/cellular transitions or unstable links. |
| Screen capture | Publishing the device screen instead of, or alongside, camera video. | Uses Android's MediaProjection permission flow before Agora can publish the screen source. |
| Media relay | Forwarding media from one Agora channel to another. | Useful for cross-room hosts, live events, or scenarios where one publisher appears in multiple rooms. |
| Cloud Recording | Server-side recording of an RTC channel. | Controlled by a backend through REST APIs; the Android app normally only triggers your own backend. |
| Conversational AI agent | AI participant that can join an RTC channel and talk with users. | The app handles RTC audio plus state/transcript events, usually coordinated with RTM, Chat SDK, and a backend agent lifecycle depending on the product surface. |

## Shared Android Patterns In This Repo

Every sample is intentionally self-contained. A typical case:

1. Creates its own `RtcEngine`.
2. Requests runtime permissions before publishing.
3. Joins a channel with `ChannelMediaOptions`.
4. Renders local and/or remote media.
5. Cleans up in `DisposableEffect(lifecycleOwner)`.

Important rules:

- Create `RtcEngine` with `remember`, not `rememberSaveable`.
- Use `rememberSaveable` for channel name, join state, selected options, and remote UID lists.
- Call `leaveChannel()` before `RtcEngine.destroy()`.
- Stop preview, recording, screen capture, media player, relay, or custom source before destroying if the sample started one.
- SDK callbacks may arrive off the main thread. Compose state mutation is generally safe, but Toast/Dialog/platform UI calls should run on the main thread.

## Basic Samples

### Join Video Channel

Source: `JoinChannelVideo.kt`

What it demonstrates:

- Initialize `RtcEngine`.
- Enable video.
- Configure video encoder settings from the Settings screen.
- Publish camera and microphone.
- Render local camera preview.
- Render remote video when another user joins.

Why it matters:

This is the reference pattern for a normal video call. Most advanced video samples start from this shape and add one extra Agora feature.

Key ideas:

- `enableVideo()` turns on the video module.
- `setupLocalVideo()` connects the local camera stream to a view.
- `setupRemoteVideo()` connects a remote UID to a view.
- `ChannelMediaOptions` decides whether microphone and camera are published.

### Join Video Channel (With Token)

Source: `JoinChannelVideoToken.kt`

What it demonstrates:

- Joining video with a token typed or pasted at runtime.
- Avoiding built-in demo token generation for this path.

Why it matters:

This helps engineers test token-secured channels without changing code. It also makes the relationship between App ID, channel name, UID, and token more visible.

Key ideas:

- The token must be valid for the channel and UID used to join.
- Invalid or expired tokens cause join failures or token callbacks.
- Production apps should fetch tokens from their own backend.

### Join Audio Channel

Source: `JoinChannelAudio.kt`

What it demonstrates:

- Audio-only channel join.
- Microphone publishing without camera.
- Audio profile, scenario, volume, and route controls.
- Remote audio stats display.

Why it matters:

Voice-only products are cheaper and simpler than video products, but still need careful permission, audio route, and lifecycle handling.

Key ideas:

- Camera permission is not needed for audio-only.
- `publishCameraTrack = false`.
- Audio profile/scenario choices affect quality, latency, and processing behavior.

## Chat SDK Samples

Source: `ChatLab.kt`

What it demonstrates:

- 1:1 conversations with Agora Chat users.
- Group chat with create, join, and send flows.
- GIF image messages with local and received previews.
- Local conversation history from the Chat SDK database.
- Delivery and read callbacks from the Chat SDK.
- WhatsApp-like typing signals using lightweight command messages.
- Presence subscriptions and online state.
- Native Chat SDK message reactions.

Why it matters:

Agora Chat SDK is the right product layer for a WhatsApp-like in-app chat experience. It gives the app chat users, conversations, direct and group messages, message history, delivery/read callbacks, reactions, presence, threads, and push-ready production patterns.

Key ideas:

- Chat users must exist before login. The demo exposes **Register demo user** for password-based local testing.
- Production apps should create users and issue Chat user tokens from a trusted backend.
- Direct chat uses `ChatMessage.ChatType.Chat`.
- Group chat uses `ChatMessage.ChatType.GroupChat` and a group ID.
- GIF messages use `ChatMessage.createGifImageMessage`; the SDK uploads the image and the UI renders downloaded/local media with Coil.
- Typing is intentionally implemented as an online-only command message, not durable message history.
- Reactions use the Chat SDK reaction APIs against message IDs.

1:1 offline behavior:

- Chat SDK conversations can sync missed messages when a user logs back in.
- The app listens for offline message sync start/finish and reloads local conversation history.
- Push notification delivery still requires production push configuration.

How to test 1:1 chat:

1. On device A, open **Chat > 1:1 Chat**, set `User ID = a1`, set `Target User ID = a2`.
2. On device B, open **Chat > 1:1 Chat**, set `User ID = a2`, set `Target User ID = a1`.
3. If these users are not created yet, use **Register demo user** once on each device when password registration is enabled. If registration is disabled, run `npm run chat:test-tokens` and use the printed Chat user tokens.
4. Log in on both devices and send text and GIF messages both ways.
5. Open the typing, presence, and reactions samples to verify those dedicated behaviors.

Production notes:

- Use token auth for production Chat users.
- Do not create production Chat users directly from the Android client.
- Configure push notifications if users must be alerted while offline.
- Keep RTM only for non-chat realtime signaling when a feature does not belong in the Chat product layer.

## Live And Broadcast Samples

### Live Streaming

Source: `LiveStreaming.kt`

What it demonstrates:

- Live broadcast channel profile.
- Broadcaster and audience roles.
- Audience-to-co-host role switching.
- Dual stream/low stream controls.
- Watermark and video image source options.
- Video scenario and encoder options.

Why it matters:

Live streaming is different from a normal call: hosts publish, audiences usually subscribe, and role changes must be explicit.

Key ideas:

- Broadcaster can publish camera/microphone.
- Audience normally receives only.
- Low-stream subscription is useful for saving bandwidth.
- Role switching is the base for co-hosting UX.

Try it with two devices:

1. Enter the same channel on both devices. Choose **Host** on one and **Audience** on the other.
2. Leave **RTC token** blank to use the configured token service, or paste a valid token for the same App ID, channel, and numeric UID 0. A token used for hosting/co-hosting must permit publishing.
3. Join the host and allow camera/microphone access. The audience can join and receive media without those permissions.
4. Expand **Call stats** to inspect media flow. Audience members should have receive statistics without local publishing.
5. On the audience device, tap **Start co-hosting** and allow camera/microphone access. Both hosts should appear on stage. Tap **Stop co-hosting** to return to receiving only.
6. Open **Live stream settings** to switch between high/low remote video, configure encoding, or add a host watermark. Video scenario is configured before joining; publishing effects are available while hosting.

The stage count includes publishing hosts, not every audience member. Role changes follow the SDK confirmation callback. The publishing flags and local preview are updated together when a user becomes a host or returns to audience mode. See the [Android role API](https://api-ref.agora.io/en/video-sdk/android/4.x/API/class_irtcengine.html#api_irtcengine_setclientrole) and [recorded validation](VALIDATION.md).

### RTMP Streaming

Source: `RTMPStreaming.kt`

What it demonstrates:

- Pushing an Agora RTC channel to an external RTMP URL.
- Publishing with or without transcoding.
- Updating or stopping the RTMP push.

Why it matters:

RTMP lets an RTC session be distributed to CDN or third-party live platforms.

Key ideas:

- RTC channel is the source.
- RTMP URL is the destination.
- Transcoding controls how mixed video/audio is composed for the RTMP output.

### Host Across Channel

Source: `HostAcrossChannel.kt`

What it demonstrates:

- Channel media relay.
- Sending a host's media from one channel into another channel.
- Starting, updating, pausing, resuming, and stopping relay.

Why it matters:

Cross-channel relay supports scenarios such as hosts appearing in multiple rooms, PK battles, or multi-room events.

Key ideas:

- Source channel and destination channel are separate.
- Relay lifecycle must be stopped during cleanup.
- Tokens may be required for both channels depending on project settings.

## Media Input, Output, And Processing

### Media Player

Source: `MediaPlayer.kt`

What it demonstrates:

- Creating an Agora media player.
- Opening and playing media.
- Publishing media player audio/video into the channel.
- Updating channel media options for player tracks.

Why it matters:

Media player APIs are useful for watch parties, pre-roll content, classroom material, or playing a file into a live channel.

Key ideas:

- Media player is not the same as microphone/camera.
- Player tracks must be explicitly published.
- Player resources need their own cleanup.

### Play Audio Files

Source: `PlayAudioFiles.kt`

What it demonstrates:

- Audio mixing.
- Sound effects.
- Local and publish volume controls.
- Preloading and playing short effect files.

Why it matters:

Audio files are common in karaoke, live streaming, soundboard, classroom, and game scenarios.

Key ideas:

- Audio mixing is usually background music or a long file.
- Sound effects are usually short clips.
- Local playback volume and published volume may be controlled separately.

### Media Recorder

Source: `MediaRecorder.kt`

What it demonstrates:

- Local SDK media recording.
- Starting and stopping recording for selected streams.
- Writing recorded media to device storage.

Why it matters:

This is client-side recording. It is different from Cloud Recording, which is controlled by your backend through Agora REST APIs.

Key ideas:

- Client-side recording depends on device storage and local permissions.
- Recording lifecycle must be stopped before engine destruction.
- Cloud Recording should be controlled by a backend, not directly from the Android app.

### Media Metadata

Source: `MediaMetadata.kt`

What it demonstrates:

- Sending custom metadata with video frames.
- Receiving metadata on the remote side.

Why it matters:

Metadata is useful when media needs synchronized side information, such as object labels, timestamps, reactions, or state markers.

Key ideas:

- Metadata rides alongside media timing.
- It is different from chat/signaling. For user-facing messages, use Agora Chat SDK; for lightweight room-control messages, RTM can be a better fit.

### Origin Audio Data

Source: `OriginAudioData.kt`

What it demonstrates:

- Registering audio frame observers.
- Reading or rewriting raw audio frames.
- Configuring recording/playback frame parameters.

Why it matters:

Raw audio access is needed for audio visualization, analysis, custom processing, or special effects.

Key ideas:

- This is lower-level than normal audio publishing.
- Frame callbacks can be frequent; keep work efficient.
- Heavy processing should not block SDK callbacks.

### Origin Video Data

Source: `OriginVideoData.kt`

What it demonstrates:

- Registering video frame observers.
- Accessing raw video frames.
- Saving screenshots from observed frames.

Why it matters:

Raw video access enables snapshots, frame analysis, custom ML processing, or frame transformation.

Key ideas:

- Raw video handling is performance-sensitive.
- Be careful with frame formats, memory allocation, and bitmap conversion.

## Custom Source And Render Samples

### Custom Audio Source

Source: `CustomAudioSource.kt`

What it demonstrates:

- Creating a custom audio track.
- Reading audio from a local asset.
- Pushing external audio frames into Agora.
- Switching between microphone and custom audio publishing.

Why it matters:

Use custom audio source when the app owns the audio pipeline instead of relying only on microphone capture.

Key ideas:

- Custom source publishes audio generated by the app.
- The app is responsible for feeding frames at the expected cadence.
- Stop the reader/source during cleanup.

### Custom Audio Render

Source: `CustomAudioRender.kt`

What it demonstrates:

- Pulling playback audio frames from Agora.
- Rendering them through a custom Android audio player.

Why it matters:

Custom render is useful when the app needs to control playback, analyze output, route audio specially, or integrate with another audio engine.

Key ideas:

- Custom render receives audio from Agora.
- It is the opposite side of custom source.
- Cleanup must stop the custom player.

### Custom Video Source

Source: `CustomVideoSource.kt`

What it demonstrates:

- Reading local YUV/video frame data.
- Publishing external video frames.
- Previewing custom video source output.

Why it matters:

Custom video source is used when video does not come from the device camera, such as generated frames, game engines, screen pipelines, or processed media.

Key ideas:

- The app supplies frames.
- Agora encodes and transports them.
- Frame format and timing matter.

### Custom Video Render

Source: `CustomVideoRender.kt`

What it demonstrates:

- Receiving remote video frames.
- Rendering them through custom OpenGL helpers.

Why it matters:

Custom render is useful for advanced rendering, overlays, effects, custom compositing, or non-standard view pipelines.

Key ideas:

- Agora delivers remote frames.
- The app owns rendering.
- OpenGL resources must be managed carefully.

## Advanced RTC Control Samples

### Join Multi Channel

Source: `JoinMultiChannel.kt`

What it demonstrates:

- Joining a primary channel.
- Joining an additional channel connection.
- Managing separate publish/subscribe behavior.
- Leaving the extra channel independently.

Why it matters:

Multi-channel is useful for monitoring, backstage rooms, cross-room workflows, or apps where one user participates in more than one room.

Key ideas:

- Extra channel uses an extended connection API.
- Remote rendering and cleanup need to know which channel a UID belongs to.
- Tokens may differ per channel.

### Send Data Stream

Source: `SendDataStream.kt`

What it demonstrates:

- Creating an RTC data stream.
- Sending low-volume messages through the RTC channel.
- Receiving stream messages from remote users.

Why it matters:

RTC data stream is useful for simple in-channel messages tightly coupled to the media session.

Key ideas:

- This is not RTM.
- Use it for lightweight RTC-associated data.
- Use Agora Chat SDK for richer chat, presence, offline sync, and reactions.
- Use RTM for metadata storage, locks, or broader non-chat signaling.

### Channel Encryption

Source: `ChannelEncryption.kt`

What it demonstrates:

- Enabling built-in media encryption before joining.
- Choosing encryption modes.
- Supplying an encryption key.

Why it matters:

Encryption protects media payloads in privacy-sensitive RTC sessions.

Key ideas:

- All participants need compatible encryption settings.
- Encryption must be configured before joining.
- The encryption key is sensitive and should not be hardcoded in production apps.

### Pre Call Test

Source: `PreCallTest.kt`

What it demonstrates:

- Last-mile network probing.
- Audio echo test.
- Video echo test.

Why it matters:

Pre-call tests let users verify device and network readiness before entering an important call.

Key ideas:

- Tests run before joining a normal channel.
- Echo tests validate local capture/playback.
- Last-mile probing helps estimate uplink/downlink quality.

## Android Platform Feature Samples

### Screen Sharing

Source: `ScreenSharing.kt`

What it demonstrates:

- Android screen capture.
- Publishing screen video and screen audio.
- Screen preview.
- Screen capture scenario and volume options.

Why it matters:

Screen sharing is common in meetings, education, support, and live demos.

Key ideas:

- Android MediaProjection consent is required.
- Screen sharing is a different video source from camera.
- Stop screen capture during cleanup.

### Picture In Picture

Source: `PictureInPicture.kt`

What it demonstrates:

- Android picture-in-picture mode during a video call.
- Keeping video visible while the app moves to PiP.
- Cleaning up PiP-specific state on navigation.

Why it matters:

PiP improves call continuity when users multitask.

Key ideas:

- PiP is Android platform behavior plus RTC rendering.
- App lifecycle events can differ from normal full-screen navigation.
- State cleanup needs extra care.

## Effects, Audio Experience, And Spatial Features

### Voice Effects

Source: `VoiceEffects.kt`

What it demonstrates:

- Voice beautifier presets.
- Voice conversion presets.
- Audio effects.
- AI noise suppression modes.
- Audio mixing controls.

Why it matters:

Voice effects are useful in live streaming, social audio, entertainment, and noisy environments.

Key ideas:

- Effects often depend on audio profile/scenario.
- Some effects are mutually exclusive or only meaningful for microphone audio.
- UI should make current effect state obvious.

### Video Process Extension

Source: `VideoProcessExtension.kt`

What it demonstrates:

- Beauty.
- Low-light enhancement.
- Color enhancement.
- Video denoising.
- Virtual background.
- Extension-related controls.

Why it matters:

Video processing improves appearance and environment handling before video reaches remote users.

Key ideas:

- These features process local video before publishing.
- Some effects require specific device capability or SDK modules.
- Performance should be tested on low-end devices.

### Rhythm Player

Source: `RhythmPlayer.kt`

What it demonstrates:

- Starting and stopping a rhythm/metronome player.
- Publishing rhythm audio into the channel.

Why it matters:

Useful for music, karaoke, teaching, or timing-sensitive sessions.

Key ideas:

- Rhythm is a generated/audio-playback feature.
- Publishing options decide whether remote users hear it.

### Local Video Transcoding

Source: `LocalVideoTranscoding.kt`

What it demonstrates:

- Combining multiple local video sources into one outgoing stream.
- Camera capture plus media player/video source composition.
- Publishing the transcoded video track.

Why it matters:

Local compositing is useful for layouts such as picture-in-picture, overlays, media plus camera, or pre-composed broadcast output.

Key ideas:

- The app defines source rectangles and layers.
- The outgoing track is the composed result.
- Stop transcoder and source captures during cleanup.

### Spatial Sound

Source: `SpatialSound.kt`

What it demonstrates:

- Local spatial audio engine setup.
- Updating self position.
- Updating remote user or player position.
- Spatial audio controls for 3D sound placement.

Why it matters:

Spatial audio makes remote voices or media sound like they come from locations in a virtual space.

Key ideas:

- Spatial audio depends on positions, distance, and attenuation.
- UI should make source positions understandable.
- Audio behavior can differ across headphones, speakers, and devices.

## How To Read A Sample

When learning a case, read it in this order:

1. Imports: identify which Agora APIs are involved.
2. State variables: see what the UI controls.
3. `RtcEngine.create`: check channel profile, event handler, and area code.
4. `DisposableEffect`: verify cleanup responsibilities.
5. Permission launcher: see what runtime permissions are required.
6. Join handler: inspect `ChannelMediaOptions`.
7. Event handler: map callbacks to UI state changes.
8. View Composable: understand how controls expose the feature.

## Choosing The Right Feature

| Need | Start With |
| --- | --- |
| Normal video call | Join Video Channel |
| Normal voice call | Join Audio Channel |
| Host/audience livestream | Live Streaming |
| Publish to CDN/RTMP | RTMP Streaming |
| Share screen | Screen Sharing |
| Play media into a channel | Media Player or Play Audio Files |
| Process raw frames | Origin Audio Data or Origin Video Data |
| App-owned media pipeline | Custom Audio/Video Source |
| App-owned rendering pipeline | Custom Audio/Video Render |
| Multiple rooms | Join Multi Channel or Host Across Channel |
| In-channel lightweight messages | Send Data Stream |
| Privacy-sensitive media | Channel Encryption |
| Device/network readiness | Pre Call Test |
| Visual/audio polish | Video Process Extension or Voice Effects |
| 3D audio experience | Spatial Sound |

## Related Terms Engineers Will See

| Term | Meaning |
| --- | --- |
| Simulcast layer | One quality level inside a simulcast video publish, such as 720p high quality or 270p low quality. |
| Dual stream | A simpler high/low stream version of simulcast. |
| Low stream | Lower-resolution, lower-bitrate video stream used for thumbnails or weak networks. |
| High stream | Higher-quality video stream used for primary or full-screen video. |
| Last mile | The network path between the user's device and Agora edge. |
| Echo test | A pre-call test that records and plays back audio or video so users can verify device capture and playback. |
| Transcoding | Combining or transforming media streams into a new output stream. |
| Watermark | Image or overlay added to video output. |
| CDN push | Sending RTC media out to an RTMP/CDN endpoint for broader live distribution. |
| Spatial audio | Audio rendering that makes remote users or media sound positioned in 3D space. |
