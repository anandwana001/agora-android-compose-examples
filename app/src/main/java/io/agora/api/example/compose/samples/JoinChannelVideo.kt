package io.agora.api.example.compose.samples

import android.Manifest
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.agora.api.example.compose.utils.AgoraConfig
import io.agora.api.example.compose.R
import io.agora.api.example.compose.data.SettingPreferences
import io.agora.api.example.compose.ui.theme.APIExampleComposeTheme
import io.agora.api.example.compose.ui.common.VideoCallApiEvent
import io.agora.api.example.compose.ui.common.VideoCallRoomView
import io.agora.api.example.compose.ui.common.VideoCell
import io.agora.api.example.compose.ui.common.VideoStatsInfo
import io.agora.api.example.compose.utils.TokenUtils
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume


private data class CallApiEvent(
    val elapsedMs: Long,
    val text: String
)

@Composable
fun JoinChannelVideo() {
    val tag = "JoinChannelVideo"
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
    var isMicMuted by remember { mutableStateOf(false) }
    var isCameraOff by remember { mutableStateOf(false) }
    var joinRequestedAt by remember { mutableLongStateOf(0L) }
    var tokenRequestedAt by remember { mutableLongStateOf(0L) }
    val statsMap  = remember { mutableStateMapOf(0 to VideoStatsInfo()) }
    val apiEvents = remember { mutableStateListOf<CallApiEvent>() }

    fun trackApi(text: String) {
        val elapsed = if (joinRequestedAt > 0L) {
            SystemClock.elapsedRealtime() - joinRequestedAt
        } else {
            0L
        }
        Log.d(tag, "$text elapsed=${elapsed}ms")
        apiEvents += CallApiEvent(elapsed, text)
        if (apiEvents.size > 16) {
            apiEvents.removeRange(0, apiEvents.size - 16)
        }
    }

    fun addVideoUid(uid: Int) {
        if (uid !in videoIdList) {
            videoIdList = videoIdList + uid
        }
        statsMap.putIfAbsent(uid, VideoStatsInfo())
    }

    val rtcEngine = remember {
        runCatching {
            lateinit var engine: RtcEngine
            engine = RtcEngine.create(RtcEngineConfig().apply {
                mAreaCode = SettingPreferences.getArea()
                mContext = context.applicationContext
                mAppId = AgoraConfig.getAppId()
                mChannelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                mEventHandler = object : IRtcEngineEventHandler() {
                override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                    super.onJoinChannelSuccess(channel, uid, elapsed)
                    Log.d(
                        tag,
                        "onJoinChannelSuccess channel=$channel uid=$uid sdkElapsed=${elapsed}ms totalElapsed=${SystemClock.elapsedRealtime() - joinRequestedAt}ms"
                    )
                    scope.launch {
                        if (!isJoining || isLeaving) return@launch
                        isJoining = false
                        trackApi("callback onJoinChannelSuccess(uid=$uid, sdk=${elapsed}ms)")
                        isJoined = true
                        localUid = uid
                        videoIdList = listOf(uid) + videoIdList.filterNot { it == 0 || it == uid }
                        addVideoUid(uid)
                    }
                }

                override fun onLeaveChannel(stats: RtcStats?) {
                    super.onLeaveChannel(stats)
                    Log.d(tag, "onLeaveChannel stats=$stats")
                    scope.launch {
                        trackApi("callback onLeaveChannel")
                        isJoined = false
                        isJoining = false
                        isLeaving = false
                        isMicMuted = false
                        isCameraOff = false
                        localUid = 0
                        videoIdList = emptyList()
                        statsMap.clear()
                    }
                }

                override fun onUserJoined(uid: Int, elapsed: Int) {
                    super.onUserJoined(uid, elapsed)
                    Log.d(tag, "onUserJoined uid=$uid elapsed=${elapsed}ms")
                    scope.launch {
                        trackApi("callback onUserJoined(uid=$uid, sdk=${elapsed}ms)")
                        addVideoUid(uid)
                    }
                }

                override fun onRemoteVideoStateChanged(
                    uid: Int,
                    state: Int,
                    reason: Int,
                    elapsed: Int
                ) {
                    super.onRemoteVideoStateChanged(uid, state, reason, elapsed)
                    Log.d(tag, "onRemoteVideoStateChanged uid=$uid state=$state reason=$reason elapsed=${elapsed}ms")
                    if (state == Constants.REMOTE_VIDEO_STATE_DECODING) {
                        Log.d(
                            tag,
                            "remoteVideoDecoding uid=$uid totalElapsed=${SystemClock.elapsedRealtime() - joinRequestedAt}ms"
                        )
                        scope.launch {
                            trackApi("callback remoteVideoDecoding(uid=$uid)")
                            addVideoUid(uid)
                        }
                    }
                }

                override fun onUserOffline(uid: Int, reason: Int) {
                    super.onUserOffline(uid, reason)
                    Log.d(tag, "onUserOffline uid=$uid reason=$reason")
                    scope.launch {
                        trackApi("callback onUserOffline(uid=$uid, reason=$reason)")
                        videoIdList = videoIdList - uid
                        statsMap.remove(uid)
                    }
                }

                override fun onRtcStats(stats: RtcStats?) {
                    super.onRtcStats(stats)
                    scope.launch {
                        statsMap[localUid]?.copy(rtcStats = stats)?.let {
                            statsMap[localUid] = it
                        }
                    }
                }

                override fun onLocalVideoStats(
                    source: Constants.VideoSourceType?,
                    stats: LocalVideoStats?
                ) {
                    super.onLocalVideoStats(source, stats)
                    scope.launch {
                        statsMap[localUid]?.copy(localVideoStats = stats)?.let {
                            statsMap[localUid] = it
                        }
                    }
                }

                override fun onLocalAudioStats(stats: LocalAudioStats?) {
                    super.onLocalAudioStats(stats)
                    scope.launch {
                        statsMap[localUid]?.copy(localAudioStats = stats)?.let {
                            statsMap[localUid] = it
                        }
                    }
                }

                override fun onRemoteVideoStats(stats: RemoteVideoStats?) {
                    super.onRemoteVideoStats(stats)
                    val uid = stats?.uid ?: return
                    scope.launch {
                        statsMap[uid]?.copy(remoteVideoStats = stats)?.let {
                            statsMap[uid] = it
                        }
                    }
                }

                override fun onRemoteAudioStats(stats: RemoteAudioStats?) {
                    super.onRemoteAudioStats(stats)
                    val uid = stats?.uid ?: return
                    scope.launch {
                        statsMap[uid]?.copy(remoteAudioStats = stats)?.let {
                            statsMap[uid] = it
                        }
                    }
                }

                override fun onNetworkQuality(uid: Int, txQuality: Int, rxQuality: Int) {
                    super.onNetworkQuality(uid, txQuality, rxQuality)
                    Log.d(tag, "onNetworkQuality uid=$uid tx=$txQuality rx=$rxQuality")
                }

                override fun onConnectionStateChanged(state: Int, reason: Int) {
                    super.onConnectionStateChanged(state, reason)
                    Log.d(tag, "onConnectionStateChanged state=$state reason=$reason")
                    scope.launch {
                        trackApi("callback connectionState(state=$state, reason=$reason)")
                        if (state == Constants.CONNECTION_STATE_FAILED &&
                            (isJoined || isJoining) && !isLeaving) {
                            errorMessage = "Connection failed (reason $reason). Try joining again."
                            isLeaving = true
                            engine.stopPreview()
                            engine.leaveChannel()
                        }
                    }
                }

                override fun onError(err: Int) {
                    super.onError(err)
                    Log.e(tag, "onError err=$err")
                    scope.launch {
                        trackApi("callback onError(err=$err)")
                        errorMessage = "RTC error $err. Check the channel and credentials, then try again."
                        Toast.makeText(context, "RTC error: $err", Toast.LENGTH_LONG).show()
                        if (isJoining && !isLeaving) {
                            isLeaving = true
                            engine.stopPreview()
                            engine.leaveChannel()
                        }
                    }
                }
                }
            })
            engine.apply {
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
            }
        }.onFailure { error ->
            Log.e(tag, "RtcEngine initialization failed", error)
        }.getOrNull()
    }
    DisposableEffect(lifecycleOwner) {
        onDispose {
            tokenJob?.cancel()
            rtcEngine?.stopPreview()
            rtcEngine?.leaveChannel()
            RtcEngine.destroy()
        }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestMultiplePermissions()) { grantedMap ->
            permissionPending = false
            val allGranted = grantedMap[Manifest.permission.RECORD_AUDIO] == true &&
                grantedMap[Manifest.permission.CAMERA] == true
            if (allGranted) {
                val engine = rtcEngine
                if (engine == null) {
                    Toast.makeText(context, "RTC engine failed to initialize", Toast.LENGTH_LONG).show()
                    return@rememberLauncherForActivityResult
                }
                // Permission is granted
                Toast.makeText(context, R.string.permission_granted, Toast.LENGTH_LONG).show()
                joinRequestedAt = SystemClock.elapsedRealtime()
                apiEvents.clear()
                isJoining = true
                videoIdList = listOf(0)
                statsMap[0] = VideoStatsInfo()
                val mediaOptions = ChannelMediaOptions().apply {
                    channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishCameraTrack = true
                    publishMicrophoneTrack = true
                    autoSubscribeAudio = true
                    autoSubscribeVideo = true
                }
                tokenRequestedAt = SystemClock.elapsedRealtime()
                isFetchingToken = true
                trackApi("api TokenUtils.gen(channel=$channelName, uid=0)")
                tokenJob = scope.launch {
                    val token = withTimeoutOrNull(15_000L) { requestRtcToken(channelName, 0) }
                    isFetchingToken = false
                    Log.d(
                        tag,
                        "Token returned empty=${token.isNullOrBlank()} elapsed=${SystemClock.elapsedRealtime() - tokenRequestedAt}ms"
                    )
                    if (token == null) {
                        trackApi("callback token failed")
                        engine.stopPreview()
                        isJoining = false
                        errorMessage = "Could not obtain an RTC token. Check the network and token configuration, then retry."
                        videoIdList = emptyList()
                        statsMap.clear()
                        Toast.makeText(context, "RTC token generation failed", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    trackApi("api joinChannel(profile=COMMUNICATION, publish camera+mic, auto subscribe)")
                    trackApi("api startPreview()")
                    engine.startPreview()
                    engine.muteLocalAudioStream(false)
                    engine.muteLocalVideoStream(false)
                    val result = engine.joinChannel(token, channelName, 0, mediaOptions)
                    trackApi("api joinChannel returned $result")
                    if (result < 0) {
                        engine.stopPreview()
                        isJoining = false
                        videoIdList = emptyList()
                        statsMap.clear()
                        errorMessage = "Could not join (error $result). Check the channel and token configuration."
                    }
                }

            } else {
                errorMessage = "Camera and microphone permissions are required to join."
                // Permission is denied
                Toast.makeText(context, R.string.permission_denied, Toast.LENGTH_LONG).show()
            }
        }

    JoinChannelVideoView(
        channelName = channelName,
        isJoined = isJoined,
        onJoinClick = {
            if (permissionPending || isJoining || isJoined || isLeaving) return@JoinChannelVideoView
            if (rtcEngine == null) {
                Toast.makeText(context, "RTC engine failed to initialize", Toast.LENGTH_LONG).show()
                return@JoinChannelVideoView
            }
            channelName = it.trim()
            if (channelName.isBlank()) return@JoinChannelVideoView
            errorMessage = null
            permissionPending = true
            keyboard?.hide()
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA
                )
            )
        },
        onLeaveClick = {
            if (isLeaving) return@JoinChannelVideoView
            tokenJob?.cancel()
            if (isFetchingToken) {
                isFetchingToken = false
                isJoining = false
                videoIdList = emptyList()
                statsMap.clear()
                rtcEngine?.stopPreview()
                return@JoinChannelVideoView
            }
            isLeaving = true
            isMicMuted = false
            isCameraOff = false
            trackApi("api stopPreview()")
            rtcEngine?.stopPreview()
            trackApi("api leaveChannel()")
            rtcEngine?.leaveChannel()
        },
        isMicMuted = isMicMuted,
        isCameraOff = isCameraOff,
        onMicClick = {
            isMicMuted = !isMicMuted
            trackApi("api muteLocalAudioStream($isMicMuted)")
            rtcEngine?.muteLocalAudioStream(isMicMuted)
        },
        onCameraClick = {
            val cameraOff = !isCameraOff
            isCameraOff = cameraOff
            trackApi("api muteLocalVideoStream($cameraOff)")
            rtcEngine?.muteLocalVideoStream(cameraOff)
        },
        videoIdList = videoIdList,
        statsMap = statsMap.toMap(),
        apiEvents = apiEvents.toList(),
        connectionStatus = when {
            isLeaving -> "Leaving…"
            isJoining -> "Connecting…"
            else -> null
        },
        errorMessage = errorMessage,
        setupVideo = { view, id, _ ->
            val engine = rtcEngine ?: return@JoinChannelVideoView
            val canvas = VideoCanvas(view, Constants.RENDER_MODE_HIDDEN, id)
            if (id == localUid) {
                trackApi("api setupLocalVideo(uid=$id)")
                engine.setupLocalVideo(canvas)
            } else {
                trackApi("api setupRemoteVideo(uid=$id)")
                engine.setupRemoteVideo(canvas)
            }
        }
    )
}

