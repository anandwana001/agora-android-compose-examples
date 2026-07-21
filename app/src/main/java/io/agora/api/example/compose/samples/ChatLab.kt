package io.agora.api.example.compose.samples

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TagFaces
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import io.agora.CallBack
import io.agora.ConnectionListener
import io.agora.MessageListener
import io.agora.PresenceListener
import io.agora.ValueCallBack
import io.agora.api.example.compose.utils.AgoraConfig
import io.agora.chat.ChatClient
import io.agora.chat.ChatManager
import io.agora.chat.ChatMessage
import io.agora.chat.ChatOptions
import io.agora.chat.CmdMessageBody
import io.agora.chat.Conversation
import io.agora.chat.Group
import io.agora.chat.GroupManager
import io.agora.chat.GroupOptions
import io.agora.chat.ImageMessageBody
import io.agora.chat.Presence
import io.agora.chat.TextMessageBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val ChatLogTag = "AgoraChatLab"
private const val TypingAction = "typing"
private const val ChatErrorUserAlreadyLogin = 200
private val ChatReactions = listOf("👍", "❤️", "😂", "😮", "🎉")

private enum class ChatMode(
    val title: String,
    val conversationLabel: String,
    val chatType: ChatMessage.ChatType,
    val conversationType: Conversation.ConversationType,
) {
    Direct(
        title = "1:1 Chat",
        conversationLabel = "Peer user ID",
        chatType = ChatMessage.ChatType.Chat,
        conversationType = Conversation.ConversationType.Chat,
    ),
    Group(
        title = "Group Chat",
        conversationLabel = "Group ID",
        chatType = ChatMessage.ChatType.GroupChat,
        conversationType = Conversation.ConversationType.GroupChat,
    ),
    Typing(
        title = "Typing Indicator",
        conversationLabel = "Peer user ID",
        chatType = ChatMessage.ChatType.Chat,
        conversationType = Conversation.ConversationType.Chat,
    ),
    Presence(
        title = "Presence",
        conversationLabel = "Peer user ID",
        chatType = ChatMessage.ChatType.Chat,
        conversationType = Conversation.ConversationType.Chat,
    ),
    Reactions(
        title = "Message Reactions",
        conversationLabel = "Peer user ID",
        chatType = ChatMessage.ChatType.Chat,
        conversationType = Conversation.ConversationType.Chat,
    ),
}

private enum class ChatAuthMode { Password, Token }

private enum class ChatDeliveryState { Sending, Sent, Delivered, Read, Failed, None }

private enum class ChatTimelineKind { Text, Image, Gif }

private data class ChatTimelineItem(
    val id: String,
    val senderId: String,
    val text: String,
    val mine: Boolean,
    val system: Boolean = false,
    val timeMillis: Long = System.currentTimeMillis(),
    val deliveryState: ChatDeliveryState = ChatDeliveryState.None,
    val reaction: String? = null,
    val kind: ChatTimelineKind = ChatTimelineKind.Text,
    val mediaLocalPath: String? = null,
    val mediaRemoteUrl: String? = null,
)

@Composable
fun ChatDirectMessage() {
    ChatLab(ChatMode.Direct)
}

@Composable
fun ChatGroupMessage() {
    ChatLab(ChatMode.Group)
}

@Composable
fun ChatTypingIndicator() {
    ChatLab(ChatMode.Typing)
}

@Composable
fun ChatPresence() {
    ChatLab(ChatMode.Presence)
}

@Composable
fun ChatReactions() {
    ChatLab(ChatMode.Reactions)
}

