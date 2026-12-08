package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.BeautyFilter
import com.example.model.ChatSticker
import com.example.model.FloatingGiftBurst
import com.example.model.MatchRoom
import com.example.model.RoomMessage
import com.example.model.UserProfile
import com.example.model.VirtualGift
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DeepPlumBackground
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.LoungeSurface
import com.example.ui.theme.LoungeSurfaceElevated
import com.example.viewmodel.LiveCallControls
import com.example.viewmodel.UiState

@Composable
fun LiveVideoChatScreen(
    currentUserId: String,
    profile: UserProfile?,
    roomState: UiState<MatchRoom?>,
    messagesState: UiState<List<RoomMessage>>,
    callControls: LiveCallControls,
    giftBursts: List<FloatingGiftBurst>,
    onToggleCameraFacing: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCameraEnabled: () -> Unit,
    onToggleVoiceOnly: () -> Unit,
    onSelectFilter: (BeautyFilter) -> Unit,
    onSendChatText: (String) -> Unit,
    onSendGift: (VirtualGift) -> Unit,
    onSendSticker: (ChatSticker) -> Unit,
    onTranslateMessage: (RoomMessage) -> Unit,
    onFetchIcebreaker: () -> Unit,
    onNotifyGiftMessages: (List<RoomMessage>) -> Unit,
    onNextMatch: () -> Unit,
    onEndCall: () -> Unit,
    onReportAndBlock: (reason: String, details: String) -> Unit,
    onOpenCoinStore: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    BackHandler {
        onEndCall()
    }

    var showGiftsSheet by remember { mutableStateOf(false) }
    var showFiltersBar by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showChatPanel by remember { mutableStateOf(true) }
    var messageDraft by remember { mutableStateOf("") }

    val room = (roomState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages) {
        onNotifyGiftMessages(messages)
    }

    val partnerName = when {
        room == null -> "Connecting..."
        room.mode == "AI_LOUNGE" -> "Aanya (AI Host)"
        room.hostUid == currentUserId -> room.guestName ?: "Finding Match..."
        else -> room.hostName
    }
    val isWaiting = room?.status == "waiting"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepPlumBackground)
            .imePadding()
    ) {
        // 1. Main Full-Bleed Stage (Partner / AI Host Stage)
        Box(modifier = Modifier.fillMaxSize()) {
            if (room?.mode == "AI_LOUNGE") {
                Image(
                    painter = painterResource(id = R.drawable.img_match_avatar_two_1796745174497),
                    contentDescription = "Aanya AI Host Video Stage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!isWaiting && room != null) {
                Image(
                    painter = painterResource(id = R.drawable.img_match_avatar_one_1796745171361),
                    contentDescription = "Live Partner Stage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Waiting radar background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF391863), DeepPlumBackground)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CoralPrimary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Matching with live users...",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You can test beauty filters, send stickers, or tap Next anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            // Scrim for crisp overlay legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA0C0617),
                                Color.Transparent,
                                Color(0xD90B0516)
                            )
                        )
                    )
            )
        }

        // 2. Top Call HUD + PiP Self CameraX Stage
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Partner Badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xAA160C28),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isWaiting) AmberGold else EmeraldSafe)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = partnerName,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${room?.totalGiftsCoins ?: 0} Gift Coins",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MilapCoinsPill(
                        coins = profile?.coinBalance ?: 0L,
                        onClick = onOpenCoinStore
                    )
                    IconButton(
                        onClick = { showReportDialog = true },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = DangerCrimson.copy(alpha = 0.25f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("live_report_block_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Report and Block"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // PiP Self CameraX Preview (Top-Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .width(114.dp)
                        .height(156.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, CoralPrimary.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                ) {
                    CameraPreviewStage(
                        hasCameraPermission = hasCameraPermission,
                        isCameraEnabled = callControls.isCameraEnabled && !callControls.isVoiceOnlyMode,
                        isFrontCamera = callControls.isFrontCamera,
                        activeFilter = callControls.activeFilter,
                        displayName = profile?.displayName ?: "You",
                        onRequestPermission = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        color = Color(0x99000000),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = callControls.activeFilter.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 3. Floating Gift & Sticker Bursts Overlay
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            giftBursts.forEach { burst ->
                AnimatedVisibility(
                    visible = true,
                    enter = slideInVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) { it / 2 } + fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = burst.accentColor.copy(alpha = 0.9f),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = burst.emoji, fontSize = 24.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${burst.senderName} sent ${burst.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                if (burst.coins > 0L) {
                                    Text(
                                        text = "+${burst.coins} Coins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF3B0)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Bottom Interactive Chat + Filter Strip + Call Control Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Optional Beauty Filter Selector Bar
            AnimatedVisibility(visible = showFiltersBar) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(BeautyFilter.entries, key = { it.id }) { filter ->
                        val selected = filter == callControls.activeFilter
                        Surface(
                            onClick = { onSelectFilter(filter) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) CoralPrimary else Color(0xCC1B102E),
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color.White else Color.White.copy(alpha = 0.2f)
                            )
                        ) {
                            Text(
                                text = filter.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Collapsible Live Chat Thread
            AnimatedVisibility(visible = showChatPanel) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val listState = rememberLazyListState()
                    LaunchedEffect(messages.size) {
                        if (messages.isNotEmpty()) {
                            listState.animateScrollToItem(messages.lastIndex)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(messages, key = { it.id.ifBlank { it.text + it.authorUid } }) { msg ->
                            val isGiftOrSticker = msg.messageType == "GIFT" || msg.messageType == "STICKER"
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = when {
                                    isGiftOrSticker -> AmberGold.copy(alpha = 0.24f)
                                    msg.senderRole == "AI_HOST" -> ElectricViolet.copy(alpha = 0.34f)
                                    else -> Color(0xB3190F2E)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isGiftOrSticker) AmberGold.copy(alpha = 0.65f)
                                    else Color.White.copy(alpha = 0.12f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (msg.messageType == "TEXT" && msg.id.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onTranslateMessage(msg) }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Translate,
                                                    contentDescription = "Translate message",
                                                    tint = EmeraldSafe,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Translate",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldSafe
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                    if (!msg.translatedText.isNullOrBlank()) {
                                        Text(
                                            text = "↳ ${msg.translatedText}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EmeraldSafe
                                        )
                                    }
                                }
                            }
                        }

                        if (callControls.isAiStreaming && callControls.aiStreamingPreview.isNotBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ElectricViolet.copy(alpha = 0.34f)
                                ) {
                                    Text(
                                        text = "Aanya: ${callControls.aiStreamingPreview}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Optional AI Icebreaker Chip
                    if (!callControls.icebreakerSuggestion.isNullOrBlank()) {
                        Surface(
                            onClick = {
                                messageDraft = callControls.icebreakerSuggestion
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = ElectricViolet.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, ElectricViolet)
                        ) {
                            Text(
                                text = "💡 Tap to use: ${callControls.icebreakerSuggestion}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Message Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it.take(300) },
                            placeholder = { Text("Say Hi / नमस्ते...") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xCC190F2E),
                                unfocusedContainerColor = Color(0xCC190F2E),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = CoralPrimary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.22f)
                            ),
                            trailingIcon = {
                                TextButton(onClick = onFetchIcebreaker) {
                                    Text("Idea", color = AmberGold, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_chat_input")
                        )

                        FilledIconButton(
                            onClick = {
                                val text = messageDraft.trim()
                                if (text.isNotEmpty()) {
                                    onSendChatText(text)
                                    messageDraft = ""
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = CoralPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("live_chat_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                        }
                    }
                }
            }

            // Side camera/filter/voice quick pills + Bottom 5-button Action Control Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC160D29),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onToggleCameraFacing,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Cameraswitch, contentDescription = "Flip Camera", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showFiltersBar = !showFiltersBar },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_filters_button")
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = "Beauty Filters",
                                tint = if (showFiltersBar) AmberGold else Color.White
                            )
                        }
                        IconButton(
                            onClick = onToggleVoiceOnly,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = "Voice Only Mode",
                                tint = if (callControls.isVoiceOnlyMode) EmeraldSafe else Color.White
                            )
                        }
                        IconButton(
                            onClick = { showChatPanel = !showChatPanel },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ChatBubble,
                                contentDescription = "Toggle Chat",
                                tint = if (showChatPanel) CoralPrimary else Color.White
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xE6160D29),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleMic,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (callControls.isMicMuted) DangerCrimson else LoungeSurfaceElevated,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (callControls.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Toggle Microphone"
                        )
                    }

                    IconButton(
                        onClick = onToggleCameraEnabled,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (!callControls.isCameraEnabled) DangerCrimson else LoungeSurfaceElevated,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (callControls.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            contentDescription = "Toggle Camera"
                        )
                    }

                    // Prominent Glowing Virtual Gift & Sticker Trigger
                    FilledIconButton(
                        onClick = { showGiftsSheet = true },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AmberGold,
                            contentColor = Color(0xFF1F1300)
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("open_gifts_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Send Virtual Gifts and Stickers"
                        )
                    }

                    IconButton(
                        onClick = onNextMatch,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = LoungeSurfaceElevated,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next Match")
                    }

                    FilledIconButton(
                        onClick = onEndCall,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = DangerCrimson,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("end_call_button")
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End Call")
                    }
                }
            }
        }
    }

    if (showGiftsSheet) {
        GiftsAndStickersSheet(
            coinBalance = profile?.coinBalance ?: 0L,
            onDismiss = { showGiftsSheet = false },
            onSendGift = onSendGift,
            onSendSticker = onSendSticker,
            onOpenCoinStore = onOpenCoinStore
        )
    }

    if (showReportDialog) {
        ReportAndBlockDialog(
            partnerName = partnerName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportAndBlock(reason, details)
            }
        )
    }
}