private suspend fun requestRtcToken(channelName: String, uid: Int): String? =
    suspendCancellableCoroutine { continuation ->
        TokenUtils.gen(channelName, uid) { token ->
            if (continuation.isActive) {
                continuation.resume(token)
            }
        }
    }

@Preview(
    name = "Join video - pre join",
    showBackground = true,
    widthDp = 390,
    heightDp = 720
)
@Composable
private fun JoinChannelVideoPreJoinPreview() {
    APIExampleComposeTheme {
        JoinChannelVideoView(
            channelName = "daily-sync",
            isJoined = false,
            onJoinClick = {},
            onLeaveClick = {},
            isMicMuted = false,
            isCameraOff = false,
            onMicClick = {},
            onCameraClick = {},
            videoIdList = emptyList(),
            apiEvents = emptyList(),
            setupVideo = { _, _, _ -> }
        )
    }
}

@Preview(
    name = "Join video - in call",
    showBackground = true,
    widthDp = 390,
    heightDp = 720
)
@Composable
private fun JoinChannelVideoInCallPreview() {
    APIExampleComposeTheme {
        JoinChannelVideoView(
            channelName = "daily-sync",
            isJoined = true,
            onJoinClick = {},
            onLeaveClick = {},
            isMicMuted = false,
            isCameraOff = false,
            onMicClick = {},
            onCameraClick = {},
            videoIdList = emptyList(),
            apiEvents = emptyList(),
            setupVideo = { _, _, _ -> }
        )
    }
}

