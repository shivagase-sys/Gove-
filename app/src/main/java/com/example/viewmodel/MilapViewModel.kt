package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiAiRepository
import com.example.data.MilapRepository
import com.example.model.BeautyFilter
import com.example.model.BlockedUser
import com.example.model.ChatSticker
import com.example.model.CoinPack
import com.example.model.CoinTransaction
import com.example.model.FloatingGiftBurst
import com.example.model.MatchRoom
import com.example.model.RoomMessage
import com.example.model.SafetyReport
import com.example.model.UserProfile
import com.example.model.VirtualGift
import com.example.util.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LiveCallControls(
    val isFrontCamera: Boolean = true,
    val isMicMuted: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isVoiceOnlyMode: Boolean = false,
    val activeFilter: BeautyFilter = BeautyFilter.GLOW,
    val isAiStreaming: Boolean = false,
    val aiStreamingPreview: String = "",
    val icebreakerSuggestion: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MilapViewModel(
    private val repository: MilapRepository,
    private val aiRepository: GeminiAiRepository,
    private val currentUserId: String,
    initialDisplayName: String,
    initialPhotoUrl: String?
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _callControls = MutableStateFlow(LiveCallControls())
    val callControls: StateFlow<LiveCallControls> = _callControls.asStateFlow()

    private val _giftBursts = MutableStateFlow<List<FloatingGiftBurst>>(emptyList())
    val giftBursts: StateFlow<List<FloatingGiftBurst>> = _giftBursts.asStateFlow()

    private val _isMatching = MutableStateFlow(false)
    val isMatching: StateFlow<Boolean> = _isMatching.asStateFlow()

    private val _isWalletBusy = MutableStateFlow(false)
    val isWalletBusy: StateFlow<Boolean> = _isWalletBusy.asStateFlow()

    private var lastSeenGiftMsgId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, initialPhotoUrl)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to initialize profile.")
                }
        }
    }

    private fun <T> unwrapFirestoreErrors(
        flow: kotlinx.coroutines.flow.Flow<T>,
        tag: String
    ): kotlinx.coroutines.flow.Flow<UiState<T>> =
        flow.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error in $tag", root)
                emit(UiState.Error(root.message ?: "Unable to sync $tag"))
            }

    val profileState: StateFlow<UiState<UserProfile?>> =
        unwrapFirestoreErrors(repository.observeUserProfile(currentUserId), "profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<CoinTransaction>>> =
        unwrapFirestoreErrors(repository.observeTransactions(currentUserId), "transactions")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blockedUsersState: StateFlow<UiState<List<BlockedUser>>> =
        unwrapFirestoreErrors(repository.observeBlockedUsers(currentUserId), "blocked_users")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val safetyReportsState: StateFlow<UiState<List<SafetyReport>>> =
        unwrapFirestoreErrors(repository.observeSafetyReports(currentUserId), "safety_reports")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val matchHistoryState: StateFlow<UiState<List<MatchRoom>>> =
        unwrapFirestoreErrors(repository.observeMatchHistory(currentUserId), "match_history")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeRoomState: StateFlow<UiState<MatchRoom?>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(UiState.Success(null))
            else unwrapFirestoreErrors(repository.observeRoom(roomId), "active_room")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

    val activeMessagesState: StateFlow<UiState<List<RoomMessage>>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else unwrapFirestoreErrors(repository.observeRoomMessages(roomId, currentUserId), "room_messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun currentProfileOrNull(): UserProfile? = (profileState.value as? UiState.Success)?.data

    fun switchLanguage(language: AppLanguage) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.updatePreferences(
                displayName = profile.displayName,
                bio = profile.bio,
                preferredLanguage = language.code,
                ageConfirmed18Plus = profile.ageConfirmed18Plus,
                selectedFilter = profile.selectedFilter
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to switch language") }
        }
    }

    fun saveProfile(displayName: String, bio: String, language: AppLanguage, ageConfirmed: Boolean) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.updatePreferences(
                displayName = displayName,
                bio = bio,
                preferredLanguage = language.code,
                ageConfirmed18Plus = ageConfirmed,
                selectedFilter = _callControls.value.activeFilter.id
            ).onSuccess {
                _events.tryEmit("Profile saved!")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to save profile")
            }
        }
    }

    fun confirm18PlusAndClaimPledge() {
        viewModelScope.launch {
            _isWalletBusy.value = true
            repository.claimSafetyPledge()
                .onSuccess { newBalance ->
                    _events.tryEmit("18+ Safety Pledge verified! +75 Milap Coins (Balance: $newBalance)")
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not claim safety pledge.")
                }
            _isWalletBusy.value = false
        }
    }

    fun confirm18PlusWithoutBonus() {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.updatePreferences(
                displayName = profile.displayName,
                bio = profile.bio,
                preferredLanguage = profile.preferredLanguage,
                ageConfirmed18Plus = true,
                selectedFilter = profile.selectedFilter
            )
        }
    }

    fun selectBeautyFilter(filter: BeautyFilter) {
        _callControls.value = _callControls.value.copy(activeFilter = filter)
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.updatePreferences(
                displayName = profile.displayName,
                bio = profile.bio,
                preferredLanguage = profile.preferredLanguage,
                ageConfirmed18Plus = profile.ageConfirmed18Plus,
                selectedFilter = filter.id
            )
        }
    }

    fun toggleCameraFacing() {
        _callControls.value = _callControls.value.copy(
            isFrontCamera = !_callControls.value.isFrontCamera
        )
    }

    fun toggleMic() {
        _callControls.value = _callControls.value.copy(
            isMicMuted = !_callControls.value.isMicMuted
        )
    }

    fun toggleCameraEnabled() {
        _callControls.value = _callControls.value.copy(
            isCameraEnabled = !_callControls.value.isCameraEnabled
        )
    }

    fun toggleVoiceOnlyMode() {
        val next = !_callControls.value.isVoiceOnlyMode
        _callControls.value = _callControls.value.copy(
            isVoiceOnlyMode = next,
            isCameraEnabled = !next
        )
    }

    fun claimDailyBonus() {
        viewModelScope.launch {
            _isWalletBusy.value = true
            repository.claimDailyBonus()
                .onSuccess { balance ->
                    _events.tryEmit("Daily Bonus claimed! +50 Milap Coins (Total: $balance)")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Daily bonus unavailable right now.")
                }
            _isWalletBusy.value = false
        }
    }

    fun purchaseDemoCoinPack(pack: CoinPack) {
        viewModelScope.launch {
            _isWalletBusy.value = true
            repository.purchaseDemoCoinPack(pack)
                .onSuccess { balance ->
                    _events.tryEmit("Test Top-Up complete! +${pack.coins} Coins added (Balance: $balance)")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Top-up failed.")
                }
            _isWalletBusy.value = false
        }
    }

    fun claimIcebreakerEarnReward() {
        viewModelScope.launch {
            _isWalletBusy.value = true
            repository.creditCoins(
                coins = 30L,
                txType = "EARN_TASK",
                title = "Multilingual Icebreaker Bonus"
            ).onSuccess { balance ->
                _events.tryEmit("+30 Milap Coins earned! (Balance: $balance)")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to credit bonus.")
            }
            _isWalletBusy.value = false
        }
    }

    fun startRandomMatch(onRoomReady: (String) -> Unit) {
        val profile = currentProfileOrNull()
        val blocked = (blockedUsersState.value as? UiState.Success)?.data
            ?.map { it.blockedUserId }?.toSet() ?: emptySet()
        viewModelScope.launch {
            _isMatching.value = true
            val result = repository.findOrCreateRandomMatch(
                displayName = profile?.displayName ?: "Milap Friend",
                language = profile?.preferredLanguage ?: "hinglish",
                blockedUids = blocked
            )
            _isMatching.value = false
            result.onSuccess { room ->
                _activeRoomId.value = room.id
                lastSeenGiftMsgId = null
                _callControls.value = _callControls.value.copy(
                    activeFilter = BeautyFilter.fromId(profile?.selectedFilter),
                    icebreakerSuggestion = null
                )
                onRoomReady(room.id)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to start match")
            }
        }
    }

    fun startAiLounge(onRoomReady: (String) -> Unit) {
        val profile = currentProfileOrNull()
        val lang = AppLanguage.fromCode(profile?.preferredLanguage)
        val greeting = when (lang) {
            AppLanguage.HINDI -> "नमस्ते! मैं अनन्या हूँ (AI होस्ट)। जब तक नया मैच जुड़ता है, हम मज़ेदार बात कर सकते हैं!"
            AppLanguage.HINGLISH -> "Namaste! Main Aanya hoon (AI Host). Jab tak real match connect ho, chalo chill video chat aur gifts try karte hain!"
            else -> "Hey there! I'm Aanya, your Milap AI Host. Let's chat, test beauty filters, or try live translation anytime!"
        }
        viewModelScope.launch {
            _isMatching.value = true
            val result = repository.createAiLoungeRoom(
                displayName = profile?.displayName ?: "Milap Friend",
                language = lang.code,
                welcomeGreeting = greeting
            )
            _isMatching.value = false
            result.onSuccess { room ->
                _activeRoomId.value = room.id
                lastSeenGiftMsgId = null
                _callControls.value = _callControls.value.copy(
                    activeFilter = BeautyFilter.fromId(profile?.selectedFilter),
                    icebreakerSuggestion = null
                )
                onRoomReady(room.id)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to open AI Lounge")
            }
        }
    }

    fun openExistingRoom(roomId: String) {
        _activeRoomId.value = roomId
    }

    fun sendChatText(text: String) {
        val room = (activeRoomState.value as? UiState.Success)?.data ?: return
        val profile = currentProfileOrNull() ?: return
        val trimmed = text.trim()
        if (trimmed.isBlank()) return

        viewModelScope.launch {
            val moderation = aiRepository.assessSafety(trimmed).getOrNull()
            val modStatus = moderation?.status ?: "CLEAN"
            if (modStatus == "FLAGGED") {
                _events.tryEmit("24/7 Safety Shield flagged this message. Keep chats respectful!")
            }
            repository.sendRoomMessage(
                room = room,
                senderName = profile.displayName,
                senderRole = "USER",
                messageType = "TEXT",
                text = trimmed,
                moderationStatus = modStatus
            ).onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to send message")
            }

            if (room.mode == "AI_LOUNGE" && modStatus != "FLAGGED") {
                val lang = AppLanguage.fromCode(profile.preferredLanguage)
                val history = (activeMessagesState.value as? UiState.Success)?.data ?: emptyList()
                _callControls.value = _callControls.value.copy(isAiStreaming = true, aiStreamingPreview = "")
                val aiRes = aiRepository.generateLoungeReply(
                    userMessage = trimmed,
                    targetLanguage = lang,
                    recentMessages = history
                ) { partial ->
                    _callControls.value = _callControls.value.copy(aiStreamingPreview = partial)
                }
                _callControls.value = _callControls.value.copy(isAiStreaming = false, aiStreamingPreview = "")
                aiRes.onSuccess { reply ->
                    repository.sendRoomMessage(
                        room = room,
                        senderName = "Aanya (AI Host)",
                        senderRole = "AI_HOST",
                        messageType = "TEXT",
                        text = reply,
                        moderationStatus = "CLEAN"
                    )
                }.onFailure { err ->
                    _events.tryEmit("AI Host error: ${err.localizedMessage ?: "Try again"}")
                }
            }
        }
    }

    fun sendGift(gift: VirtualGift) {
        val room = (activeRoomState.value as? UiState.Success)?.data ?: return
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.sendVirtualGift(room, profile.displayName, gift)
                .onSuccess { remaining ->
                    triggerBurst(
                        emoji = gift.emoji,
                        label = gift.name,
                        senderName = profile.displayName,
                        accentColor = gift.accentColor,
                        coins = gift.coins
                    )
                    _events.tryEmit("Sent ${gift.emoji} ${gift.name}! ($remaining coins left)")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not send gift.")
                }
        }
    }

    fun sendSticker(sticker: ChatSticker) {
        val room = (activeRoomState.value as? UiState.Success)?.data ?: return
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.sendRoomMessage(
                room = room,
                senderName = profile.displayName,
                senderRole = "USER",
                messageType = "STICKER",
                text = "${sticker.emoji} ${sticker.caption}",
                stickerId = sticker.id
            ).onSuccess {
                triggerBurst(
                    emoji = sticker.emoji,
                    label = sticker.label,
                    senderName = profile.displayName,
                    accentColor = sticker.accentColor,
                    coins = 0L
                )
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to send sticker.")
            }
        }
    }

    fun translateRoomMessage(message: RoomMessage) {
        val profile = currentProfileOrNull() ?: return
        val targetLang = AppLanguage.fromCode(profile.preferredLanguage)
        viewModelScope.launch {
            aiRepository.translateMessage(message.text, targetLang)
                .onSuccess { translated ->
                    repository.updateMessageTranslation(message.roomId, message.id, translated)
                }
                .onFailure { err ->
                    _events.tryEmit("Translation failed: ${err.localizedMessage ?: "Check connection"}")
                }
        }
    }

    fun fetchIcebreaker() {
        val lang = AppLanguage.fromCode(currentProfileOrNull()?.preferredLanguage)
        viewModelScope.launch {
            aiRepository.suggestIcebreaker(lang)
                .onSuccess { idea ->
                    _callControls.value = _callControls.value.copy(icebreakerSuggestion = idea)
                }
                .onFailure { err ->
                    _events.tryEmit("Icebreaker unavailable: ${err.localizedMessage ?: "Try again"}")
                }
        }
    }

    fun notifyIncomingGiftIfNew(messages: List<RoomMessage>) {
        val latest = messages.lastOrNull { it.messageType == "GIFT" || it.messageType == "STICKER" } ?: return
        if (latest.id.isBlank() || latest.id == lastSeenGiftMsgId) return
        lastSeenGiftMsgId = latest.id
        if (latest.authorUid != currentUserId) {
            triggerBurst(
                emoji = if (latest.messageType == "GIFT") "🎁" else "✨",
                label = latest.giftName ?: latest.text,
                senderName = latest.senderName,
                accentColor = androidx.compose.ui.graphics.Color(0xFFFFB703),
                coins = latest.giftCoins ?: 0L
            )
        }
    }

    private fun triggerBurst(
        emoji: String,
        label: String,
        senderName: String,
        accentColor: androidx.compose.ui.graphics.Color,
        coins: Long
    ) {
        val burst = FloatingGiftBurst(
            id = System.nanoTime(),
            emoji = emoji,
            label = label,
            senderName = senderName,
            accentColor = accentColor,
            coins = coins
        )
        _giftBursts.value = (_giftBursts.value + burst).takeLast(5)
        viewModelScope.launch {
            delay(2600L)
            _giftBursts.value = _giftBursts.value.filterNot { it.id == burst.id }
        }
    }

    fun endActiveCall(onEnded: () -> Unit = {}) {
        val roomId = _activeRoomId.value
        viewModelScope.launch {
            if (!roomId.isNullOrBlank()) {
                repository.endMatchRoom(roomId)
            }
            _activeRoomId.value = null
            onEnded()
        }
    }

    fun reportAndBlockActivePartner(
        reason: String,
        details: String,
        onComplete: () -> Unit
    ) {
        val room = (activeRoomState.value as? UiState.Success)?.data
        val partnerUid = when {
            room == null -> "participant_unknown"
            room.mode == "AI_LOUNGE" -> "ai_host_session"
            room.hostUid == currentUserId -> room.guestUid ?: "waiting_queue"
            else -> room.hostUid
        }
        val partnerName = when {
            room == null -> "Participant"
            room.mode == "AI_LOUNGE" -> "AI Host Session"
            room.hostUid == currentUserId -> room.guestName ?: "Random Match User"
            else -> room.hostName
        }

        viewModelScope.launch {
            val assessment = aiRepository.assessSafety("$reason: $details").getOrNull()
            val severity = assessment?.severity ?: "MEDIUM"
            repository.reportAndBlockUser(
                reportedUid = partnerUid,
                reportedName = partnerName,
                roomId = room?.id,
                reason = reason,
                details = details,
                aiSeverity = severity
            ).onSuccess {
                if (room != null) {
                    repository.endMatchRoom(room.id)
                }
                _activeRoomId.value = null
                _events.tryEmit("User blocked & report logged with 24/7 Safety Team ($severity).")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to submit report.")
            }
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch {
            repository.unblockUser(blockedUid)
                .onSuccess { _events.tryEmit("User unblocked.") }
                .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Failed to unblock.") }
        }
    }

    private companion object {
        const val TAG = "MilapViewModel"
    }
}
