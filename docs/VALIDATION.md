# Sample validation

Validation started on 2 December 2026. Results apply to the tested build and environment, not every device or SDK configuration.

## 1. Join Video Channel (With Token)

Status: passed the core emulator checks after fixes.

Environment: Medium Phone API 36.1 and Pixel 4a emulators; RTC SDK 4.7.0; short-lived RTC tokens for the configured App ID, channel, and UID 0.

- Debug build and existing local unit-test task passed. The existing unit test is a template arithmetic test; it does not validate RTC behavior.
- Empty token is rejected before requesting permissions.
- Denying camera access while granting microphone access keeps the join form visible; granting camera access on retry works.
- An invalid token reports Agora error 110 and allows correction and retry.
- A valid token produces `onJoinChannelSuccess` and local media statistics.
- Microphone and camera mute controls update their states; outgoing audio/video bitrates drop to zero when muted.
- Leaving returns to the form. Rejoining succeeds and restores media.
- Both emulators show two participants and send/receive audio and video statistics, approximately 540x960 at 13–16 fps with zero reported packet loss during the observed interval.
- The other emulator receives `onUserOffline` and removes the departing participant.
- The README preview shows the verified two-party call and statistics.

Fixes: distinguish joining/leaving from a confirmed join, report immediate and asynchronous failures, validate inputs and permissions, reset session/mute state, keep the local participant first, clean up even during a pending join, and explain the token's UID requirement. Token-expiry callbacks were added but their expiry timing has not been exercised.

Limitations: emulator media transport and rendering were verified; physical camera quality, audible speech quality, Bluetooth routing, long calls, and network interruption recovery have not been evaluated.

## 2. Join Video Channel

Status: core call flow verified; automatic token request on the Pixel 4a remains unresolved.

- The Medium Phone emulator obtains a token, joins, renders local/remote video, and reports outgoing and incoming audio/video statistics.
- The second participant uses the already verified manual-token sample. This verifies media interoperability but does not establish that automatic token generation works on both emulators.
- Microphone and camera mute/unmute controls work. Leaving and rejoining restores the two-party call.
- On the Pixel 4a, the token request stalls. The fix returns to the form with a retry message after 15 seconds; this was observed at 15,004 ms.
- Cancelling a pending token request on the Pixel 4a returns to the form and does not later join.
- The final debug build and existing unit-test task pass. The latest shared control change disables microphone/camera buttons during connection transitions; this last control-only change has been compiled but has not yet been exercised on-device.
- A fresh two-party screenshot is linked in the README.

Fixes: distinguish a confirmed join from a pending request, bound the token wait, cancel pending work on leave/disposal, report join failures, reset session state and SDK mute settings, keep the local participant first, and clean up pending sessions.

Still required before clearing this sample: diagnose the Pixel 4a token-request stall and verify the automatic-token flow there. The stall's underlying cause has not been established. Physical-device audio/video quality and long-call token renewal have not been tested.

## 3. Join Audio Channel

Status: core audio flow and redesigned UI verified on the Medium Phone API 36.1 emulator, using the verified manual-token sample on Pixel 4a as the peer.

- Empty channels are rejected. Denying microphone access shows an error; retrying with microphone allowed and Bluetooth denied joins successfully. Camera and phone-state permission are not required.
- Selecting Music Standard Stereo invokes `setAudioProfile(3)` with return value 0; local statistics show 48 kHz and two channels. The selector previously called `setAudioScenario` by mistake.
- Both participants exchange audio. The audio-only sample reports received bitrate with zero observed packet loss; the peer reports incoming audio from it.
- Speaker selection returns 0. Leaving clears participants and rejoining restores the call.
- The UI now matches the video sample: centered join card, dark participant cards, connection status, microphone/settings/leave buttons, expandable audio statistics, and a scrollable settings bottom sheet.
- The selected audio profile survives closing and reopening settings, including during the call. Muting updates both the control and local card; unmuting restores their state. Stats expand and collapse, and settings open and close during the call.
- The final source builds successfully; the README links the new verified screenshot.

Other fixes: update Compose state on the main thread; cancel/bound token requests; handle join failures and token expiry; initialize volume controls to the SDK defaults; prevent channel-profile changes while connected; and avoid routing a failed headset selection to the earpiece silently.

Limitations: audible speech quality, wired/Bluetooth headsets, in-ear monitoring, token-expiry timing, and every profile/scenario combination have not been tested. The Pixel 4a automatic-token issue described for sample 2 remains open.

## 4. Live Streaming

Status: core host/audience flow passed on two emulators after fixes and UI redesign.

- Both emulators ran the updated sample. The host used the automatic token flow; the audience used a locally generated short-lived publisher-capable token through the optional RTC token field.
- The audience joined with CAMERA and RECORD_AUDIO permissions denied/ungranted, received host audio/video, and did not publish local media. The UI correctly counted one publishing host, rather than counting viewers as stage participants.
- Denying camera access during a co-host request left the viewer in audience mode and continued receiving media. Granting access on retry promoted the viewer to host after SDK confirmation; the publishing-options update returned 0.
- Both hosts sent and received approximately 540x960 video at 12–18 fps during observed intervals, with nonzero audio/video bitrates and zero reported packet loss.
- Stopping co-hosting returned the second device to audience mode, removed its local tile, stopped publishing/capture, and left the remote host feed active. The original host received the corresponding host-offline callback.
- Low-stream selection switched remote video from 540x960 to 100x100 at 15 fps. Restoring high quality returned to the higher-resolution feed.
- The watermark API accepted the copied cache-file asset path with return value 0; clearing it also succeeded. The final screenshot uses watermark disabled.
- Microphone and camera controls changed state and resumed media when restored. Leaving/rejoining as audience and promoting again restored two-party media.
- Both builds passed. The README contains the verified host/co-host screenshot. No physical camera, acoustic speech quality, encoder hardware matrix, B-frame bitstream, static-image output, or token-expiry timing validation was performed.

Implementation changes: reuse the basic video screen layout and statistics; expose clear host/audience selection and co-host controls; update Compose state on the main thread; handle join/token/role failures; cancel pending token requests; preserve encoder and compression preferences together; stop previews/image sources on demotion or disposal; report media-device errors without automatically disconnecting an already joined session. The optional pasted token allows testing when the configured token service is unavailable; production tokens still belong on a trusted backend.

## Remaining samples

The remaining 28 registered entries have not yet been validated in this pass. Sample 2's Pixel 4a automatic-token request issue remains open; using a pasted token here does not resolve that issue.