@Preview(
    name = "Join video - muted controls",
    showBackground = true,
    backgroundColor = 0xFF101318,
    widthDp = 390,
    heightDp = 160
)
@Composable
private fun JoinChannelVideoControlsPreview() {
    APIExampleComposeTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CallBackground),
            contentAlignment = Alignment.Center
        ) {
            CallControls(
                isMicMuted = true,
                isCameraOff = true,
                onMicClick = {},
                onCameraClick = {},
                onLeaveClick = {}
            )
        }
    }
}

@Preview(
    name = "Join video - expanded stats",
    showBackground = true,
    backgroundColor = 0xFF101318,
    widthDp = 390,
    heightDp = 260
)
@Composable
private fun JoinChannelVideoStatsPreview() {
    APIExampleComposeTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CallBackground),
            contentAlignment = Alignment.Center
        ) {
            CallStatsPanel(
                statsMap = mapOf(1001 to VideoStatsInfo()),
                apiEvents = listOf(
                    CallApiEvent(0, "api startPreview()"),
                    CallApiEvent(220, "api joinChannel(profile=COMMUNICATION)"),
                    CallApiEvent(830, "callback remoteVideoDecoding(uid=1001)")
                ),
                expanded = true,
                onExpandedChange = {}
            )
        }
    }
}

