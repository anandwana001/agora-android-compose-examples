# Chat GIF Messages

This document explains how `ChatLab.kt` sends and receives GIF image messages with the Agora Chat SDK in this Compose sample app.

Source: `app/src/main/java/io/agora/api/example/compose/samples/ChatLab.kt`

Demo asset: `art/chat-gif.mov`

## Purpose

The Chat GIF path demonstrates a WhatsApp-like media message flow:

1. Initialize the Agora Chat SDK with `AGORA_CHAT_APP_KEY`.
2. Log in as an existing Chat user with password or a Chat user token.
3. Pick a `.gif` file from the Android document picker.
4. Copy the selected GIF into app cache.
5. Send it with `ChatMessage.createGifImageMessage`.
6. Show local send progress and delivery state.
7. Receive image messages from the Chat SDK listener.
8. Detect GIF bodies with `ImageMessageBody.isGif()`.
9. Download the attachment and render a GIF preview in the chat bubble.

This sample uses Agora Chat SDK for user-facing chat. It is separate from RTC channels and RTC tokens.

## Required Configuration

Set the Chat app key in `local.properties`:

```properties
AGORA_CHAT_APP_KEY=your_agora_chat_app_key
```

The Chat app key is usually in `org#app` format. Do not use the RTC App ID as the Chat app key.

Chat users must exist before login. The sample supports two auth modes:

- **Password**: useful for local testing when client registration is enabled.
- **Token**: production-style testing with a Chat user token generated for the exact same Chat user ID.

RTC tokens, App IDs, and App Certificates are not valid Chat login tokens.

## Send Flow

The composer exposes a GIF button. After the user picks a file, `sendGif(uri)` runs.

First, the app copies the selected URI into app cache on `Dispatchers.IO`:

```kotlin
val gifFileResult = withContext(Dispatchers.IO) {
    runCatching { context.copyGifUriToCache(uri) }
}
```

Then it creates the Agora Chat message:

```kotlin
val message = ChatMessage.createGifImageMessage(
    gifFile.absolutePath,
    conversationId
).apply {
    setChatType(mode.chatType)
}
```

Parameters:

- `gifFile.absolutePath`: local cached GIF file path.
- `conversationId`: target user ID for 1:1 chat or group ID for group chat.
- `mode.chatType`: `ChatMessage.ChatType.Chat` for direct messages or `ChatMessage.ChatType.GroupChat` for groups.

The sample adds a local timeline item immediately so the sender sees the GIF bubble while the SDK uploads:

```kotlin
ChatTimelineItem(
    id = message.getMsgId(),
    senderId = userId,
    text = gifFile.name,
    mine = true,
    deliveryState = ChatDeliveryState.Sending,
    kind = ChatTimelineKind.Gif,
    mediaLocalPath = gifFile.absolutePath,
)
```

Finally, the app sends the message:

```kotlin
chatClient().chatManager().sendMessage(message)
```

## Send Callbacks

The sample attaches `setMessageStatusCallback` before sending.

Expected healthy flow:

```text
Sending GIF <msgId> to a2...
GIF send progress msgId=<msgId> progress=...
GIF send success msgId=<msgId> to=a2
GIF sent to a2. Message ID: <msgId>
```

Important callback behavior:

- `onProgress`: upload progress from the SDK.
- `onSuccess`: message upload/send completed; the UI changes from `Sending` to `Sent`.
- `onError`: send failed; the UI marks the bubble as failed and shows the SDK error code/message.

The sender can show a local GIF preview before upload completes because the message bubble uses the cached local file path.

## Receive Flow

Incoming messages arrive in the Chat SDK `MessageListener`:

```kotlin
override fun onMessageReceived(messages: MutableList<ChatMessage>?) {
    messages.orEmpty().forEach { message ->
        message.toTimelineItem(userId)?.let { timeline += it }
        if (message.getType() == ChatMessage.Type.IMAGE) {
            chatClient().chatManager().downloadAttachment(message)
        }
        chatClient().chatManager().ackMessageRead(message.getFrom(), message.getMsgId())
    }
}
```

For image messages, the app starts attachment download with:

```kotlin
chatClient().chatManager().downloadAttachment(message)
```

The SDK later reports the changed message through `onMessageChanged`. The app converts the updated message again and refreshes:

```kotlin
mediaLocalPath = changedItem.mediaLocalPath
mediaRemoteUrl = changedItem.mediaRemoteUrl
deliveryState = changedItem.deliveryState
```

This is why the receiver may briefly show **Downloading GIF...** before the preview appears.

