package io.agora.api.example.compose.samples

import android.Manifest
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.agora.api.example.compose.R
import io.agora.api.example.compose.data.SettingPreferences
import io.agora.api.example.compose.ui.common.AudioStatsInfo
import io.agora.api.example.compose.ui.common.DropdownMenuRaw
import io.agora.api.example.compose.ui.common.SliderRaw
import io.agora.api.example.compose.ui.common.SwitchRaw
import io.agora.api.example.compose.utils.AgoraConfig
import io.agora.api.example.compose.utils.TokenUtils
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun JoinChannelAudio() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var isJoined by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }
    var isFetchingToken by remember { mutableStateOf(false) }
    var isLeaving by remember { mutableStateOf(false) }
    var permissionPending by remember { mutableStateOf(false) }
    var tokenJob by remember { mutableStateOf<Job?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var channelName by rememberSaveable { mutableStateOf("") }
    var localUid by remember { mutableIntStateOf(0) }
    var videoIdList by remember { mutableStateOf(listOf<Int>()) }
    val statsMap = remember { mutableStateMapOf<Int, AudioStatsInfo>() }
    var audioRoute by remember { mutableIntStateOf(Constants.AUDIO_ROUTE_SPEAKERPHONE) }

    fun resetSession() {
        isJoined = false
        isJoining = false
        isFetchingToken = false
        isLeaving = false
        localUid = 0
        videoIdList = emptyList()
        statsMap.clear()
    }

    val rtcEngine = remember {
        runCatching {
            lateinit var engine: RtcEngine
            fun failSession(message: String) {
                errorMessage = message
                if ((isJoined || isJoining) && !isLeaving) {
                    tokenJob?.cancel()
                    isLeaving = true
                    engine.enableInEarMonitoring(false)
                    engine.leaveChannel()
                }
            }
            engine = RtcEngine.create(RtcEngineConfig().apply {
                mAreaCode = SettingPreferences.getArea()
                mContext = context.applicationContext
                mAppId = AgoraConfig.getAppId()
                mChannelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                mEventHandler = object : IRtcEngineEventHandler() {
                    override fun onAudioRouteChanged(routing: Int) {
                        scope.launch { audioRoute = routing }
                    }

                    override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                        scope.launch {
                            if (!isJoining || isLeaving) return@launch
                            isJoining = false
                            isJoined = true
                            localUid = uid
                            videoIdList = listOf(uid) + videoIdList.filterNot { it == uid }
                            statsMap[uid] = AudioStatsInfo()
                        }
                    }

                    override fun onLeaveChannel(stats: RtcStats?) {
                        scope.launch { resetSession() }
                    }

                    override fun onUserJoined(uid: Int, elapsed: Int) {
                        scope.launch {
                            if (uid !in videoIdList) videoIdList = videoIdList + uid
                            statsMap.putIfAbsent(uid, AudioStatsInfo())
                        }
                    }

                    override fun onUserOffline(uid: Int, reason: Int) {
                        scope.launch {
                            videoIdList = videoIdList - uid
                            statsMap.remove(uid)
                        }
                    }

                    override fun onLocalAudioStats(stats: LocalAudioStats?) {
                        scope.launch {
                            statsMap[localUid]?.copy(localAudioStats = stats)?.let { statsMap[localUid] = it }
                        }
                    }

                    override fun onRemoteAudioStats(stats: RemoteAudioStats?) {
                        val uid = stats?.uid ?: return
                        scope.launch {
                            statsMap[uid]?.copy(remoteAudioStats = stats)?.let { statsMap[uid] = it }
                        }
                    }

                    override fun onError(err: Int) {
                        scope.launch { failSession("RTC error $err. Check the channel and token configuration, then retry.") }
                    }

                    override fun onConnectionStateChanged(state: Int, reason: Int) {
                        if (state == Constants.CONNECTION_STATE_FAILED) {
                            scope.launch { failSession("Connection failed (reason $reason). Please retry.") }
                        }
                    }

                    override fun onTokenPrivilegeWillExpire(token: String?) {
                        scope.launch {
                            if (!isJoined || isLeaving) return@launch
                            tokenJob = scope.launch {
                                val renewedToken = withTimeoutOrNull(15_000L) { requestAudioToken(channelName) }
                                if (renewedToken == null || engine.renewToken(renewedToken) < 0) {
                                    Toast.makeText(context, "Could not renew the RTC token. Leave and rejoin before it expires.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }

                    override fun onRequestToken() {
                        scope.launch { failSession("RTC token expired. Rejoin to request a fresh token.") }
                    }
                }
            })
            engine.apply { enableAudio() }
        }.getOrElse {
            errorMessage = "RTC engine could not initialize. Check the App ID."
            null
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            tokenJob?.cancel()
            rtcEngine?.enableInEarMonitoring(false)
            rtcEngine?.leaveChannel()
            RtcEngine.destroy()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantedMap ->
        permissionPending = false
        if (grantedMap[Manifest.permission.RECORD_AUDIO] != true) {
            errorMessage = "Microphone permission is required to join an audio call."
            return@rememberLauncherForActivityResult
        }
        val engine = rtcEngine ?: return@rememberLauncherForActivityResult
        isJoining = true
        isFetchingToken = true
        tokenJob = scope.launch {
            val token = withTimeoutOrNull(15_000L) { requestAudioToken(channelName) }
            isFetchingToken = false
            if (token == null) {
                resetSession()
                errorMessage = "Could not obtain an RTC token. Check the network and token configuration, then retry."
                return@launch
            }
            val mediaOptions = ChannelMediaOptions().apply {
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                publishCameraTrack = false
                publishMicrophoneTrack = true
                autoSubscribeAudio = true
                autoSubscribeVideo = false
            }
            engine.muteLocalAudioStream(false)
            val result = engine.joinChannel(token, channelName, 0, mediaOptions)
            if (result < 0) {
                resetSession()
                errorMessage = "Could not join (error $result). Check the channel and token configuration."
            }
        }
    }

    JoinChannelAudioView(
        rtcEngine = rtcEngine,
        videoIdList = videoIdList,
        statsMap = statsMap.toMap(),
        audioRoute = audioRoute,
        channelName = channelName,
        isJoined = isJoined,
        isBusy = isJoining || isLeaving,
        status = when {
            isLeaving -> "Leaving…"
            isFetchingToken -> "Requesting RTC token…"
            isJoining -> "Connecting…"
            isJoined -> "Connected · ${videoIdList.size} participant(s)"
            else -> "Enter a channel to start an audio call."
        },
        errorMessage = errorMessage,
        onJoinClick = {
            if (permissionPending || isJoining || isJoined || isLeaving || rtcEngine == null) return@JoinChannelAudioView
            channelName = it.trim()
            if (channelName.isBlank()) {
                errorMessage = "Enter a channel name."
                return@JoinChannelAudioView
            }
            errorMessage = null
            keyboard?.hide()
            permissionPending = true
            permissionLauncher.launch(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    arrayOf(Manifest.permission.RECORD_AUDIO)
                }
            )
        },
        onLeaveClick = {
            if (isLeaving) return@JoinChannelAudioView
            tokenJob?.cancel()
            if (isFetchingToken) {
                resetSession()
            } else {
                isLeaving = true
                rtcEngine?.enableInEarMonitoring(false)
                rtcEngine?.leaveChannel()
            }
        }
    )
}

private suspend fun requestAudioToken(channel: String): String? =
    suspendCancellableCoroutine { continuation ->
        TokenUtils.gen(channel, 0) { token ->
            if (continuation.isActive) continuation.resume(token)
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinChannelAudioView(
    videoIdList: List<Int>,
    statsMap: Map<Int, AudioStatsInfo> = mapOf(),
    rtcEngine: RtcEngine? = null,
    channelName: String = "",
    audioRoute: Int = Constants.AUDIO_ROUTE_SPEAKERPHONE,
    isJoined: Boolean = false,
    isBusy: Boolean = false,
    status: String = "Enter a channel to start an audio call.",
    errorMessage: String? = null,
    onJoinClick: (String) -> Unit = {},
    onLeaveClick: () -> Unit = {}
) {
    val context = LocalContext.current
    var routeSelectionRevision by remember { mutableIntStateOf(0) }
    var channelText by rememberSaveable(channelName) { mutableStateOf(channelName) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var statsExpanded by rememberSaveable { mutableStateOf(false) }
    var micMuted by remember(isJoined) { mutableStateOf(false) }
    var inEarOpen by remember(isJoined) { mutableStateOf(false) }
    var inEarVolume by remember { mutableStateOf(1f) }
    var playoutVolume by remember { mutableStateOf(1f) }
    var recordingVolume by remember { mutableStateOf(1f) }
    var selectedScenario by remember { mutableIntStateOf(Constants.AUDIO_SCENARIO_DEFAULT) }
    var selectedAudioProfile by remember { mutableIntStateOf(Constants.AUDIO_PROFILE_DEFAULT) }
    var selectedChannelProfile by remember { mutableIntStateOf(Constants.CHANNEL_PROFILE_COMMUNICATION) }
    val dark = Color(0xFF101318)
    val tile = Color(0xFF171C24)
    val control = Color(0xFF2D333D)

    Box(Modifier.fillMaxSize().background(dark)) {
        if (!isJoined && !isBusy) {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp).imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 4.dp) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Join an audio room", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text("Enter a channel name to talk with your microphone and hear other participants.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = channelText, onValueChange = { channelText = it },
                            label = { Text("Channel name") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)
                        )
                        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Button(onClick = { onJoinClick(channelText) }, enabled = channelText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(8.dp)) {
                            Text("Join now")
                        }
                        TextButton(onClick = { settingsOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Settings, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Audio settings")
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().navigationBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(color = Color.Black.copy(alpha = 0.58f), shape = RoundedCornerShape(8.dp), contentColor = Color.White) {
                    Column(Modifier.padding(12.dp, 8.dp)) {
                        Text(channelName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(if (isBusy) status else "${videoIdList.size} participant${if (videoIdList.size == 1) "" else "s"} · Audio only",
                            style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (videoIdList.isEmpty()) item {
                        Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                    items(videoIdList.chunked(2)) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { uid ->
                                val isLocal = uid == videoIdList.firstOrNull()
                                Surface(modifier = Modifier.weight(1f), color = tile, shape = RoundedCornerShape(14.dp), contentColor = Color.White) {
                                    Column(Modifier.padding(20.dp).heightIn(min = 180.dp), verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(color = control, shape = CircleShape, modifier = Modifier.size(64.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(if (isLocal && micMuted) Icons.Default.MicOff else Icons.Default.Person,
                                                    contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Text(if (isLocal) "You" else "Participant", style = MaterialTheme.typography.titleMedium)
                                        Text("UID ${uid.toLong() and 0xffffffffL}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.65f))
                                        if (isLocal && micMuted) Text("Microphone muted", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(12.dp), contentColor = Color.White) {
                    Column(Modifier.padding(14.dp, 10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Call stats", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("Audio quality and connection", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.68f))
                            }
                            IconButton(onClick = { statsExpanded = !statsExpanded }) {
                                Icon(if (statsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (statsExpanded) "Collapse call stats" else "Expand call stats")
                            }
                        }
                        if (statsExpanded) Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (statsMap.isEmpty()) Text("Stats will appear after audio starts flowing.", style = MaterialTheme.typography.bodySmall)
                            videoIdList.forEachIndexed { index, uid ->
                                val stats = statsMap[uid]
                                val details = if (index == 0) stats?.localAudioStats?.let {
                                    "Send ${it.sentBitrate} kbps · ${it.sentSampleRate} Hz · ${it.numChannels} channel(s)"
                                } else stats?.remoteAudioStats?.let {
                                    "Receive ${it.receivedBitrate} kbps · ${it.receivedSampleRate} Hz · loss ${it.audioLossRate}%"
                                }
                                Text("${if (index == 0) "You" else "Participant"} · UID ${uid.toLong() and 0xffffffffL}\n${details ?: "Waiting for audio stats…"}",
                                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f))
                            }
                        }
                    }
                }
                Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(12.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Row(Modifier.padding(14.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledIconButton(onClick = {
                            val muted = !micMuted
                            if (rtcEngine?.muteLocalAudioStream(muted) == Constants.ERR_OK) micMuted = muted
                        }, enabled = isJoined && !isBusy, modifier = Modifier.size(48.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (micMuted) MaterialTheme.colorScheme.error else control, contentColor = Color.White)) {
                            Icon(if (micMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone")
                        }
                        FilledIconButton(onClick = { settingsOpen = true }, enabled = !isBusy, modifier = Modifier.size(48.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = control, contentColor = Color.White)) {
                            Icon(Icons.Default.Settings, contentDescription = "Audio settings")
                        }
                        FilledIconButton(onClick = onLeaveClick, modifier = Modifier.size(56.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White)) {
                            Icon(Icons.Default.CallEnd, contentDescription = "Leave channel")
                        }
                    }
                }
            }
        }
    }
    if (settingsOpen) {
        ModalBottomSheet(onDismissRequest = { settingsOpen = false }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Audio settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { settingsOpen = false }) { Icon(Icons.Default.Close, contentDescription = "Close audio settings") }
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).navigationBarsPadding(), state = rememberLazyListState()) {
            item {
                key(audioRoute, routeSelectionRevision) {
                DropdownMenuRaw(
                    title = "Audio Route",
                    options = listOf(
                        "Speaker" to Constants.AUDIO_ROUTE_SPEAKERPHONE,
                        "Headset" to Constants.AUDIO_ROUTE_HEADSET,
                        "Earphone" to Constants.AUDIO_ROUTE_EARPIECE,
                        "Bluetooth" to Constants.AUDIO_ROUTE_BLUETOOTH_DEVICE_HFP
                    ),
                    enable = isJoined && !isBusy,
                    selectedValue = audioRoute
                ) { _, option ->
                    val ret = when (option.second) {
                        Constants.AUDIO_ROUTE_SPEAKERPHONE -> rtcEngine?.setEnableSpeakerphone(true)
                        Constants.AUDIO_ROUTE_EARPIECE -> rtcEngine?.setEnableSpeakerphone(false)
                        else -> rtcEngine?.setRouteInCommunicationMode(option.second)
                    }
                    Log.d("JoinChannelAudio", "Audio route ${option.first}: result=$ret")
                    if (ret != Constants.ERR_OK) {
                        Toast.makeText(context, "Audio route unavailable. Connect the selected headset and try again.", Toast.LENGTH_LONG).show()
                        routeSelectionRevision++
                    }
                }
            }
            }
            item {
                key(isJoined) {
                Column {

                    SwitchRaw(title = "InEar Monitor", checked = inEarOpen, enable = isJoined && !isBusy) {
                        inEarOpen = it
                        rtcEngine?.enableInEarMonitoring(it)
                    }
                    if (inEarOpen) {
                        SliderRaw(title = "InEar Monitor Vol", value = inEarVolume, enable = isJoined && !isBusy) {
                            inEarVolume = it
                            rtcEngine?.setInEarMonitoringVolume((it * 100).toInt())
                        }
                    }
                }
            }
            }
            item {
                SliderRaw(title = "Playout Vol", value = playoutVolume, enable = !isBusy){
                    playoutVolume = it
                    rtcEngine?.adjustPlaybackSignalVolume((it * 100).toInt())
                }
            }
            item {
                SliderRaw(title = "Recording Vol", value = recordingVolume, enable = !isBusy){
                    recordingVolume = it
                    rtcEngine?.adjustRecordingSignalVolume((it * 100).toInt())
                }
            }
            item {
                DropdownMenuRaw(
                    title = "Scenario",
                    options = listOf(
                        "Default" to Constants.AUDIO_SCENARIO_DEFAULT,
                        "Game Streaming" to Constants.AUDIO_SCENARIO_GAME_STREAMING,
                        "Chatroom" to Constants.AUDIO_SCENARIO_CHATROOM,
                        "Chorus" to Constants.AUDIO_SCENARIO_CHORUS,
                        "Meeting" to Constants.AUDIO_SCENARIO_MEETING,
                    ),
                    selectedValue = selectedScenario,
                    enable = !isBusy
                ) { _, option ->
                    val result = rtcEngine?.setAudioScenario(option.second)
                    if (result == Constants.ERR_OK) selectedScenario = option.second
                    Log.d("JoinChannelAudio", "setAudioScenario(${option.second}) returned $result")
                }
            }
            item {
                DropdownMenuRaw(
                    title = "Audio Profile",
                    options = listOf(
                        "Default" to Constants.AUDIO_PROFILE_DEFAULT,
                        "Speech Standard" to Constants.AUDIO_PROFILE_SPEECH_STANDARD,
                        "Music Standard" to Constants.AUDIO_PROFILE_MUSIC_STANDARD,
                        "Music Standard Stereo" to Constants.AUDIO_PROFILE_MUSIC_STANDARD_STEREO,
                        "Music High Quality" to Constants.AUDIO_PROFILE_MUSIC_HIGH_QUALITY,
                        "Music High Quality Stereo" to Constants.AUDIO_PROFILE_MUSIC_HIGH_QUALITY_STEREO,
                    ),
                    selectedValue = selectedAudioProfile,
                    enable = !isBusy
                ) { _, option ->
                    val result = rtcEngine?.setAudioProfile(option.second)
                    if (result == Constants.ERR_OK) selectedAudioProfile = option.second
                    Log.d("JoinChannelAudio", "setAudioProfile(${option.second}) returned $result")
                }
            }
            item {
                DropdownMenuRaw(
                    title = "Channel Profile",
                    options = listOf(
                        "Communication" to Constants.CHANNEL_PROFILE_COMMUNICATION,
                        "Live Broadcasting" to Constants.CHANNEL_PROFILE_LIVE_BROADCASTING,
                        "Game" to Constants.CHANNEL_PROFILE_GAME,
                        "Cloud Gaming" to Constants.CHANNEL_PROFILE_CLOUD_GAMING,
                        "Communication 1v1" to Constants.CHANNEL_PROFILE_COMMUNICATION_1v1,
                    ),
                    selectedValue = selectedChannelProfile,
                    enable = !isJoined && !isBusy,
                ) { _, option ->
                    if (rtcEngine?.setChannelProfile(option.second) == Constants.ERR_OK) selectedChannelProfile = option.second
                }
            }
            }
        }
    }
}

@Preview
@Composable
private fun JoinChannelAudioViewPreview() {
    JoinChannelAudioView(
        listOf(0, 1, 2, 3),
        mapOf(
            0 to AudioStatsInfo(
                localAudioStats = IRtcEngineEventHandler.LocalAudioStats().apply {
                    numChannels = 2
                    sentSampleRate = 48000
                    sentBitrate = 128
                },
            ),
            1 to AudioStatsInfo(),
            2 to AudioStatsInfo(),
            3 to AudioStatsInfo()
        )
    )
}
