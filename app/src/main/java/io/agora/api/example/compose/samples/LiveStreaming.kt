package io.agora.api.example.compose.samples

import android.Manifest
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.agora.api.example.compose.R
import io.agora.api.example.compose.data.SettingPreferences
import io.agora.api.example.compose.ui.common.*
import io.agora.api.example.compose.utils.AgoraConfig
import io.agora.api.example.compose.utils.FileUtils
import io.agora.api.example.compose.utils.TokenUtils
import io.agora.rtc2.*
import io.agora.rtc2.video.ImageTrackOptions
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import io.agora.rtc2.video.WatermarkOptions
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "LiveStreaming"

private fun liveEncoderConfiguration(values: Map<String, Any>) = VideoEncoderConfiguration(
    SettingPreferences.getVideoDimensions(), SettingPreferences.getVideoFrameRate(),
    VideoEncoderConfiguration.STANDARD_BITRATE, SettingPreferences.getOrientationMode()
).apply {
    advanceOptions = VideoEncoderConfiguration.AdvanceOptions().apply {
        encodingPreference = when (values["encoder"] as? Int ?: 0) {
            1 -> VideoEncoderConfiguration.ENCODING_PREFERENCE.PREFER_HARDWARE
            2 -> VideoEncoderConfiguration.ENCODING_PREFERENCE.PREFER_SOFTWARE
            else -> VideoEncoderConfiguration.ENCODING_PREFERENCE.PREFER_AUTO
        }
        compressionPreference = if (values["BFrame"] == true)
            VideoEncoderConfiguration.COMPRESSION_PREFERENCE.PREFER_QUALITY
        else VideoEncoderConfiguration.COMPRESSION_PREFERENCE.PREFER_LOW_LATENCY
    }
}

private fun liveMediaOptions(role: Int) = ChannelMediaOptions().apply {
    channelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
    clientRoleType = role
    publishCameraTrack = role == Constants.CLIENT_ROLE_BROADCASTER
    publishMicrophoneTrack = role == Constants.CLIENT_ROLE_BROADCASTER
    autoSubscribeAudio = true
    autoSubscribeVideo = true
}

