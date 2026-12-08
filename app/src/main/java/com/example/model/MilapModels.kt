package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val preferredLanguage: String = "hinglish",
    val ageConfirmed18Plus: Boolean = false,
    val safetyPledgeClaimed: Boolean = false,
    val coinBalance: Long = 150L,
    val totalEarned: Long = 150L,
    val totalSpent: Long = 0L,
    val giftsSentCount: Long = 0L,
    val giftsReceivedCount: Long = 0L,
    val dailyStreak: Long = 0L,
    val lastDailyClaimAt: Timestamp? = null,
    val selectedFilter: String = "GLOW",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoinTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = "WELCOME",
    val direction: String = "CREDIT",
    val coins: Long = 0L,
    val title: String = "",
    val giftId: String? = null,
    val roomId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUserId: String = "",
    val blockedName: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val roomId: String? = null,
    val reason: String = "",
    val details: String = "",
    val aiSeverity: String = "PENDING",
    val status: String = "SUBMITTED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostLanguage: String = "hinglish",
    val guestUid: String? = null,
    val guestName: String? = null,
    val memberUids: List<String> = emptyList(),
    val status: String = "waiting",
    val mode: String = "RANDOM_MATCH",
    val totalGiftsCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val authorUid: String = "",
    val senderRole: String = "USER",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val text: String = "",
    val translatedText: String? = null,
    val giftId: String? = null,
    val giftName: String? = null,
    val giftCoins: Long? = null,
    val stickerId: String? = null,
    val moderationStatus: String = "CLEAN",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class BeautyFilter(
    val id: String,
    val displayName: String,
    val overlayColor: Color,
    val contrastBoost: Float,
    val warmthTint: Float
) {
    NATURAL("NATURAL", "Natural", Color.Transparent, 1.0f, 0.0f),
    GLOW("GLOW", "Soft Glow", Color(0x26FFD1DC), 1.04f, 0.08f),
    SUNSET("SUNSET", "Golden Hour", Color(0x33FF9E00), 1.08f, 0.14f),
    NEON("NEON", "Neon Stage", Color(0x339D4EDD), 1.12f, -0.04f),
    ROSE("ROSE", "Rose Blush", Color(0x2EFF4D6D), 1.05f, 0.10f),
    NOIR("NOIR", "Studio Mono", Color(0x40121218), 1.15f, 0.0f);

    companion object {
        fun fromId(id: String?): BeautyFilter =
            entries.firstOrNull { it.id == id } ?: GLOW
    }
}

data class VirtualGift(
    val id: String,
    val name: String,
    val hindiName: String,
    val emoji: String,
    val coins: Long,
    val accentColor: Color
)

data class ChatSticker(
    val id: String,
    val label: String,
    val emoji: String,
    val caption: String,
    val accentColor: Color
)

data class CoinPack(
    val id: String,
    val title: String,
    val coins: Long,
    val bonusLabel: String,
    val priceDisplay: String,
    val isPopular: Boolean = false
)

data class FloatingGiftBurst(
    val id: Long,
    val emoji: String,
    val label: String,
    val senderName: String,
    val accentColor: Color,
    val coins: Long = 0L
)

object MilapCatalog {
    val gifts = listOf(
        VirtualGift("rose", "Red Rose", "गुलाब", "🌹", 10L, Color(0xFFFF4D6D)),
        VirtualGift("chai", "Masala Chai", "मसाला चाय", "☕", 25L, Color(0xFFFF9F1C)),
        VirtualGift("crown", "Sparkle Crown", "शाही ताज", "👑", 50L, Color(0xFFFFB703)),
        VirtualGift("heart", "Neon Heart", "दिल से", "💖", 100L, Color(0xFFE056FD)),
        VirtualGift("star", "Cinema Star", "सुपरस्टार", "🌟", 250L, Color(0xFF2EC4B6)),
        VirtualGift("trophy", "Royal Trophy", "रॉयल ट्रॉफी", "🏆", 500L, Color(0xFFFFD166))
    )

    val stickers = listOf(
        ChatSticker("namaste", "Namaste", "🙏", "Namaste!", Color(0xFFFFB703)),
        ChatSticker("wah", "Wah!", "✨", "Wah! Kya baat hai!", Color(0xFF9D4EDD)),
        ChatSticker("lol", "Haha", "😂", "Haha too funny!", Color(0xFF2EC4B6)),
        ChatSticker("vibe", "Good Vibe", "🎧", "Awesome vibe!", Color(0xFFFF4D6D)),
        ChatSticker("highfive", "High Five", "🙌", "High five!", Color(0xFF4CC9F0)),
        ChatSticker("fire", "Lit!", "🔥", "Ek dum fire!", Color(0xFFFF6B35))
    )

    val coinPacks = listOf(
        CoinPack("starter", "Starter Pouch", 100L, "Instant Top-Up", "₹49 (Test)"),
        CoinPack("popular", "Party Pack", 350L, "+50 Bonus Coins", "₹149 (Test)", isPopular = true),
        CoinPack("super", "Superstar Chest", 800L, "+150 Bonus Coins", "₹299 (Test)"),
        CoinPack("vip", "Royal Crown Vault", 2000L, "+500 VIP Coins", "₹699 (Test)")
    )
}
