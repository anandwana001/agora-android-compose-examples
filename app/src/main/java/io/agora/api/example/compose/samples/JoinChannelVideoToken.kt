package io.agora.api.example.compose.samples

import android.Manifest
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.agora.api.example.compose.utils.AgoraConfig
import io.agora.api.example.compose.R
import io.agora.api.example.compose.data.SettingPreferences
import io.agora.api.example.compose.ui.common.VideoCallApiEvent
import io.agora.api.example.compose.ui.common.VideoCallRoomView
import io.agora.api.example.compose.ui.common.VideoStatsInfo
import io.agora.api.example.compose.ui.theme.APIExampleComposeTheme
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.launch


@Composable
fun JoinChannelVideoToken() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var isJoined by rememberSaveable { mutableStateOf(false) }
    var channelName by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    var localUid by rememberSaveable { mutableIntStateOf(0) }
    var videoIdList by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var isMicMuted by rememberSaveable { mutableStateOf(false) }
    var isCameraOff by rememberSaveable { mutableStateOf(false) }
    var joinRequestedAt by remember { mutableLongStateOf(0L) }
    val statsMap = remember { mutableStateMapOf(0 to VideoStatsInfo()) }
    val apiEvents = remember { mutableStateListOf<VideoCallApiEvent>() }

    fun trackApi(text: String) {
        val elapsed = if (joinRequestedAt > 0L) {
            SystemClock.elapsedRealtime() - joinRequestedAt
        } else {
            0L
        }
        apiEvents += VideoCallApiEvent(elapsed, text)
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
        RtcEngine.create(RtcEngineConfig().apply {
            mAreaCode = SettingPreferences.getArea()
            mContext = context
            mAppId = AgoraConfig.getAppId()
            mChannelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
            mEventHandler = object : IRtcEngineEventHandler() {
                override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                    super.onJoinChannelSuccess(channel, uid, elapsed)
                    scope.launch {
                        trackApi("callback onJoinChannelSuccess(uid=$uid, sdk=${elapsed}ms)")
                        isJoined = true
                        localUid = uid
                        videoIdList = videoIdList.filterNot { it == 0 }
                        addVideoUid(uid)
                    }
                }

                override fun onLeaveChannel(stats: RtcStats?) {
                    super.onLeaveChannel(stats)
                    scope.launch {
                        trackApi("callback onLeaveChannel")
                        isJoined = false
                        localUid = 0
                        videoIdList = emptyList()
                        statsMap.clear()
                    }
                }

                override fun onUserJoined(uid: Int, elapsed: Int) {
                    super.onUserJoined(uid, elapsed)
                    scope.launch {
                        trackApi("callback onUserJoined(uid=$uid, sdk=${elapsed}ms)")
                        addVideoUid(uid)
                    }
                }

                override fun onUserOffline(uid: Int, reason: Int) {
                    super.onUserOffline(uid, reason)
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
            }
        }).apply {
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
    }
    DisposableEffect(lifecycleOwner) {
        onDispose {
            if (isJoined) {
                rtcEngine.stopPreview()
                rtcEngine.leaveChannel()
            }
            RtcEngine.destroy()
        }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestMultiplePermissions()) { grantedMap ->
            val allGranted = grantedMap.values.all { it }
            if (allGranted) {
                // Permission is granted
                Toast.makeText(context, R.string.permission_granted, Toast.LENGTH_LONG).show()
                joinRequestedAt = SystemClock.elapsedRealtime()
                apiEvents.clear()
                trackApi("api startPreview()")
                rtcEngine.startPreview()
                isJoined = true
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
                trackApi("api joinChannel(tokenProvided=${token.isNotBlank()}, profile=COMMUNICATION)")
                rtcEngine.joinChannel(token, channelName, 0, mediaOptions)

            } else {
                // Permission is denied
                Toast.makeText(context, R.string.permission_denied, Toast.LENGTH_LONG).show()
            }
        }

    JoinChannelVideoTokenView(
        channelName = channelName,
        token = token,
        isJoined = isJoined,
        onJoinClick = { channel, t ->
            channelName = channel
            token = t
            keyboard?.hide()
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA
                )
            )
        },
        onLeaveClick = {
            isMicMuted = false
            isCameraOff = false
            trackApi("api stopPreview()")
            rtcEngine.stopPreview()
            trackApi("api leaveChannel()")
            rtcEngine.leaveChannel()
        },
        isMicMuted = isMicMuted,
        isCameraOff = isCameraOff,
        onMicClick = {
            isMicMuted = !isMicMuted
            trackApi("api muteLocalAudioStream($isMicMuted)")
            rtcEngine.muteLocalAudioStream(isMicMuted)
        },
        onCameraClick = {
            val cameraOff = !isCameraOff
            isCameraOff = cameraOff
            trackApi("api muteLocalVideoStream($cameraOff)")
            rtcEngine.muteLocalVideoStream(cameraOff)
        },
        videoIdList = videoIdList,
        statsMap = statsMap.toMap(),
        apiEvents = apiEvents.toList(),
        setupVideo = { view, id, _ ->
            val canvas = VideoCanvas(view, Constants.RENDER_MODE_HIDDEN, id)
            if (id == localUid) {
                trackApi("api setupLocalVideo(uid=$id)")
                rtcEngine.setupLocalVideo(canvas)
            } else {
                trackApi("api setupRemoteVideo(uid=$id)")
                rtcEngine.setupRemoteVideo(canvas)
            }
        }
    )
}

@Preview
@Composable
private fun JoinChannelVideoTokenPreview() {
    APIExampleComposeTheme {
        JoinChannelVideoTokenView(
            channelName = "daily-sync",
            token = "",
            isJoined = false,
            onJoinClick = { _, _ -> },
            onLeaveClick = {},
            isMicMuted = false,
            isCameraOff = false,
            onMicClick = {},
            onCameraClick = {},
            videoIdList = listOf(0, 1, 2, 3),
            setupVideo = { _, _, _ -> }
        )
    }
}

@Composable
private fun JoinChannelVideoTokenView(
    channelName: String,
    token: String,
    isJoined: Boolean,
    onJoinClick: (String, String) -> Unit,
    onLeaveClick: () -> Unit,
    isMicMuted: Boolean,
    isCameraOff: Boolean,
    onMicClick: () -> Unit,
    onCameraClick: () -> Unit,
    videoIdList: List<Int>,
    setupVideo: (View, Int, Boolean) -> Unit,
    statsMap: Map<Int, VideoStatsInfo> = emptyMap(),
    apiEvents: List<VideoCallApiEvent> = emptyList()
) {
    var tokenText by rememberSaveable { mutableStateOf(token) }
    VideoCallRoomView(
        channelName = channelName,
        isJoined = isJoined,
        onJoinClick = { onJoinClick(it, tokenText) },
        onLeaveClick = onLeaveClick,
        isMicMuted = isMicMuted,
        isCameraOff = isCameraOff,
        onMicClick = onMicClick,
        onCameraClick = onCameraClick,
        videoIdList = videoIdList,
        setupVideo = setupVideo,
        title = "Join with RTC token",
        description = "Paste a generated RTC token, then join the channel with camera, microphone, and auto-subscribe enabled.",
        statsMap = statsMap,
        apiEvents = apiEvents
    ) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = tokenText,
            onValueChange = { tokenText = it },
            label = { Text("RTC token") },
            singleLine = true,
            shape = RoundedCornerShape(8.dp)
        )
    }
}