## GIF Detection

`toTimelineItem` maps Chat SDK messages into Compose timeline state.

For image bodies, the sample checks:

```kotlin
body is ImageMessageBody && body.isGif()
```

GIF messages become:

```kotlin
ChatTimelineKind.Gif
```

Normal image messages become:

```kotlin
ChatTimelineKind.Image
```

The text label uses the SDK display name or file name, with `GIF image` as a fallback.

## Rendering

GIF and image bubbles share the same media bubble layout. If a local media path exists, the app renders it with Coil:

```kotlin
AsyncImage(
    model = ImageRequest.Builder(context)
        .data(localPath)
        .crossfade(true)
        .build(),
    imageLoader = imageLoader,
    contentDescription = "GIF preview",
)
```

The project includes Coil GIF support so animated GIFs can render in Compose. If the local path is missing, the bubble shows a placeholder row:

```text
Downloading GIF...
```

## Local File Handling

`copyGifUriToCache` sanitizes the selected file name, ensures it ends with `.gif`, and writes it under:

```text
<app cache>/chat-gifs/
```

This avoids relying on long-lived access to the Android document picker URI after send starts.

## Testing Checklist

Use two devices, two emulators, or one physical device plus one emulator.

1. Configure `AGORA_CHAT_APP_KEY` in `local.properties`.
2. Install the same APK on both devices.
3. Device A: open **Chat > 1:1 Chat**, set `User ID = a1`, `Target User ID = a2`.
4. Device B: open **Chat > 1:1 Chat**, set `User ID = a2`, `Target User ID = a1`.
5. If password registration is enabled, tap **Register demo user** once for each user.
6. If registration is disabled, run:

   ```bash
   npm install
   npm run chat:test-tokens
   ```

   Then switch auth mode to **Token** and paste the token printed for the matching user ID.

7. Log in on both devices.
8. Send text both ways first to prove the users and conversation are correct.
9. Tap the GIF button, choose a real `.gif`, and send it.
10. Verify the sender shows `GIF sent`.
11. Verify the receiver shows **Downloading GIF...** briefly, then a GIF preview.
12. Reopen the conversation or relaunch the app and confirm local conversation history still shows the GIF message.

## Common Failure Patterns

### Login Fails With User Does Not Exist

Likely causes:

- The Chat user was not created in the Chat project behind `AGORA_CHAT_APP_KEY`.
- The app is using the wrong Chat app key.
- The token was generated for a different Chat app/project.

Fix:

- Create the users in the Agora Chat project, or run `npm run chat:test-tokens` for local testing.
- Confirm `AGORA_CHAT_APP_KEY` is the Chat app key, not the RTC App ID.

### Auth Failed With Token

Likely causes:

- The token is an RTC token instead of a Chat user token.
- The token was generated for a different user ID.
- The token expired.
- The token belongs to a different App ID/App Certificate pair.

Fix:

- Generate a fresh Chat user token for the exact `User ID` typed into the app.
- Paste only that token into the credential field when auth mode is **Token**.

### GIF Sends But Receiver Does Not See It

Likely causes:

- The receiver is logged into a different Chat app key/project.
- The sender target ID does not match the receiver user ID.
- The sender is in group mode but the receiver is checking direct chat, or the opposite.
- The send callback failed but the local bubble was still visible as `Sending` or `Failed`.

Fix:

- Send a plain text message first.
- Confirm both devices show `Connected`.
- Check sender status for `GIF sent`.
- Check Logcat for `GIF send failed` or received message logs.

### Receiver Gets Message But No Preview

Likely causes:

- Attachment download has not finished.
- The file is not a real GIF.
- The file exceeds the Chat project file-size limit.
- The app was not rebuilt with Coil GIF dependencies.

Fix:

- Wait for `onMessageChanged`.
- Try a smaller `.gif` file.
- Rebuild and reinstall the app on both devices.

### Group GIF Does Not Arrive

Likely causes:

- The target is not a valid Chat group ID.
- The receiver has not joined the group.
- The message was sent as direct chat instead of group chat.

Fix:

- Create or join the group first.
- Use **Group Chat** mode and send to the group ID.
- Confirm both users are group members.

## Production Notes

- Generate Chat users and Chat user tokens on a trusted backend.
- Do not ship App Certificates or admin credentials in the Android client.
- Keep token renewal in your production auth layer.
- Keep attachment size and retention rules aligned with your Agora Chat project settings.
- Use push notification configuration for production offline delivery alerts; this sample focuses on in-app send/receive and local conversation history.
