package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CoinPack
import com.example.model.CoinTransaction
import com.example.model.MilapCatalog
import com.example.model.UserProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.LoungeSurface
import com.example.ui.theme.LoungeSurfaceElevated
import com.example.util.AppLanguage
import com.example.util.localizedStrings
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun WalletStoreScreen(
    profileState: UiState<UserProfile?>,
    transactionsState: UiState<List<CoinTransaction>>,
    isWalletBusy: Boolean,
    onClaimDailyBonus: () -> Unit,
    onClaimSafetyPledge: () -> Unit,
    onClaimIcebreakerReward: () -> Unit,
    onPurchasePack: (CoinPack) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val lang = AppLanguage.fromCode(profile?.preferredLanguage)
    val copy = localizedStrings(lang)
    val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Balance Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = LoungeSurface,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF332004), Color(0xFF1D1033))
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = "Milap Coins",
                                    tint = AmberGold,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Milap Coins Wallet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isWalletBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = AmberGold,
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        Text(
                            text = "${profile?.coinBalance ?: 0} Coins",
                            style = MaterialTheme.typography.displaySmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WalletStatChip(
                                label = "Earned",
                                value = "${profile?.totalEarned ?: 0}",
                                modifier = Modifier.weight(1f)
                            )
                            WalletStatChip(
                                label = "Spent",
                                value = "${profile?.totalSpent ?: 0}",
                                modifier = Modifier.weight(1f)
                            )
                            WalletStatChip(
                                label = "Gifts Sent",
                                value = "${profile?.giftsSentCount ?: 0}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Earn Free Credits Section
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = EmeraldSafe)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = copy.earnCoinsTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EarnMissionRow(
                    icon = Icons.Rounded.LocalFireDepartment,
                    title = "Daily Check-In Bonus",
                    subtitle = "Current streak: ${profile?.dailyStreak ?: 0} days • Claim once every 24h",
                    rewardLabel = "+50 Coins",
                    isClaimed = false,
                    enabled = !isWalletBusy,
                    onClick = onClaimDailyBonus,
                    testTag = "wallet_claim_daily_button"
                )
                EarnMissionRow(
                    icon = Icons.Rounded.Shield,
                    title = "18+ Safety First Pledge",
                    subtitle = "Confirm 18+ age & zero-tolerance harassment pledge",
                    rewardLabel = "+75 Coins",
                    isClaimed = profile?.safetyPledgeClaimed == true,
                    enabled = !isWalletBusy && profile?.safetyPledgeClaimed != true,
                    onClick = onClaimSafetyPledge,
                    testTag = "wallet_claim_safety_button"
                )
                EarnMissionRow(
                    icon = Icons.Rounded.CardGiftcard,
                    title = "Multilingual Icebreaker Challenge",
                    subtitle = "Say Namaste or chat across languages in a live room",
                    rewardLabel = "+30 Coins",
                    isClaimed = false,
                    enabled = !isWalletBusy,
                    onClick = onClaimIcebreakerReward,
                    testTag = "wallet_claim_icebreaker_button"
                )
            }
        }

        // Purchase Coin Packs (Test Top-Up Storefront)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = CoralPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = copy.buyCoinsTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = "Demo Storefront (Test Mode) — Credits are added directly to your Firestore wallet without real charges.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(MilapCatalog.coinPacks, key = { it.id }) { pack ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LoungeSurface,
                border = BorderStroke(
                    1.dp,
                    if (pack.isPopular) CoralPrimary else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AmberGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${pack.coins} Coins",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (pack.isPopular) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = CoralPrimary,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "POPULAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${pack.title} • ${pack.bonusLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onPurchasePack(pack) },
                        enabled = !isWalletBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pack.isPopular) CoralPrimary else LoungeSurfaceElevated,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("buy_pack_${pack.id}")
                    ) {
                        Text(pack.priceDisplay, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Transaction Ledger
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = AmberGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Coin Activity Ledger",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        when (transactionsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = transactionsState.message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val txList = transactionsState.data
                if (txList.isEmpty()) {
                    item {
                        Text(
                            text = "No coin activity yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(txList, key = { it.id.ifBlank { "${it.title}_${it.txType}" } }) { tx ->
                        val isCredit = tx.direction == "CREDIT"
                        val timeText = tx.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Just now"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LoungeSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isCredit) EmeraldSafe.copy(alpha = 0.16f)
                                            else CoralPrimary.copy(alpha = 0.16f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isCredit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                        contentDescription = tx.direction,
                                        tint = if (isCredit) EmeraldSafe else CoralPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${if (isCredit) "+" else "-"}${tx.coins}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCredit) EmeraldSafe else DangerCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0x66000000),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun EarnMissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    rewardLabel: String,
    isClaimed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LoungeSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(EmeraldSafe.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = EmeraldSafe)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isClaimed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Claimed", tint = EmeraldSafe, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Claimed", style = MaterialTheme.typography.labelMedium, color = EmeraldSafe)
                }
            } else {
                Button(
                    onClick = onClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = Color(0xFF00211E)),
                    modifier = Modifier.testTag(testTag)
                ) {
                    Text(rewardLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