@Composable
fun LiveStreaming() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var channelName by rememberSaveable { mutableStateOf("") }
    var manualToken by rememberSaveable { mutableStateOf("") }
    var selectedRole by rememberSaveable { mutableIntStateOf(Constants.CLIENT_ROLE_AUDIENCE) }
    var clientRole by remember { mutableIntStateOf(Constants.CLIENT_ROLE_AUDIENCE) }
    var localUid by remember { mutableIntStateOf(0) }
    var isJoined by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }
    var isFetchingToken by remember { mutableStateOf(false) }
    var isLeaving by remember { mutableStateOf(false) }
    var roleChangePending by remember { mutableStateOf(false) }
    var permissionAction by remember { mutableStateOf<String?>(null) }
    var micMuted by remember { mutableStateOf(false) }
    var cameraOff by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var tokenJob by remember { mutableStateOf<Job?>(null) }
    var requestedAt by remember { mutableLongStateOf(0L) }
    val hosts = remember { mutableStateListOf<Int>() }
    val statsMap = remember { mutableStateMapOf<Int, VideoStatsInfo>() }
    val apiEvents = remember { mutableStateListOf<VideoCallApiEvent>() }
    val settingsValues = remember { mutableStateMapOf<String, Any>().apply {
        put("videoScenario", Constants.VideoScenario.APPLICATION_SCENARIO_LIVESHOW)
    } }

    fun track(message: String) {
        val elapsed = if (requestedAt == 0L) 0L else SystemClock.elapsedRealtime() - requestedAt
        Log.d(TAG, message)
        apiEvents += VideoCallApiEvent(elapsed, message)
        if (apiEvents.size > 16) apiEvents.removeRange(0, apiEvents.size - 16)
    }

    fun stopPublishing(engine: RtcEngine) {
        if (settingsValues["padding"] == true) {
            engine.enableVideoImageSource(false, ImageTrackOptions(File(context.cacheDir, "live_assets/bg_blue.png").path, 15))
        }
        engine.clearVideoWatermarks()
        engine.stopPreview()
        engine.enableLocalVideo(false)
        settingsValues["padding"] = false
        settingsValues["watermark"] = false
    }

    fun resetSession() {
        isJoined = false
        isJoining = false
        isFetchingToken = false
        isLeaving = false
        roleChangePending = false
        permissionAction = null
        localUid = 0
        micMuted = false
        cameraOff = false
        hosts.clear()
        statsMap.clear()
    }

    val rtcEngine = remember {
        runCatching {
            lateinit var engine: RtcEngine
            fun failSession(message: String) {
                errorMessage = message
                if ((isJoining || isJoined) && !isLeaving) {
                    tokenJob?.cancel()
                    isLeaving = true
                    stopPublishing(engine)
                    engine.leaveChannel()
                }
            }
            engine = RtcEngine.create(RtcEngineConfig().apply {
                mContext = context.applicationContext
                mAppId = AgoraConfig.getAppId()
                mAreaCode = SettingPreferences.getArea()
                mChannelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
                mEventHandler = object : IRtcEngineEventHandler() {
                    override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                        scope.launch {
                            if (!isJoining || isLeaving) return@launch
                            localUid = uid
                            clientRole = selectedRole
                            isJoining = false
                            isJoined = true
                            statsMap.putIfAbsent(uid, VideoStatsInfo())
                            if (clientRole == Constants.CLIENT_ROLE_BROADCASTER) engine.startPreview()
                            track("Joined as ${if (clientRole == Constants.CLIENT_ROLE_BROADCASTER) "host" else "audience"} (uid=$uid)")
                        }
                    }
                    override fun onLeaveChannel(stats: RtcStats?) {
                        scope.launch { track("Left channel"); resetSession() }
                    }
                    override fun onUserJoined(uid: Int, elapsed: Int) {
                        scope.launch {
                            if ((!isJoined && !isJoining) || isLeaving) return@launch
                            if (uid !in hosts) hosts += uid
                            statsMap.putIfAbsent(uid, VideoStatsInfo())
                            track("Host joined (uid=$uid)")
                        }
                    }
                    override fun onUserOffline(uid: Int, reason: Int) {
                        scope.launch {
                            hosts.remove(uid)
                            statsMap.remove(uid)
                            track("Host left (uid=$uid)")
                        }
                    }
                    override fun onRtcStats(stats: RtcStats?) {
                        scope.launch { statsMap[localUid]?.let { statsMap[localUid] = it.copy(rtcStats = stats) } }
                    }
                    override fun onLocalVideoStats(source: Constants.VideoSourceType?, stats: LocalVideoStats?) {
                        scope.launch { statsMap[localUid]?.let { statsMap[localUid] = it.copy(localVideoStats = stats) } }
                    }
                    override fun onLocalAudioStats(stats: LocalAudioStats?) {
                        scope.launch { statsMap[localUid]?.let { statsMap[localUid] = it.copy(localAudioStats = stats) } }
                    }
                    override fun onRemoteVideoStats(stats: RemoteVideoStats?) {
                        val uid = stats?.uid ?: return
                        scope.launch { statsMap[uid]?.let { statsMap[uid] = it.copy(remoteVideoStats = stats) } }
                    }
                    override fun onRemoteAudioStats(stats: RemoteAudioStats?) {
                        val uid = stats?.uid ?: return
                        scope.launch { statsMap[uid]?.let { statsMap[uid] = it.copy(remoteAudioStats = stats) } }
                    }
                    override fun onClientRoleChanged(oldRole: Int, newRole: Int, newRoleOptions: ClientRoleOptions?) {
                        scope.launch {
                            if (!isJoined || isLeaving || (newRole == clientRole && !roleChangePending)) return@launch
                            if (newRole == Constants.CLIENT_ROLE_BROADCASTER) engine.enableLocalVideo(true)
                            val result = engine.updateChannelMediaOptions(liveMediaOptions(newRole))
                            track("Role changed to $newRole; media options returned $result")
                            roleChangePending = false
                            clientRole = newRole
                            micMuted = false
                            cameraOff = false
                            if (newRole == Constants.CLIENT_ROLE_BROADCASTER && result == 0) {
                                engine.startPreview()
                            } else {
                                stopPublishing(engine)
                                if (newRole == Constants.CLIENT_ROLE_BROADCASTER) {
                                    errorMessage = "Could not publish media (error $result). Please retry co-hosting."
                                    engine.setClientRole(Constants.CLIENT_ROLE_AUDIENCE)
                                }
                            }
                            statsMap[localUid] = VideoStatsInfo()
                        }
                    }
                    override fun onClientRoleChangeFailed(reason: Int, currentRole: Int) {
                        scope.launch {
                            roleChangePending = false
                            clientRole = currentRole
                            errorMessage = "Role change failed (reason $reason). Please retry."
                            Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
                            if (currentRole == Constants.CLIENT_ROLE_AUDIENCE) stopPublishing(engine)
                        }
                    }
                    override fun onError(err: Int) {
                        scope.launch {
                            track("RTC error $err")
                            if (isJoining) {
                                failSession("RTC error $err. Check the token and channel, then retry.")
                            } else if (isJoined && !isLeaving) {
                                Toast.makeText(context, "RTC media error $err. Check call stats; rejoin if media does not recover.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    override fun onConnectionStateChanged(state: Int, reason: Int) {
                        scope.launch {
                            track("Connection state=$state, reason=$reason")
                            if (state == Constants.CONNECTION_STATE_FAILED) failSession("Connection failed (reason $reason). Please rejoin.")
                        }
                    }
                    override fun onTokenPrivilegeWillExpire(token: String?) {
                        scope.launch {
                            if (!isJoined || isLeaving) return@launch
                            if (manualToken.isNotBlank()) {
                                Toast.makeText(context, "RTC token expires soon. Rejoin with a fresh token.", Toast.LENGTH_LONG).show()
                            } else tokenJob = scope.launch {
                                val renewed = withTimeoutOrNull(15_000L) { requestLiveToken(channelName) }
                                if (renewed == null || engine.renewToken(renewed) < 0) {
                                    Toast.makeText(context, "Token renewal failed. Leave and rejoin before expiry.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    override fun onRequestToken() {
                        scope.launch { failSession("RTC token expired. Rejoin with a fresh token.") }
                    }
                }
            })
            engine.apply {
                enableVideo()
                enableAudio()
                enableLocalVideo(false)
                setVideoEncoderConfiguration(liveEncoderConfiguration(settingsValues))
                setDualStreamMode(Constants.SimulcastStreamMode.ENABLE_SIMULCAST_STREAM,
                    SimulcastStreamConfig(VideoEncoderConfiguration.VideoDimensions(100, 100), 100, 15))
                setVideoScenario(Constants.VideoScenario.APPLICATION_SCENARIO_LIVESHOW)
            }
        }.getOrElse {
            errorMessage = "RTC engine could not initialize. Check the App ID."
            null
        }
    }

    fun join() {
        val engine = rtcEngine ?: return
        isJoining = true
        isFetchingToken = true
        errorMessage = null
        requestedAt = SystemClock.elapsedRealtime()
        apiEvents.clear()
        val role = selectedRole
        tokenJob = scope.launch {
            val token = manualToken.trim().takeIf { it.isNotEmpty() }
                ?: withTimeoutOrNull(15_000L) { requestLiveToken(channelName) }
            isFetchingToken = false
            if (token == null) {
                resetSession()
                errorMessage = "Could not obtain an RTC token. Retry, or paste a token for this channel."
                return@launch
            }
            engine.setVideoScenario(settingsValues["videoScenario"] as? Constants.VideoScenario
                ?: Constants.VideoScenario.APPLICATION_SCENARIO_LIVESHOW)
            engine.setVideoEncoderConfiguration(liveEncoderConfiguration(settingsValues))
            engine.enableLocalVideo(role == Constants.CLIENT_ROLE_BROADCASTER)
            engine.muteLocalAudioStream(false)
            engine.muteLocalVideoStream(false)
            val roleResult = engine.setClientRole(role, ClientRoleOptions().apply {
                audienceLatencyLevel = if (role == Constants.CLIENT_ROLE_AUDIENCE && settingsValues["living"] == true)
                    Constants.AUDIENCE_LATENCY_LEVEL_LOW_LATENCY else Constants.AUDIENCE_LATENCY_LEVEL_ULTRA_LOW_LATENCY
            })
            val result = if (roleResult < 0) roleResult else engine.joinChannel(token, channelName, 0, liveMediaOptions(role))
            track("Join requested as role=$role; returned $result")
            if (result < 0) {
                stopPublishing(engine)
                resetSession()
                errorMessage = "Could not join (error $result). Check the RTC token and channel."
            }
        }
    }

    fun changeRole(role: Int) {
        val engine = rtcEngine ?: return
        roleChangePending = true
        errorMessage = null
        val result = engine.setClientRole(role)
        track("setClientRole($role) returned $result")
        if (result < 0) {
            roleChangePending = false
            errorMessage = "Could not change role (error $result). Please retry."
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val action = permissionAction
        permissionAction = null
        if (action == null || isLeaving) return@rememberLauncherForActivityResult
        if (grants[Manifest.permission.CAMERA] == true && grants[Manifest.permission.RECORD_AUDIO] == true) {
            if (action == "join" && !isJoined) join()
            else if (action == "promote" && isJoined) changeRole(Constants.CLIENT_ROLE_BROADCASTER)
        } else {
            errorMessage = "Camera and microphone permission are required to host. You can still watch as an audience member."
            if (isJoined) Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            tokenJob?.cancel()
            rtcEngine?.let { stopPublishing(it); it.leaveChannel() }
            RtcEngine.destroy()
        }
    }

    val busy = isJoining || isLeaving || roleChangePending || permissionAction != null
    val videoIds = (if (isJoined && clientRole == Constants.CLIENT_ROLE_BROADCASTER) listOf(localUid) else emptyList()) + hosts
    LiveStreamingView(
        rtcEngine = rtcEngine, channelName = channelName, isJoined = isJoined,
        clientRole = clientRole, selectedRole = selectedRole, localUid = localUid,
        videoIds = videoIds, remoteUids = hosts.toList(), statsMap = statsMap.toMap(), apiEvents = apiEvents.toList(),
        settingsValues = settingsValues, manualToken = manualToken, errorMessage = errorMessage,
        isBusy = busy, micMuted = micMuted, cameraOff = cameraOff,
        connectionStatus = when {
            isLeaving -> "Leaving…"
            permissionAction != null && isJoined -> "Waiting for camera and microphone permission…"
            roleChangePending -> "Changing role…"
            isFetchingToken -> "Requesting RTC token…"
            isJoining -> "Connecting…"
            else -> null
        },
        onRoleSelected = { if (!busy) selectedRole = it },
        onTokenChanged = { manualToken = it },
        onJoinClick = {
            if (busy || isJoined || rtcEngine == null) return@LiveStreamingView
            channelName = it.trim()
            if (channelName.isBlank()) { errorMessage = "Enter a channel name."; return@LiveStreamingView }
            keyboard?.hide()
            if (selectedRole == Constants.CLIENT_ROLE_BROADCASTER) {
                permissionAction = "join"
                permissions.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            } else join()
        },
        onRoleSwitch = {
            if (!isJoined || busy) return@LiveStreamingView
            if (clientRole == Constants.CLIENT_ROLE_AUDIENCE) {
                permissionAction = "promote"
                permissions.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            } else changeRole(Constants.CLIENT_ROLE_AUDIENCE)
        },
        onLeaveClick = {
            if (isLeaving) return@LiveStreamingView
            tokenJob?.cancel()
            permissionAction = null
            if (isFetchingToken) { resetSession(); return@LiveStreamingView }
            isLeaving = true
            rtcEngine?.let { stopPublishing(it); it.leaveChannel() }
        },
        onMicClick = {
            if (!busy && rtcEngine?.muteLocalAudioStream(!micMuted) == 0) micMuted = !micMuted
        },
        onCameraClick = {
            if (!busy && rtcEngine?.muteLocalVideoStream(!cameraOff) == 0) cameraOff = !cameraOff
        }
    )
}

private suspend fun requestLiveToken(channel: String): String? = suspendCancellableCoroutine { continuation ->
    TokenUtils.gen(channel, 0) { token -> if (continuation.isActive) continuation.resume(token) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveStreamingView(
    rtcEngine: RtcEngine?, channelName: String, isJoined: Boolean, clientRole: Int, selectedRole: Int,
    localUid: Int, videoIds: List<Int>, remoteUids: List<Int>, statsMap: Map<Int, VideoStatsInfo>,
    apiEvents: List<VideoCallApiEvent>, settingsValues: MutableMap<String, Any>, manualToken: String,
    errorMessage: String?, isBusy: Boolean, micMuted: Boolean, cameraOff: Boolean, connectionStatus: String?,
    onRoleSelected: (Int) -> Unit, onTokenChanged: (String) -> Unit,
    onJoinClick: (String) -> Unit, onRoleSwitch: () -> Unit, onLeaveClick: () -> Unit,
    onMicClick: () -> Unit, onCameraClick: () -> Unit
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val host = clientRole == Constants.CLIENT_ROLE_BROADCASTER
    VideoCallRoomView(
        channelName = channelName, isJoined = isJoined, onJoinClick = onJoinClick, onLeaveClick = onLeaveClick,
        isMicMuted = micMuted, isCameraOff = cameraOff && host, onMicClick = onMicClick, onCameraClick = onCameraClick,
        videoIdList = videoIds, statsMap = statsMap, apiEvents = apiEvents,
        title = "Join a live stream", description = "Go live as a host, or watch as an audience member. Audience members can start co-hosting after joining.",
        connectionStatus = connectionStatus,
        roomStatus = "${if (host) "Host" else "Audience"} · ${videoIds.size} on stage",
        emptyRoomMessage = if (isBusy) "Connecting to the live stream…" else "Waiting for a host to go live.",
        setupVideo = { view, uid, _ ->
            val canvas = VideoCanvas(view, Constants.RENDER_MODE_HIDDEN, uid)
            if (uid == localUid && host) rtcEngine?.setupLocalVideo(canvas) else rtcEngine?.setupRemoteVideo(canvas)
        },
        inCallControls = {
            if (errorMessage != null) Text(errorMessage, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onRoleSwitch, enabled = isJoined && !isBusy) {
                    Text(if (host) "Stop co-hosting" else "Start co-hosting")
                }
                FilledIconButton(onClick = { settingsOpen = true }, enabled = !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF2D333D), contentColor = Color.White)) {
                    Icon(Icons.Default.Settings, contentDescription = "Live stream settings")
                }
            }
            if (host) VideoCallControls(
                isMicMuted = micMuted, isCameraOff = cameraOff, onMicClick = onMicClick,
                onCameraClick = onCameraClick, onLeaveClick = onLeaveClick, mediaControlsEnabled = !isBusy
            ) else FilledIconButton(onClick = onLeaveClick, modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White)) {
                Icon(Icons.Default.CallEnd, contentDescription = "Leave channel")
            }
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(selected = selectedRole == Constants.CLIENT_ROLE_BROADCASTER,
                onClick = { onRoleSelected(Constants.CLIENT_ROLE_BROADCASTER) }, label = { Text("Host") })
            FilterChip(selected = selectedRole == Constants.CLIENT_ROLE_AUDIENCE,
                onClick = { onRoleSelected(Constants.CLIENT_ROLE_AUDIENCE) }, label = { Text("Audience") })
        }
        OutlinedTextField(value = manualToken, onValueChange = onTokenChanged, label = { Text("RTC token") },
            supportingText = { Text("Optional: leave blank to request a token automatically. Tokens must match this App ID, channel, and UID 0.") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { settingsOpen = true }) { Text("Live stream settings") }
    }
    if (settingsOpen) ModalBottomSheet(onDismissRequest = { settingsOpen = false }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Live stream settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { settingsOpen = false }) { Icon(Icons.Default.Close, contentDescription = "Close live stream settings") }
        }
        LiveStreamingSettingView(
            modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).navigationBarsPadding(),
            rtcEngine = rtcEngine, role = if (isJoined) clientRole else selectedRole,
            remoteUids = remoteUids, isJoined = isJoined, values = settingsValues,
            onValueChanged = { key, value -> settingsValues[key] = value }
        )
    }
}

@Composable
private fun LiveStreamingSettingView(
    modifier: Modifier = Modifier, rtcEngine: RtcEngine?, role: Int, remoteUids: List<Int>, isJoined: Boolean,
    values: Map<String, Any>, onValueChanged: (String, Any) -> Unit
) {
    val context = LocalContext.current
    fun applySetting(key: String, value: Any, result: Int?) {
        Log.d(TAG, "$key=$value returned $result")
        if (result == 0) onValueChanged(key, value)
        else Toast.makeText(context, "Could not apply setting (error $result).", Toast.LENGTH_LONG).show()
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        DropdownMenuRaw(title = stringResource(R.string.video_scenario), options = listOf(
            "General" to Constants.VideoScenario.APPLICATION_SCENARIO_GENERAL,
            "Meeting" to Constants.VideoScenario.APPLICATION_SCENARIO_MEETING,
            "1V1" to Constants.VideoScenario.APPLICATION_SCENARIO_1V1,
            "Live Show" to Constants.VideoScenario.APPLICATION_SCENARIO_LIVESHOW),
            selectedValue = values["videoScenario"] as? Constants.VideoScenario ?: Constants.VideoScenario.APPLICATION_SCENARIO_LIVESHOW,
            enable = !isJoined) { _, option -> applySetting("videoScenario", option.second, rtcEngine?.setVideoScenario(option.second)) }
        if (role == Constants.CLIENT_ROLE_AUDIENCE) {
            LiveStreamingSwitch(title = stringResource(R.string.open_low_latency_live), checked = values["living"] == true) { enabled ->
                applySetting("living", enabled, rtcEngine?.setClientRole(role, ClientRoleOptions().apply {
                    audienceLatencyLevel = if (enabled) Constants.AUDIENCE_LATENCY_LEVEL_LOW_LATENCY else Constants.AUDIENCE_LATENCY_LEVEL_ULTRA_LOW_LATENCY
                }))
            }
        }
        if (role == Constants.CLIENT_ROLE_BROADCASTER) {
            LiveStreamingSwitch(title = stringResource(R.string.watermark), checked = values["watermark"] == true, enable = isJoined) { enabled ->
                val directory = File(context.cacheDir, "live_assets")
                FileUtils.copyFilesFromAssets(context, "agora-logo.png", directory.path)
                val result = if (enabled) rtcEngine?.addVideoWatermark(File(directory, "agora-logo.png").path, WatermarkOptions().apply {
                    positionInPortraitMode = WatermarkOptions.Rectangle(50, 50, 100, 100)
                    positionInLandscapeMode = WatermarkOptions.Rectangle(50, 50, 100, 100)
                    visibleInPreview = true
                }) else rtcEngine?.clearVideoWatermarks()
                applySetting("watermark", enabled, result)
            }
        }
        LiveStreamingSwitch(title = stringResource(R.string.low_stream), checked = values["stream"] == true) { enabled ->
            val streamType = if (enabled) Constants.VIDEO_STREAM_LOW else Constants.VIDEO_STREAM_HIGH
            val result = rtcEngine?.setRemoteDefaultVideoStreamType(streamType)
            val remoteResults = remoteUids.map { rtcEngine?.setRemoteVideoStreamType(it, streamType) }
            applySetting("stream", enabled, if (result == 0 && remoteResults.all { it == 0 }) 0 else -1)
        }
        DropdownMenuRaw(title = stringResource(R.string.encoder_type), options = listOf(
            "Auto" to 0, "Hardware" to 1, "Software" to 2), selectedValue = values["encoder"] as? Int ?: 0) { _, option ->
            val next = values.toMutableMap().apply { put("encoder", option.second) }
            applySetting("encoder", option.second, rtcEngine?.setVideoEncoderConfiguration(liveEncoderConfiguration(next)))
        }
        LiveStreamingSwitch(title = stringResource(R.string.b_frame), checked = values["BFrame"] == true) { enabled ->
            val next = values.toMutableMap().apply { put("BFrame", enabled) }
            applySetting("BFrame", enabled, rtcEngine?.setVideoEncoderConfiguration(liveEncoderConfiguration(next)))
        }
        if (role == Constants.CLIENT_ROLE_BROADCASTER) {
            LiveStreamingSwitch(title = stringResource(R.string.video_image), checked = values["padding"] == true, enable = isJoined) { enabled ->
                val directory = File(context.cacheDir, "live_assets")
                FileUtils.copyFilesFromAssets(context, "bg_blue.png", directory.path)
                applySetting("padding", enabled, rtcEngine?.enableVideoImageSource(enabled, ImageTrackOptions(File(directory, "bg_blue.png").path, 15)))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun LiveStreamingSwitch(title: String, checked: Boolean, enable: Boolean = true, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enable)
    }
}
