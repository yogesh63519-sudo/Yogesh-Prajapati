package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedPlayerData
import com.example.game.HoverboardStyle
import com.example.game.RunnerOutfit
import com.example.game.ShopCatalog
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CoinGold
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.WarmWhite

@Composable
fun ShopOverlay(
    saved: SavedPlayerData,
    activeTab: ShopTab,
    feedbackMessage: String?,
    onSelectTab: (ShopTab) -> Unit,
    onOutfitClick: (RunnerOutfit) -> Unit,
    onBoardClick: (HoverboardStyle) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) animTime += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }

    val currentOutfit = remember(saved.selectedOutfitId) { ShopCatalog.outfitById(saved.selectedOutfitId) }
    val currentBoard = remember(saved.selectedBoardId) { ShopCatalog.boardById(saved.selectedBoardId) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightNavy.copy(alpha = 0.84f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DeepIndigo, MidnightNavy)
                    )
                )
                .border(1.5.dp, SurfaceCardBorder, RoundedCornerShape(28.dp))
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.action_shop),
                    style = MaterialTheme.typography.headlineLarge,
                    color = WarmWhite
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoinBadge(amount = saved.totalCoins)
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("shop_close_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SurfaceCard)
                                .border(1.dp, SurfaceCardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = WarmWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Spotlight Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(currentBoard.glow.copy(alpha = 0.25f), Color(0xFF0B1326))
                        )
                    )
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                RunnerSkinPreview(
                    outfit = currentOutfit,
                    board = currentBoard,
                    timeOffset = animTime,
                    contentDesc = stringResource(R.string.cd_runner_preview),
                    modifier = Modifier.size(152.dp)
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = currentOutfit.name.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = WarmWhite
                    )
                    Text(
                        text = currentBoard.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = currentBoard.glow
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Segmented Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0D162B))
                    .padding(4.dp)
            ) {
                ShopTabButton(
                    title = stringResource(R.string.label_tab_outfits),
                    selected = activeTab == ShopTab.OUTFITS,
                    onClick = { onSelectTab(ShopTab.OUTFITS) },
                    testTag = "shop_tab_outfits",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                ShopTabButton(
                    title = stringResource(R.string.label_tab_boards),
                    selected = activeTab == ShopTab.BOARDS,
                    onClick = { onSelectTab(ShopTab.BOARDS) },
                    testTag = "shop_tab_boards",
                    modifier = Modifier.weight(1f)
                )
            }

            // Toast-like inline feedback banner
            AnimatedVisibility(
                visible = feedbackMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (feedbackMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricCyan.copy(alpha = 0.2f))
                            .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(vertical = 7.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmWhite
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Item Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (activeTab == ShopTab.OUTFITS) {
                    items(ShopCatalog.outfits, key = { it.id }) { outfit ->
                        val unlocked = outfit.id in saved.unlockedOutfits
                        val equipped = outfit.id == saved.selectedOutfitId
                        ShopItemCard(
                            name = outfit.name,
                            price = outfit.price,
                            unlocked = unlocked,
                            equipped = equipped,
                            canAfford = saved.totalCoins >= outfit.price,
                            primaryColor = outfit.jacket,
                            secondaryColor = outfit.cap,
                            accentColor = outfit.accent,
                            onClick = { onOutfitClick(outfit) },
                            testTag = "shop_outfit_${outfit.id}"
                        )
                    }
                } else {
                    items(ShopCatalog.boards, key = { it.id }) { board ->
                        val unlocked = board.id in saved.unlockedBoards
                        val equipped = board.id == saved.selectedBoardId
                        ShopItemCard(
                            name = board.name,
                            price = board.price,
                            unlocked = unlocked,
                            equipped = equipped,
                            canAfford = saved.totalCoins >= board.price,
                            primaryColor = board.deckTop,
                            secondaryColor = board.railStripe,
                            accentColor = board.glow,
                            onClick = { onBoardClick(board) },
                            testTag = "shop_board_${board.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) BlazeOrange else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) WarmWhite else Color(0xFF9BB0D4)
        )
    }
}

@Composable
private fun ShopItemCard(
    name: String,
    price: Int,
    unlocked: Boolean,
    equipped: Boolean,
    canAfford: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val borderCol = when {
        equipped -> SignalGreen
        unlocked -> ElectricCyan.copy(alpha = 0.5f)
        else -> SurfaceCardBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceCard)
            .border(if (equipped) 2.dp else 1.2.dp, borderCol, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Color triad swatch pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E182E))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(primaryColor)
                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(secondaryColor)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            color = WarmWhite
        )

        Spacer(Modifier.height(8.dp))

        // Action status badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        equipped -> SignalGreen
                        unlocked -> ElectricCyan
                        canAfford -> CoinGold
                        else -> Color(0xFF283A63)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                equipped -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MidnightNavy,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_equipped),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = MidnightNavy
                        )
                    }
                }
                unlocked -> {
                    Text(
                        text = stringResource(R.string.action_equip),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = MidnightNavy
                    )
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (canAfford) Icons.Rounded.MonetizationOn else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (canAfford) MidnightNavy else Color(0xFF9BB0D4),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$price",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (canAfford) MidnightNavy else Color(0xFF9BB0D4)
                        )
                    }
                }
            }
        }
    }
}