@Composable
private fun JoinChannelVideoView(
    channelName: String,
    isJoined: Boolean,
    onJoinClick: (String) -> Unit,
    onLeaveClick: () -> Unit,
    isMicMuted: Boolean,
    isCameraOff: Boolean,
    onMicClick: () -> Unit,
    onCameraClick: () -> Unit,
    videoIdList: List<Int>,
    setupVideo: (View, Int, Boolean) -> Unit,
    statsMap : Map<Int, VideoStatsInfo> = emptyMap(),
    apiEvents: List<CallApiEvent> = emptyList(),
    connectionStatus: String? = null,
    errorMessage: String? = null
) {
    VideoCallRoomView(
        channelName = channelName,
        isJoined = isJoined,
        onJoinClick = onJoinClick,
        onLeaveClick = onLeaveClick,
        isMicMuted = isMicMuted,
        isCameraOff = isCameraOff,
        onMicClick = onMicClick,
        onCameraClick = onCameraClick,
        videoIdList = videoIdList,
        setupVideo = setupVideo,
        statsMap = statsMap,
        apiEvents = apiEvents.map { VideoCallApiEvent(it.elapsedMs, it.text) },
        connectionStatus = connectionStatus
    ) {
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun MeetVideoGrid(
    modifier: Modifier = Modifier,
    videoIdList: List<Int>,
    isCameraOff: Boolean,
    setupVideo: (View, Int, Boolean) -> Unit
) {
    val visibleIds = videoIdList.ifEmpty { listOf(0) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        visibleIds.chunked(2).forEach { rowIds ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowIds.forEachIndexed { index, id ->
                    MeetVideoTile(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(if (visibleIds.size == 1) 0.72f else 0.78f),
                        id = id,
                        isLocal = videoIdList.indexOf(id) == 0,
                        isCameraOff = isCameraOff && videoIdList.indexOf(id) == 0,
                        setupVideo = setupVideo
                    )
                    if (rowIds.size == 1 && index == 0) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetVideoTile(
    modifier: Modifier = Modifier,
    id: Int,
    isLocal: Boolean,
    isCameraOff: Boolean,
    setupVideo: (View, Int, Boolean) -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VideoTileBackground)
    ) {
        if (isCameraOff) {
            CameraOffPlaceholder(
                modifier = Modifier.fillMaxSize(),
                label = if (isLocal) "Camera off" else "Video unavailable"
            )
        } else {
            VideoCell(
                modifier = Modifier.fillMaxSize(),
                id = id,
                isLocal = isLocal,
                setupVideo = setupVideo
            )
        }
    }
}

@Composable
private fun CameraOffPlaceholder(
    modifier: Modifier = Modifier,
    label: String
) {
    Box(
        modifier = modifier.background(VideoTileBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ControlButton),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun PreJoinCard(
    modifier: Modifier = Modifier,
    channelName: String,
    onChannelNameChange: (String) -> Unit,
    onJoinClick: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Join a video room",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Enter a channel name to start camera, microphone, and remote video rendering.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = channelName,
                onValueChange = onChannelNameChange,
                label = { Text("Channel name") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp)
            )
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                enabled = channelName.isNotBlank(),
                onClick = onJoinClick,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Join now")
            }
        }
    }
}

@Composable
private fun CallStatusPill(
    modifier: Modifier = Modifier,
    channelName: String,
    participantCount: Int
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.58f),
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = channelName.ifBlank { "Video room" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$participantCount participant${if (participantCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun CallStatsPanel(
    modifier: Modifier = Modifier,
    statsMap: Map<Int, VideoStatsInfo>,
    apiEvents: List<CallApiEvent> = emptyList(),
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.62f),
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Call stats",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (expanded) "Live quality and Agora API timeline" else "Tap to inspect APIs and quality",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
                FilledIconButton(
                    modifier = Modifier.size(36.dp),
                    onClick = { onExpandedChange(!expanded) },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ControlButton,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse call stats" else "Expand call stats"
                    )
                }
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                if (apiEvents.isNotEmpty()) {
                    Text(
                        text = "Agora API timeline",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        apiEvents.takeLast(8).forEach { event ->
                            Text(
                                text = "+${event.elapsedMs}ms  ${event.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.84f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                val statLines = remember(statsMap) { buildStatsLines(statsMap) }
                if (statLines.isEmpty()) {
                    Text(
                        text = "Stats will appear after media starts flowing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.76f)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        statLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildStatsLines(statsMap: Map<Int, VideoStatsInfo>): List<String> {
    return statsMap.mapNotNull { (uid, info) ->
        val parts = mutableListOf<String>()
        info.localVideoStats?.let {
            parts += "${it.encodedFrameWidth}x${it.encodedFrameHeight}@${it.encoderOutputFrameRate}fps"
            parts += "video send ${it.sentBitrate}kbps"
            parts += "loss ${it.txPacketLossRate}%"
        }
        info.remoteVideoStats?.let {
            parts += "${it.width}x${it.height}@${it.decoderOutputFrameRate}fps"
            parts += "video recv ${it.receivedBitrate}kbps"
            parts += "loss ${it.packetLossRate}%"
        }
        info.localAudioStats?.let {
            parts += "audio send ${it.sentBitrate}kbps"
        }
        info.remoteAudioStats?.let {
            parts += "audio recv ${it.receivedBitrate}kbps"
            parts += "quality ${it.quality}"
        }
        info.rtcStats?.let {
            parts += "delay ${it.lastmileDelay}ms"
        }
        if (parts.isEmpty()) null else "UID $uid: ${parts.joinToString(" · ")}"
    }
}

@Composable
private fun CallControls(
    modifier: Modifier = Modifier,
    isMicMuted: Boolean,
    isCameraOff: Boolean,
    onMicClick: () -> Unit,
    onCameraClick: () -> Unit,
    onLeaveClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.68f),
        contentColor = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onMicClick,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isMicMuted) MaterialTheme.colorScheme.error else ControlButton,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone"
                )
            }
            FilledIconButton(
                onClick = onCameraClick,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isCameraOff) MaterialTheme.colorScheme.error else ControlButton,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (isCameraOff) Icons.Default.VideocamOff else Icons.Default.Videocam,
                    contentDescription = if (isCameraOff) "Turn camera on" else "Turn camera off"
                )
            }
            FilledIconButton(
                onClick = onLeaveClick,
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Leave channel"
                )
            }
        }
    }
}

private val CallBackground = Color(0xFF101318)
private val ControlButton = Color(0xFF2D333D)
private val VideoTileBackground = Color(0xFF171C24)
