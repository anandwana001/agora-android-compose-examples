package io.agora.api.example.compose.ui.common

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class VideoCallApiEvent(
    val elapsedMs: Long,
    val text: String
)

@Composable
fun VideoCallRoomView(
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
    modifier: Modifier = Modifier,
    title: String = "Join a video room",
    description: String = "Enter a channel name to start camera, microphone, and remote video rendering.",
    statsMap: Map<Int, VideoStatsInfo> = emptyMap(),
    apiEvents: List<VideoCallApiEvent> = emptyList(),
    connectionStatus: String? = null,
    roomStatus: String? = null,
    emptyRoomMessage: String? = null,
    inCallControls: (@Composable () -> Unit)? = null,
    preJoinExtraContent: @Composable ColumnScope.() -> Unit = {}
) {
    var channelText by rememberSaveable(channelName) { mutableStateOf(channelName) }
    var statsExpanded by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VideoCallBackground)
    ) {
        if (isJoined || connectionStatus != null) {
            if (videoIdList.isEmpty() && emptyRoomMessage != null) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(emptyRoomMessage, color = Color.White.copy(alpha = 0.72f))
                }
            } else VideoCallGrid(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                videoIdList = videoIdList,
                isCameraOff = isCameraOff,
                setupVideo = setupVideo
            )
            VideoCallStatusPill(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp),
                channelName = channelName,
                participantCount = videoIdList.size,
                connectionStatus = connectionStatus ?: roomStatus
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VideoCallStatsPanel(
                    statsMap = statsMap,
                    apiEvents = apiEvents,
                    expanded = statsExpanded,
                    onExpandedChange = { statsExpanded = it }
                )
                if (inCallControls != null) inCallControls() else VideoCallControls(
                    isMicMuted = isMicMuted,
                    isCameraOff = isCameraOff,
                    onMicClick = onMicClick,
                    onCameraClick = onCameraClick,
                    onLeaveClick = onLeaveClick,
                    mediaControlsEnabled = connectionStatus == null
                )
            }
        } else {
            VideoCallPreJoinCard(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                title = title,
                description = description,
                channelName = channelText,
                onChannelNameChange = { channelText = it },
                onJoinClick = { onJoinClick(channelText) },
                extraContent = preJoinExtraContent
            )
        }
    }
}

@Composable
fun VideoCallControls(
    modifier: Modifier = Modifier,
    isMicMuted: Boolean,
    isCameraOff: Boolean,
    onMicClick: () -> Unit,
    onCameraClick: () -> Unit,
    onLeaveClick: () -> Unit,
    mediaControlsEnabled: Boolean = true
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
                enabled = mediaControlsEnabled,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isMicMuted) MaterialTheme.colorScheme.error else VideoCallControlButton,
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
                enabled = mediaControlsEnabled,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isCameraOff) MaterialTheme.colorScheme.error else VideoCallControlButton,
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

@Composable
fun VideoCallStatsPanel(
    modifier: Modifier = Modifier,
    statsMap: Map<Int, VideoStatsInfo>,
    apiEvents: List<VideoCallApiEvent> = emptyList(),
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
                        containerColor = VideoCallControlButton,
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
                val statLines = remember(statsMap) { buildVideoCallStatsLines(statsMap) }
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

@Composable
private fun VideoCallGrid(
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
                    val listIndex = videoIdList.indexOf(id)
                    VideoCallTile(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(if (visibleIds.size == 1) 0.72f else 0.78f),
                        id = id,
                        isLocal = listIndex == 0,
                        isCameraOff = isCameraOff && listIndex == 0,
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
private fun VideoCallTile(
    modifier: Modifier = Modifier,
    id: Int,
    isLocal: Boolean,
    isCameraOff: Boolean,
    setupVideo: (View, Int, Boolean) -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VideoCallTileBackground)
    ) {
        if (isCameraOff) {
            VideoCallCameraOffPlaceholder(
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
private fun VideoCallCameraOffPlaceholder(
    modifier: Modifier = Modifier,
    label: String
) {
    Box(
        modifier = modifier.background(VideoCallTileBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VideoCallControlButton),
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
private fun VideoCallPreJoinCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    channelName: String,
    onChannelNameChange: (String) -> Unit,
    onJoinClick: () -> Unit,
    extraContent: @Composable ColumnScope.() -> Unit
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
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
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
            extraContent()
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
private fun VideoCallStatusPill(
    modifier: Modifier = Modifier,
    channelName: String,
    participantCount: Int,
    connectionStatus: String? = null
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
                text = connectionStatus ?: "$participantCount participant${if (participantCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

private fun buildVideoCallStatsLines(statsMap: Map<Int, VideoStatsInfo>): List<String> {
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
        if (parts.isEmpty()) null else "UID $uid: ${parts.joinToString(" | ")}"
    }
}

val VideoCallBackground = Color(0xFF101318)
private val VideoCallControlButton = Color(0xFF2D333D)
private val VideoCallTileBackground = Color(0xFF171C24)
