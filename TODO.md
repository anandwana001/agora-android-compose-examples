# TODO

Roadmap for expanding this Compose sample app with additional Agora RTC and product workflows.

## Current Snapshot

- The app currently has 27 registered Compose samples.
- The next phase should focus on missing advanced RTC concepts, clearer feature education, and product workflows that Android engineers commonly need.
- The project currently uses `rtc_sdk_version = 4.7.0`.

## Priority 1: Advanced RTC Samples

Add focused Compose samples for advanced RTC features that are useful to Android engineers.

| Status | Case | Notes |
| --- | --- | --- |
| [ ] | Simulcast | Publish multiple video quality layers and let receivers choose an appropriate layer. |
| [ ] | Multipath | Demonstrate improved media reliability across multiple network paths. |
| [ ] | MultiVideoSourceTracks | Publish multiple video source tracks from one client. |
| [ ] | VideoQuickSwitch | Demonstrate fast switching between video sources or tracks. |
| [ ] | UrlLiveStream | Demonstrate URL-based live stream behavior. |
| [ ] | ContentInspect | Demonstrate content inspection APIs and configuration. |
| [ ] | FaceCapture | Demonstrate face capture behavior. |
| [ ] | AgoraBeauty | Add a richer beauty-focused sample if `VideoProcessExtension` is too broad. |
| [ ] | ThirdPartyBeauty | Demonstrate third-party beauty integration if the required dependencies are available. |
| [ ] | KtvCopyrightMusic | Demonstrate KTV copyright music APIs. |
| [ ] | TransparentRendering | Demonstrate transparent/alpha video rendering. |
| [ ] | AudioWaveform | Demonstrate audio waveform visualization. |
| [ ] | AudioRouterPlayer | Demonstrate audio route/player behavior. |
| [ ] | SimpleExtension | Demonstrate extension loading and configuration. |

## Priority 2: Overlap Review

Some current samples may already cover part of the teaching goal for narrower advanced cases. Review these before adding duplicate UI.

| Status | Topic | Decision Needed |
| --- | --- | --- |
| [ ] | External YUV video publishing | Decide whether `CustomVideoSource` is enough or whether a dedicated YUV-only sample would be clearer. |
| [ ] | Camera plus screen switching | Decide whether a focused switch-camera/screen-share sample would be useful. |
| [ ] | Raw video processing | Decide whether `OriginVideoData` should be split into a more explicit raw-processing sample. |
| [ ] | Raw audio processing | Decide whether `OriginAudioData` should be split into a more explicit raw-processing sample. |
| [ ] | Custom remote video render | Decide whether `CustomVideoRender` needs a more remote-render-specific variant. |

## Priority 3: RTM v2 / Signaling

Add examples that show how RTC apps coordinate state outside the media channel.

- [ ] Basic RTM v2 login/logout.
- [ ] Channel messaging alongside an RTC call.
- [ ] Presence/member list synchronized with RTC participants.
- [ ] Metadata storage example for room state.
- [ ] Locks example for host controls or shared room resources.
- [ ] RTC + RTM coordination example, such as raising hand, moderation state, or synchronized captions.

## Priority 4: Conversational AI Client Flow

Add an Android client path for channels that include an Agora AI agent.

- [ ] Join an RTC channel with a human user and an AI agent.
- [ ] Show agent lifecycle state in the Compose UI.
- [ ] Receive transcript or agent state events through RTM.
- [ ] Handle mute/unmute and turn-taking UX.
- [ ] Document the backend/API responsibilities separately from the Android client responsibilities.

## Priority 5: Cloud Recording Integration Guidance

Cloud Recording is not client SDK code, but the sample set should show a realistic integration pattern.

- [ ] Add docs for a server-triggered Cloud Recording flow.
- [ ] Add optional UI pattern for "Start recording" / "Stop recording" that calls a backend, not Agora REST APIs directly from the app.
- [ ] Document channel naming, UID, token, and resource lifecycle requirements.
- [ ] Add troubleshooting notes for recording resource acquire/start/stop failures.

## Priority 6: Feature Education

Make the sample app easier for Android engineers who are new to Agora vocabulary.

- [ ] Keep expanding `docs/FEATURE_GUIDE.md` with diagrams and examples.
- [ ] Add per-sample "what to look for in code" sections.
- [ ] Add per-sample testing notes for cases that need two devices, media assets, RTMP endpoints, or backend services.
- [ ] Add SDK/version notes explaining that roadmap gaps are mostly sample coverage gaps.

## Validation Checklist For Each New Case

- [ ] Example is registered in `Examples.kt`.
- [ ] Display string is added to `strings.xml`.
- [ ] Runtime permissions are requested before joining or publishing.
- [ ] `RtcEngine` is created in `remember`.
- [ ] Cleanup uses `DisposableEffect(lifecycleOwner)`.
- [ ] `leaveChannel()` is called before `RtcEngine.destroy()`.
- [ ] Any preview, media player, screen capture, relay, recorder, or custom source is stopped during cleanup.
- [ ] `./gradlew assembleDebug` passes.
- [ ] Docs are updated in `docs/SAMPLES.md`.
- [ ] Feature explanation is added or updated in `docs/FEATURE_GUIDE.md`.