@Composable
private fun ChatLab(mode: ChatMode) {
    val context = LocalContext.current.applicationContext
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val timeline = remember { mutableStateListOf<ChatTimelineItem>() }
    val presenceMap = remember { mutableStateMapOf<String, String>() }
    val reactionsByMessageId = remember { mutableStateMapOf<String, String>() }

    var userId by rememberSaveable { mutableStateOf("a1") }
    var credential by rememberSaveable { mutableStateOf("123456") }
    var authMode by rememberSaveable { mutableStateOf(ChatAuthMode.Password) }
    var targetId by rememberSaveable { mutableStateOf(if (mode == ChatMode.Group) "" else "a2") }
    var groupName by rememberSaveable { mutableStateOf("Agora Demo Group") }
    var messageText by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("Not logged in") }
    var isBusy by rememberSaveable { mutableStateOf(false) }
    var isLoggedIn by rememberSaveable { mutableStateOf(false) }
    var isConnected by rememberSaveable { mutableStateOf(false) }
    var selectedMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    var remoteTypingUser by rememberSaveable { mutableStateOf<String?>(null) }
    var lastTypingSentAt by rememberSaveable { mutableLongStateOf(0L) }

    fun appendSystem(text: String) {
        timeline += ChatTimelineItem(
            id = "system-${System.nanoTime()}",
            senderId = "system",
            text = text,
            mine = false,
            system = true,
        )
    }

    fun updateMessage(id: String, block: (ChatTimelineItem) -> ChatTimelineItem) {
        val index = timeline.indexOfFirst { it.id == id }
        if (index >= 0) {
            timeline[index] = block(timeline[index])
        }
    }

    fun chatClient(): ChatClient = ChatClient.getInstance()

    fun requireChatAppKey(): Boolean {
        if (AgoraConfig.hasChatAppKey()) return true
        status = "Chat app key missing"
        appendSystem(
            "Configure AGORA_CHAT_APP_KEY in local.properties with your Agora Chat app key, for example org#app. RTC App ID cannot be used for Chat login."
        )
        return false
    }

    fun initializeChatClient(): Boolean {
        if (!requireChatAppKey()) return false
        val client = chatClient()
        if (client.isSdkInited) return true
        val options = ChatOptions().apply {
            setAppId(AgoraConfig.getAppId())
            setAppKey(AgoraConfig.getChatAppKey())
            setAutoLogin(false)
            setRequireAck(true)
            setRequireDeliveryAck(true)
            setSortMessageByServerTime(true)
            setIncludeSendMessageInMessageListener(false)
        }
        client.init(context, options)
        client.setDebugMode(true)
        Log.d(ChatLogTag, "Chat SDK initialized with configured app key")
        return true
    }

    fun loadLocalConversation() {
        val conversationId = targetId.trim()
        if (conversationId.isBlank()) return
        val conversation = chatClient().chatManager()
            .getConversation(conversationId, mode.conversationType, true)
        conversation?.getAllMessages().orEmpty().takeLast(40).forEach { message ->
            if (timeline.none { it.id == message.getMsgId() }) {
                message.toTimelineItem(userId)?.let { timeline += it }
            }
        }
    }

    fun registerDemoUser() {
        val cleanUserId = userId.trim()
        val cleanPassword = credential.trim()
        if (cleanUserId.isBlank() || cleanPassword.isBlank()) {
            appendSystem("User ID and password are required to register.")
            return
        }
        isBusy = true
        status = "Registering $cleanUserId..."
        if (!initializeChatClient()) {
            isBusy = false
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    chatClient().createAccount(cleanUserId, cleanPassword)
                }
            }
            isBusy = false
            result.onSuccess {
                status = "Registered $cleanUserId"
                appendSystem("Registered $cleanUserId. Now log in.")
            }.onFailure { error ->
                status = "Registration failed"
                appendSystem("Registration failed: ${error.message ?: error.javaClass.simpleName}")
            }
        }
    }

    fun login() {
        val cleanUserId = userId.trim()
        val cleanCredential = credential.trim()
        if (cleanUserId.isBlank() || cleanCredential.isBlank()) {
            appendSystem("User ID and ${if (authMode == ChatAuthMode.Token) "token" else "password"} are required.")
            return
        }
        if (!initializeChatClient()) {
            isBusy = false
            return
        }
        val currentUser = chatClient().getCurrentUser().orEmpty()
        if (chatClient().isLoggedIn) {
            val loggedInUser = currentUser.ifBlank { cleanUserId }
            userId = loggedInUser
            isBusy = false
            isLoggedIn = true
            isConnected = chatClient().isConnected
            status = "Already logged in as $loggedInUser"
            appendSystem("Already logged in as $loggedInUser. Logout first if you need to switch users.")
            loadLocalConversation()
            return
        }
        isBusy = true
        status = "Logging in as $cleanUserId..."
        val callback = object : CallBack {
            override fun onSuccess() {
                scope.launch {
                    isBusy = false
                    isLoggedIn = true
                    isConnected = chatClient().isConnected
                    status = "Logged in as $cleanUserId"
                    appendSystem("Logged in as $cleanUserId")
                    if (mode == ChatMode.Presence && targetId.isNotBlank()) {
                        subscribePresence(targetId, presenceMap, ::appendSystem, scope)
                    }
                    loadLocalConversation()
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    if (code == ChatErrorUserAlreadyLogin) {
                        val loggedInUser = chatClient().getCurrentUser().orEmpty().ifBlank { cleanUserId }
                        userId = loggedInUser
                        isBusy = false
                        isLoggedIn = true
                        isConnected = chatClient().isConnected
                        status = "Already logged in as $loggedInUser"
                        appendSystem("Already logged in as $loggedInUser. You can send now, or logout to switch users.")
                        loadLocalConversation()
                        return@launch
                    }
                    isBusy = false
                    isLoggedIn = false
                    isConnected = false
                    status = "Login failed"
                    appendSystem("Login failed ($code): ${error.orEmpty()}")
                }
            }
        }
        if (authMode == ChatAuthMode.Token) {
            chatClient().loginWithToken(cleanUserId, cleanCredential, callback)
        } else {
            chatClient().login(cleanUserId, cleanCredential, callback)
        }
    }

    fun logout() {
        isBusy = true
        status = "Logging out..."
        chatClient().logout(true, object : CallBack {
            override fun onSuccess() {
                scope.launch {
                    isBusy = false
                    isLoggedIn = false
                    isConnected = false
                    status = "Logged out"
                    appendSystem("Logged out")
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    isBusy = false
                    status = "Logout failed"
                    appendSystem("Logout failed ($code): ${error.orEmpty()}")
                }
            }
        })
    }

    fun sendTypingSignal(force: Boolean = false) {
        val conversationId = targetId.trim()
        val now = System.currentTimeMillis()
        if (!isLoggedIn || conversationId.isBlank() || mode != ChatMode.Typing) return
        if (!force && now - lastTypingSentAt < 900) return
        lastTypingSentAt = now
        val typingMessage = ChatMessage.createSendMessage(ChatMessage.Type.CMD).apply {
            setTo(conversationId)
            setChatType(ChatMessage.ChatType.Chat)
            addBody(CmdMessageBody(TypingAction))
            deliverOnlineOnly(true)
            setAttribute("typing", true)
        }
        chatClient().chatManager().sendMessage(typingMessage)
    }

    fun sendText() {
        val text = messageText.trim()
        val conversationId = targetId.trim()
        if (!isLoggedIn || conversationId.isBlank() || text.isBlank()) return
        keyboard?.hide()
        messageText = ""
        val message = ChatMessage.createTextSendMessage(text, conversationId).apply {
            setChatType(mode.chatType)
            if (mode == ChatMode.Reactions) {
                setAttribute("supportsReaction", true)
            }
        }
        val localItem = ChatTimelineItem(
            id = message.getMsgId(),
            senderId = userId,
            text = text,
            mine = true,
            deliveryState = ChatDeliveryState.Sending,
        )
        timeline += localItem
        message.setMessageStatusCallback(object : CallBack {
            override fun onSuccess() {
                scope.launch {
                    updateMessage(message.getMsgId()) {
                        it.copy(deliveryState = ChatDeliveryState.Sent)
                    }
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    updateMessage(message.getMsgId()) {
                        it.copy(deliveryState = ChatDeliveryState.Failed)
                    }
                    snackbarHostState.showSnackbar("Send failed ($code): ${error.orEmpty()}")
                }
            }

            override fun onProgress(progress: Int, status: String?) = Unit
        })
        chatClient().chatManager().sendMessage(message)
    }

    fun sendGif(uri: Uri) {
        val conversationId = targetId.trim()
        if (!isLoggedIn || conversationId.isBlank()) return
        scope.launch {
            val gifFileResult = withContext(Dispatchers.IO) {
                runCatching { context.copyGifUriToCache(uri) }
            }
            val gifFile = gifFileResult.getOrElse { error ->
                snackbarHostState.showSnackbar("GIF pick failed: ${error.message ?: error.javaClass.simpleName}")
                return@launch
            }
            val message = ChatMessage.createGifImageMessage(gifFile.absolutePath, conversationId).apply {
                setChatType(mode.chatType)
            }
            Log.d(ChatLogTag, "Sending GIF msgId=${message.getMsgId()} from=$userId to=$conversationId type=${mode.chatType}")
            val localItem = ChatTimelineItem(
                id = message.getMsgId(),
                senderId = userId,
                text = gifFile.name,
                mine = true,
                deliveryState = ChatDeliveryState.Sending,
                kind = ChatTimelineKind.Gif,
                mediaLocalPath = gifFile.absolutePath,
            )
            timeline += localItem
            appendSystem("Sending GIF ${message.getMsgId()} to $conversationId...")
            message.setMessageStatusCallback(object : CallBack {
                override fun onSuccess() {
                    Log.d(ChatLogTag, "GIF send success msgId=${message.getMsgId()} to=$conversationId")
                    scope.launch {
                        updateMessage(message.getMsgId()) {
                            it.copy(deliveryState = ChatDeliveryState.Sent)
                        }
                        status = "GIF sent"
                        appendSystem("GIF sent to $conversationId. Message ID: ${message.getMsgId()}")
                    }
                }

                override fun onError(code: Int, error: String?) {
                    Log.e(ChatLogTag, "GIF send failed msgId=${message.getMsgId()} to=$conversationId code=$code error=${error.orEmpty()}")
                    scope.launch {
                        updateMessage(message.getMsgId()) {
                            it.copy(deliveryState = ChatDeliveryState.Failed)
                        }
                        status = "GIF send failed"
                        appendSystem("GIF send failed (${code}): ${error.orEmpty()}")
                        snackbarHostState.showSnackbar("GIF send failed ($code): ${error.orEmpty()}")
                    }
                }

                override fun onProgress(progress: Int, status: String?) {
                    Log.d(ChatLogTag, "GIF send progress msgId=${message.getMsgId()} progress=$progress status=${status.orEmpty()}")
                }
            })
            chatClient().chatManager().sendMessage(message)
        }
    }

    fun createGroup() {
        val cleanName = groupName.trim().ifBlank { "Agora Demo Group" }
        val invitees = targetId.split(",").map { it.trim() }.filter { it.isNotBlank() }.toTypedArray()
        isBusy = true
        status = "Creating group..."
        val options = GroupOptions().apply {
            maxUsers = 200
            style = GroupManager.GroupStyle.GroupStylePublicOpenJoin
            inviteNeedConfirm = false
        }
        chatClient().groupManager().asyncCreateGroup(
            cleanName,
            "Agora Chat SDK demo group",
            invitees,
            "Welcome to $cleanName",
            options,
            object : ValueCallBack<Group> {
                override fun onSuccess(value: Group?) {
                    scope.launch {
                        isBusy = false
                        val groupId = value?.getGroupId().orEmpty()
                        targetId = groupId
                        status = "Group ready"
                        appendSystem("Created group $groupId")
                    }
                }

                override fun onError(code: Int, error: String?) {
                    scope.launch {
                        isBusy = false
                        status = "Create group failed"
                        appendSystem("Create group failed ($code): ${error.orEmpty()}")
                    }
                }
            }
        )
    }

    fun joinGroup() {
        val groupId = targetId.trim()
        if (groupId.isBlank()) {
            appendSystem("Enter a group ID first.")
            return
        }
        isBusy = true
        status = "Joining group..."
        chatClient().groupManager().asyncJoinGroup(groupId, object : CallBack {
            override fun onSuccess() {
                scope.launch {
                    isBusy = false
                    status = "Joined group $groupId"
                    appendSystem("Joined group $groupId")
                    loadLocalConversation()
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    isBusy = false
                    status = "Join group failed"
                    appendSystem("Join group failed ($code): ${error.orEmpty()}")
                }
            }
        })
    }

    fun addReaction(messageId: String, reaction: String) {
        chatClient().chatManager().asyncAddReaction(messageId, reaction, object : CallBack {
            override fun onSuccess() {
                scope.launch {
                    reactionsByMessageId[messageId] = reaction
                    updateMessage(messageId) { it.copy(reaction = reaction) }
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    snackbarHostState.showSnackbar("Reaction failed ($code): ${error.orEmpty()}")
                }
            }
        })
    }

    val messageListener = remember {
        object : MessageListener {
            override fun onMessageReceived(messages: MutableList<ChatMessage>?) {
                scope.launch {
                    messages.orEmpty().forEach { message ->
                        Log.d(
                            ChatLogTag,
                            "Received message msgId=${message.getMsgId()} from=${message.getFrom()} to=${message.getTo()} type=${message.getType()}"
                        )
                        if (timeline.none { it.id == message.getMsgId() }) {
                            message.toTimelineItem(userId)?.let {
                                timeline += it
                                if (it.kind == ChatTimelineKind.Gif) {
                                    appendSystem("Received GIF from ${message.getFrom()}. Message ID: ${message.getMsgId()}")
                                }
                            }
                        }
                        if (message.getType() == ChatMessage.Type.IMAGE) {
                            chatClient().chatManager().downloadAttachment(message)
                        }
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                chatClient().chatManager().ackMessageRead(message.getFrom(), message.getMsgId())
                            }.onFailure { Log.d(ChatLogTag, "Read ack failed", it) }
                        }
                    }
                }
            }

            override fun onMessageChanged(message: ChatMessage?, change: Any?) {
                if (message == null) return
                scope.launch {
                    message.toTimelineItem(userId)?.let { changedItem ->
                        updateMessage(message.getMsgId()) {
                            it.copy(
                                text = changedItem.text,
                                mediaLocalPath = changedItem.mediaLocalPath,
                                mediaRemoteUrl = changedItem.mediaRemoteUrl,
                                deliveryState = changedItem.deliveryState,
                            )
                        }
                    }
                }
            }

            override fun onCmdMessageReceived(messages: MutableList<ChatMessage>?) {
                scope.launch {
                    messages.orEmpty().forEach { message ->
                        val body = message.getBody() as? CmdMessageBody ?: return@forEach
                        if (body.action() == TypingAction) {
                            remoteTypingUser = message.getFrom()
                        }
                    }
                }
            }

            override fun onMessageDelivered(messages: MutableList<ChatMessage>?) {
                scope.launch {
                    messages.orEmpty().forEach { message ->
                        updateMessage(message.getMsgId()) {
                            it.copy(deliveryState = ChatDeliveryState.Delivered)
                        }
                    }
                }
            }

            override fun onMessageRead(messages: MutableList<ChatMessage>?) {
                scope.launch {
                    messages.orEmpty().forEach { message ->
                        updateMessage(message.getMsgId()) {
                            it.copy(deliveryState = ChatDeliveryState.Read)
                        }
                    }
                }
            }

            override fun onReactionChanged(changes: MutableList<io.agora.chat.MessageReactionChange>?) {
                scope.launch {
                    changes.orEmpty().forEach { change ->
                        val reaction = change.getMessageReactionList()?.firstOrNull()?.getReaction()
                        if (reaction != null) {
                            reactionsByMessageId[change.getMessageId()] = reaction
                            updateMessage(change.getMessageId()) { it.copy(reaction = reaction) }
                        }
                    }
                }
            }
        }
    }

    val connectionListener = remember {
        object : ConnectionListener {
            override fun onConnected() {
                scope.launch {
                    isConnected = true
                    status = "Connected"
                }
            }

            override fun onDisconnected(errorCode: Int) {
                scope.launch {
                    isConnected = false
                    status = "Disconnected ($errorCode)"
                }
            }

            override fun onTokenWillExpire() {
                scope.launch { appendSystem("Chat token will expire soon. Renew from your backend.") }
            }

            override fun onTokenExpired() {
                scope.launch { appendSystem("Chat token expired. Log in again with a fresh token.") }
            }

            override fun onOfflineMessageSyncStart() {
                scope.launch { appendSystem("Syncing offline messages...") }
            }

            override fun onOfflineMessageSyncFinish() {
                scope.launch {
                    appendSystem("Offline message sync complete")
                    loadLocalConversation()
                }
            }
        }
    }

    val presenceListener = remember {
        object : PresenceListener {
            override fun onPresenceUpdated(presences: MutableList<Presence>?) {
                scope.launch {
                    presences.orEmpty().forEach { presence ->
                        presenceMap[presence.getPublisher()] = presence.getExt().ifBlank { "online" }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        val listenersRegistered = initializeChatClient()
        val client = chatClient()
        if (listenersRegistered) {
            runCatching {
                client.chatManager().addMessageListener(messageListener)
                client.addConnectionListener(connectionListener)
                client.presenceManager().addListener(presenceListener)
                if (client.isLoggedIn) {
                    isLoggedIn = true
                    isConnected = client.isConnected
                    client.getCurrentUser()?.takeIf { it.isNotBlank() }?.let { currentUser ->
                        userId = currentUser
                        status = "Already logged in as $currentUser"
                    }
                }
            }.onFailure { error ->
                Log.e(ChatLogTag, "Failed to register Chat SDK listeners", error)
                appendSystem("Chat listener setup failed: ${error.message ?: error.javaClass.simpleName}")
            }
        }
        onDispose {
            if (listenersRegistered) {
                runCatching {
                    client.chatManager().removeMessageListener(messageListener)
                    client.removeConnectionListener(connectionListener)
                    client.presenceManager().removeListener(presenceListener)
                }.onFailure { error ->
                    Log.d(ChatLogTag, "Chat listener cleanup skipped", error)
                }
            }
        }
    }

    LaunchedEffect(remoteTypingUser) {
        val user = remoteTypingUser ?: return@LaunchedEffect
        kotlinx.coroutines.delay(3000)
        if (remoteTypingUser == user) remoteTypingUser = null
    }

    LaunchedEffect(messageText) {
        if (messageText.isNotBlank()) {
            sendTypingSignal()
        }
    }

    ChatLabScreen(
        mode = mode,
        userId = userId,
        onUserIdChange = { userId = it },
        credential = credential,
        onCredentialChange = { credential = it },
        authMode = authMode,
        onAuthModeChange = { authMode = it },
        targetId = targetId,
        onTargetIdChange = { targetId = it },
        groupName = groupName,
        onGroupNameChange = { groupName = it },
        messageText = messageText,
        onMessageTextChange = { messageText = it },
        status = status,
        isBusy = isBusy,
        isLoggedIn = isLoggedIn,
        isConnected = isConnected,
        timeline = timeline,
        remoteTypingUser = remoteTypingUser,
        peerPresence = presenceMap[targetId.trim()],
        selectedMessageId = selectedMessageId,
        onSelectMessage = { selectedMessageId = it },
        onRegisterClick = { registerDemoUser() },
        onLoginClick = { login() },
        onLogoutClick = { logout() },
        onRefreshHistoryClick = { loadLocalConversation() },
        onCreateGroupClick = { createGroup() },
        onJoinGroupClick = { joinGroup() },
        onSendClick = { sendText() },
        onGifPicked = { uri -> sendGif(uri) },
        onReactionClick = { messageId, reaction -> addReaction(messageId, reaction) },
        snackbarHostState = snackbarHostState,
    )
}

private fun subscribePresence(
    targetId: String,
    presenceMap: MutableMap<String, String>,
    appendSystem: (String) -> Unit,
    scope: CoroutineScope,
) {
    ChatClient.getInstance().presenceManager().subscribePresences(
        listOf(targetId),
        3600,
        object : ValueCallBack<List<Presence>> {
            override fun onSuccess(value: List<Presence>?) {
                scope.launch {
                    value.orEmpty().forEach { presence ->
                        presenceMap[presence.getPublisher()] = presence.getExt().ifBlank { "online" }
                    }
                    appendSystem("Subscribed presence for $targetId")
                }
            }

            override fun onError(code: Int, error: String?) {
                scope.launch {
                    appendSystem("Presence subscribe failed ($code): ${error.orEmpty()}")
                }
            }
        }
    )
}

private fun ChatMessage.toTimelineItem(localUserId: String): ChatTimelineItem? {
    val mine = direct() == ChatMessage.Direct.SEND || getFrom() == localUserId
    val body = getBody()
    val text = when (body) {
        is TextMessageBody -> body.getMessage()
        is ImageMessageBody -> body.displayName().ifBlank {
            body.getFileName().ifBlank { if (body.isGif()) "GIF image" else "Image" }
        }
        else -> return null
    }
    val kind = when {
        body is ImageMessageBody && body.isGif() -> ChatTimelineKind.Gif
        body is ImageMessageBody -> ChatTimelineKind.Image
        else -> ChatTimelineKind.Text
    }
    val imageBody = body as? ImageMessageBody
    return ChatTimelineItem(
        id = getMsgId(),
        senderId = if (mine) localUserId else getFrom().orEmpty(),
        text = text,
        mine = mine,
        timeMillis = if (getMsgTime() > 0) getMsgTime() else localTime(),
        deliveryState = when {
            isAcked() -> ChatDeliveryState.Read
            isDelivered() -> ChatDeliveryState.Delivered
            status() == ChatMessage.Status.SUCCESS -> ChatDeliveryState.Sent
            status() == ChatMessage.Status.FAIL -> ChatDeliveryState.Failed
            status() == ChatMessage.Status.INPROGRESS -> ChatDeliveryState.Sending
            else -> ChatDeliveryState.None
        },
        reaction = getMessageReaction()?.firstOrNull()?.getReaction(),
        kind = kind,
        mediaLocalPath = imageBody?.getLocalUrl()
            ?: imageBody?.getLocalUri()?.toString()
            ?: imageBody?.thumbnailLocalPath()
            ?: imageBody?.thumbnailLocalUri()?.toString(),
        mediaRemoteUrl = imageBody?.getRemoteUrl(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatLabScreen(
    mode: ChatMode,
    userId: String,
    onUserIdChange: (String) -> Unit,
    credential: String,
    onCredentialChange: (String) -> Unit,
    authMode: ChatAuthMode,
    onAuthModeChange: (ChatAuthMode) -> Unit,
    targetId: String,
    onTargetIdChange: (String) -> Unit,
    groupName: String,
    onGroupNameChange: (String) -> Unit,
    messageText: String,
    onMessageTextChange: (String) -> Unit,
    status: String,
    isBusy: Boolean,
    isLoggedIn: Boolean,
    isConnected: Boolean,
    timeline: List<ChatTimelineItem>,
    remoteTypingUser: String?,
    peerPresence: String?,
    selectedMessageId: String?,
    onSelectMessage: (String) -> Unit,
    onRegisterClick: () -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onRefreshHistoryClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
    onSendClick: () -> Unit,
    onGifPicked: (Uri) -> Unit,
    onReactionClick: (String, String) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current.applicationContext
    val listState = rememberLazyListState()
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.shutdown() }
    }
    val gifPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onGifPicked(uri)
    }
    LaunchedEffect(timeline.size) {
        if (timeline.isNotEmpty()) {
            listState.animateScrollToItem(timeline.lastIndex)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(mode.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = when {
                                remoteTypingUser != null -> "$remoteTypingUser typing..."
                                peerPresence != null -> peerPresence
                                isConnected -> "online"
                                isLoggedIn -> "connecting"
                                else -> "not logged in"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshHistoryClick, enabled = isLoggedIn) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh history")
                    }
                    IconButton(onClick = if (isLoggedIn) onLogoutClick else onLoginClick, enabled = !isBusy) {
                        Icon(
                            imageVector = if (isLoggedIn) Icons.AutoMirrored.Filled.Logout else Icons.AutoMirrored.Filled.Login,
                            contentDescription = if (isLoggedIn) "Logout" else "Login",
                        )
                    }
                }
            )
        },
        bottomBar = {
            ChatComposer(
                text = messageText,
                onTextChange = onMessageTextChange,
                onSendClick = onSendClick,
                onGifClick = { gifPicker.launch("image/gif") },
                enabled = isLoggedIn && targetId.isNotBlank() && !isBusy,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFE7DDD1))
                .padding(padding)
        ) {
            ChatConnectionPanel(
                mode = mode,
                userId = userId,
                onUserIdChange = onUserIdChange,
                credential = credential,
                onCredentialChange = onCredentialChange,
                authMode = authMode,
                onAuthModeChange = onAuthModeChange,
                targetId = targetId,
                onTargetIdChange = onTargetIdChange,
                groupName = groupName,
                onGroupNameChange = onGroupNameChange,
                status = status,
                isBusy = isBusy,
                isLoggedIn = isLoggedIn,
                onRegisterClick = onRegisterClick,
                onLoginClick = onLoginClick,
                onCreateGroupClick = onCreateGroupClick,
                onJoinGroupClick = onJoinGroupClick,
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    DateChip()
                }
                items(timeline, key = { it.id }) { item ->
                    ChatBubble(
                        item = item,
                        selected = selectedMessageId == item.id,
                        imageLoader = imageLoader,
                        onClick = { onSelectMessage(item.id) },
                    )
                }
                if (mode == ChatMode.Reactions && selectedMessageId != null) {
                    item {
                        ReactionPicker(
                            messageId = selectedMessageId,
                            onReactionClick = onReactionClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatConnectionPanel(
    mode: ChatMode,
    userId: String,
    onUserIdChange: (String) -> Unit,
    credential: String,
    onCredentialChange: (String) -> Unit,
    authMode: ChatAuthMode,
    onAuthModeChange: (ChatAuthMode) -> Unit,
    targetId: String,
    onTargetIdChange: (String) -> Unit,
    groupName: String,
    onGroupNameChange: (String) -> Unit,
    status: String,
    isBusy: Boolean,
    isLoggedIn: Boolean,
    onRegisterClick: () -> Unit,
    onLoginClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = authMode == ChatAuthMode.Password,
                    onClick = { onAuthModeChange(ChatAuthMode.Password) },
                    label = { Text("Password") },
                    enabled = !isLoggedIn,
                )
                FilterChip(
                    selected = authMode == ChatAuthMode.Token,
                    onClick = { onAuthModeChange(ChatAuthMode.Token) },
                    label = { Text("Token") },
                    enabled = !isLoggedIn,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = userId,
                    onValueChange = onUserIdChange,
                    label = { Text("User ID") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = !isLoggedIn,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = credential,
                    onValueChange = onCredentialChange,
                    label = { Text(if (authMode == ChatAuthMode.Token) "User token" else "Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isLoggedIn,
                    modifier = Modifier.weight(1f),
                )
            }
            if (mode == ChatMode.Group) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = onGroupNameChange,
                    label = { Text("Group name") },
                    singleLine = true,
                    enabled = isLoggedIn,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = targetId,
                onValueChange = onTargetIdChange,
                label = { Text(mode.conversationLabel) },
                leadingIcon = {
                    Icon(
                        imageVector = if (mode == ChatMode.Group) Icons.Filled.Group else Icons.Filled.Person,
                        contentDescription = null,
                    )
                },
                singleLine = true,
                enabled = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isLoggedIn && authMode == ChatAuthMode.Password) {
                    TextButton(onClick = onRegisterClick, enabled = !isBusy) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Register demo user")
                    }
                }
                Button(onClick = onLoginClick, enabled = !isBusy && !isLoggedIn) {
                    Text("Login")
                }
                if (mode == ChatMode.Group && isLoggedIn) {
                    TextButton(onClick = onCreateGroupClick, enabled = !isBusy) {
                        Text("Create group")
                    }
                    TextButton(onClick = onJoinGroupClick, enabled = !isBusy) {
                        Text("Join group")
                    }
                }
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DateChip() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.86f),
            tonalElevation = 0.dp,
        ) {
            Text(
                text = "Today",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF60706B),
            )
        }
    }
}

@Composable
private fun ChatBubble(
    item: ChatTimelineItem,
    selected: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val alignment = when {
        item.system -> Alignment.Center
        item.mine -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val bubbleColor = when {
        item.system -> Color(0xFFE6F3EF)
        item.deliveryState == ChatDeliveryState.Failed -> Color(0xFFFFDCDD)
        item.mine -> Color(0xFFD8F3CE)
        else -> Color.White
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            onClick = onClick,
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (item.mine || item.system) 14.dp else 2.dp,
                bottomEnd = if (item.mine || item.system) 2.dp else 14.dp,
            ),
            color = if (selected) bubbleColor.copy(alpha = 0.72f) else bubbleColor,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!item.mine && !item.system) {
                    Text(
                        text = item.senderId,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF00856F),
                        fontWeight = FontWeight.Bold,
                    )
                }
                when (item.kind) {
                    ChatTimelineKind.Text -> {
                        Text(text = item.text, style = MaterialTheme.typography.bodyLarge)
                    }
                    ChatTimelineKind.Image,
                    ChatTimelineKind.Gif -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item.mediaLocalPath?.takeIf { it.isNotBlank() }?.let { localPath ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(localPath)
                                        .crossfade(true)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = if (item.kind == ChatTimelineKind.Gif) "GIF preview" else "Image preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 240.dp)
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                            } ?: Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.kind == ChatTimelineKind.Gif) Icons.Filled.Gif else Icons.Filled.Image,
                                    contentDescription = null,
                                    tint = Color(0xFF00856F),
                                )
                                Text(
                                    text = if (item.kind == ChatTimelineKind.Gif) "Downloading GIF..." else "Downloading image...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF60706B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.reaction?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = item.timeMillis.chatTime(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF75857F),
                    )
                    Text(
                        text = when (item.deliveryState) {
                            ChatDeliveryState.Sending -> " ◷"
                            ChatDeliveryState.Sent -> " ✓"
                            ChatDeliveryState.Delivered -> " ✓✓"
                            ChatDeliveryState.Read -> " ✓✓"
                            ChatDeliveryState.Failed -> " !"
                            ChatDeliveryState.None -> ""
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = when (item.deliveryState) {
                            ChatDeliveryState.Read -> Color(0xFF1BB8E8)
                            ChatDeliveryState.Failed -> Color(0xFFC62828)
                            else -> Color(0xFF75857F)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionPicker(
    messageId: String,
    onReactionClick: (String, String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ChatReactions.forEach { reaction ->
                    AssistChip(
                        onClick = { onReactionClick(messageId, reaction) },
                        label = { Text(reaction) },
                        leadingIcon = { Icon(Icons.Filled.TagFaces, contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onGifClick: () -> Unit,
    enabled: Boolean,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
        color = Color(0xFFE7DDD1),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text("Message") },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(28.dp),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                IconButton(
                    onClick = onGifClick,
                    enabled = enabled,
                ) {
                    Icon(Icons.Filled.Gif, contentDescription = "Send GIF")
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                IconButton(
                    onClick = onSendClick,
                    enabled = enabled && text.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                }
            }
        }
    }
}

private fun Long.chatTime(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(this))

private fun Context.copyGifUriToCache(uri: Uri): File {
    val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
        }
        ?.takeIf { it.isNotBlank() }
        ?: "chat-${UUID.randomUUID()}.gif"
    val safeName = displayName
        .substringAfterLast('/')
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .let { if (it.endsWith(".gif", ignoreCase = true)) it else "$it.gif" }
    val output = File(cacheDir, "chat-gifs/${UUID.randomUUID()}-$safeName")
    output.parentFile?.mkdirs()
    contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "Unable to open GIF" }
        output.outputStream().use { outputStream -> input.copyTo(outputStream) }
    }
    return output
}

@Preview(showBackground = true)
@Composable
private fun ChatLabScreenPreview() {
    ChatLabScreen(
        mode = ChatMode.Direct,
        userId = "a1",
        onUserIdChange = {},
        credential = "123456",
        onCredentialChange = {},
        authMode = ChatAuthMode.Password,
        onAuthModeChange = {},
        targetId = "a2",
        onTargetIdChange = {},
        groupName = "Agora Demo Group",
        onGroupNameChange = {},
        messageText = "",
        onMessageTextChange = {},
        status = "Logged in as a1",
        isBusy = false,
        isLoggedIn = true,
        isConnected = true,
        timeline = listOf(
            ChatTimelineItem("1", "a1", "Hello from Chat SDK", mine = true, deliveryState = ChatDeliveryState.Read),
            ChatTimelineItem("2", "a2", "This is a real chat conversation", mine = false),
        ),
        remoteTypingUser = null,
        peerPresence = "online",
        selectedMessageId = null,
        onSelectMessage = {},
        onRegisterClick = {},
        onLoginClick = {},
        onLogoutClick = {},
        onRefreshHistoryClick = {},
        onCreateGroupClick = {},
        onJoinGroupClick = {},
        onSendClick = {},
        onGifPicked = {},
        onReactionClick = { _, _ -> },
        snackbarHostState = SnackbarHostState(),
    )
}
