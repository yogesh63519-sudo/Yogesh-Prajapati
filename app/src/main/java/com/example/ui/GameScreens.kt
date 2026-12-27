package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedPlayerData
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.game.PowerUpType
import com.example.game.ShopCatalog
import com.example.game.TrackDashRenderer.render
import com.example.ui.theme.BerryPink
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.BlazeOrangeDark
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanDark
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardBorder
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.WarmWhite
import kotlin.math.abs

@Composable
fun TrackDashRootScreen(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 24.dp.toPx() }

    // Frame tick drives both smooth 3D world update and Compose Canvas redraw
    var frameCounter by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    viewModel.engine.update(dt)
                    viewModel.syncHudFromEngine()
                }
                lastNanos = now
                frameCounter++
            }
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BackHandler(enabled = uiState.hud.phase == GamePhase.PLAYING && !uiState.isShopOpen) {
        viewModel.pauseGame()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft, Key.A -> {
                            viewModel.engine.moveLeft()
                            true
                        }
                        Key.DirectionRight, Key.D -> {
                            viewModel.engine.moveRight()
                            true
                        }
                        Key.DirectionUp, Key.W, Key.Spacebar -> {
                            when (uiState.hud.phase) {
                                GamePhase.PLAYING -> viewModel.engine.jump()
                                GamePhase.START -> if (!uiState.isShopOpen) viewModel.startGame()
                                GamePhase.GAME_OVER -> if (!uiState.isShopOpen) viewModel.restartGame()
                                GamePhase.PAUSED -> viewModel.resumeGame()
                            }
                            true
                        }
                        Key.DirectionDown, Key.S -> {
                            viewModel.engine.slide()
                            true
                        }
                        Key.P, Key.Escape -> {
                            if (uiState.isShopOpen) {
                                viewModel.closeShop()
                            } else {
                                viewModel.togglePause()
                            }
                            true
                        }
                        Key.Enter -> {
                            if (uiState.hud.phase == GamePhase.START && !uiState.isShopOpen) {
                                viewModel.startGame()
                                true
                            } else if (uiState.hud.phase == GamePhase.GAME_OVER && !uiState.isShopOpen) {
                                viewModel.restartGame()
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .pointerInput(uiState.hud.phase, uiState.isShopOpen) {
                var totalDragX = 0f
                var totalDragY = 0f
                var handledGesture = false
                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                        handledGesture = false
                    },
                    onDrag = { change, dragAmount ->
                        if (uiState.hud.phase != GamePhase.PLAYING || uiState.isShopOpen) return@detectDragGestures
                        change.consume()
                        if (handledGesture) return@detectDragGestures
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                        if (abs(totalDragX) > swipeThresholdPx || abs(totalDragY) > swipeThresholdPx) {
                            if (abs(totalDragX) > abs(totalDragY)) {
                                if (totalDragX > 0f) viewModel.engine.moveRight()
                                else viewModel.engine.moveLeft()
                            } else {
                                if (totalDragY < 0f) viewModel.engine.jump()
                                else viewModel.engine.slide()
                            }
                            handledGesture = true
                        }
                    }
                )
            }
    ) {
        // Full-bleed live 3D perspective Canvas
        val gameDesc = stringResource(R.string.cd_game_canvas)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = gameDesc }
        ) {
            // Read frameCounter so Canvas redraws smoothly every frame
            val tick = frameCounter
            if (tick >= 0L) {
                render(viewModel.engine)
            }
        }

        // Phase Overlays
        when (uiState.hud.phase) {
            GamePhase.START -> {
                StartScreenOverlay(
                    saved = uiState.saved,
                    onPlay = { viewModel.startGame() },
                    onOpenShop = { viewModel.openShop(ShopTab.OUTFITS) },
                    onToggleSound = { viewModel.toggleSound() },
                    onQuickOutfitSelect = { viewModel.onOutfitClicked(it) }
                )
            }
            GamePhase.PLAYING -> {
                PlayingHudOverlay(
                    hud = uiState.hud,
                    soundEnabled = uiState.saved.soundEnabled,
                    onPause = { viewModel.pauseGame() },
                    onToggleSound = { viewModel.toggleSound() }
                )
            }
            GamePhase.PAUSED -> {
                PlayingHudOverlay(
                    hud = uiState.hud,
                    soundEnabled = uiState.saved.soundEnabled,
                    onPause = { viewModel.resumeGame() },
                    onToggleSound = { viewModel.toggleSound() }
                )
                PauseOverlay(
                    soundEnabled = uiState.saved.soundEnabled,
                    onResume = { viewModel.resumeGame() },
                    onRestart = { viewModel.restartGame() },
                    onToggleSound = { viewModel.toggleSound() },
                    onHome = { viewModel.goHome() }
                )
            }
            GamePhase.GAME_OVER -> {
                GameOverOverlay(
                    hud = uiState.hud,
                    saved = uiState.saved,
                    onRestart = { viewModel.restartGame() },
                    onOpenShop = { viewModel.openShop(ShopTab.OUTFITS) },
                    onHome = { viewModel.goHome() }
                )
            }
        }

        // Shop Modal Overlay
        AnimatedVisibility(
            visible = uiState.isShopOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut()
        ) {
            ShopOverlay(
                saved = uiState.saved,
                activeTab = uiState.shopTab,
                feedbackMessage = uiState.feedbackMessage,
                onSelectTab = { viewModel.selectShopTab(it) },
                onOutfitClick = { viewModel.onOutfitClicked(it) },
                onBoardClick = { viewModel.onBoardClicked(it) },
                onClose = { viewModel.closeShop() }
            )
        }
    }
}

@Composable
private fun StartScreenOverlay(
    saved: SavedPlayerData,
    onPlay: () -> Unit,
    onOpenShop: () -> Unit,
    onToggleSound: () -> Unit,
    onQuickOutfitSelect: (com.example.game.RunnerOutfit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Coins, High Score, Sound Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassStatPill(
                    value = "${saved.highScore}",
                    accentLabel = stringResource(R.string.label_best),
                    icon = Icons.Rounded.EmojiEvents,
                    iconTint = CoinGold
                )
                GlassStatPill(
                    value = "${saved.totalCoins}",
                    accentLabel = stringResource(R.string.label_coins),
                    icon = Icons.Rounded.MonetizationOn,
                    iconTint = CoinGold
                )
            }
            SoundToggleIconButton(
                soundEnabled = saved.soundEnabled,
                onClick = onToggleSound,
                testTag = "start_sound_toggle"
            )
        }

        Spacer(Modifier.height(22.dp))

        // Kinetic Arcade Logo Emblem
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.rotate(-2.5f)
        ) {
            Text(
                text = "TRACK",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.5.sp
                ),
                color = WarmWhite
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(BlazeOrange, CoinGold)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "DASH",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 46.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 3.sp
                    ),
                    color = MidnightNavy
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // Quick Character/Color selector row floating above buttons
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceGlass)
                .border(1.2.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val unlocked = ShopCatalog.outfits.filter { it.id in saved.unlockedOutfits }
            val displayList = if (unlocked.size >= 3) unlocked else ShopCatalog.outfits.take(4)
            displayList.forEach { outfit ->
                val isSelected = outfit.id == saved.selectedOutfitId
                val isUnlocked = outfit.id in saved.unlockedOutfits
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isUnlocked) onQuickOutfitSelect(outfit) else onOpenShop()
                        }
                        .testTag("quick_color_${outfit.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 32.dp else 26.dp)
                            .clip(CircleShape)
                            .background(outfit.jacket.copy(alpha = if (isUnlocked) 1f else 0.45f))
                            .border(
                                width = if (isSelected) 3.dp else 1.5.dp,
                                color = if (isSelected) WarmWhite else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Primary CTA Buttons
        Column(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArcadeButton(
                text = stringResource(R.string.action_play),
                icon = Icons.Rounded.PlayArrow,
                containerColor = SignalGreen,
                bottomLipColor = SignalGreenDark,
                contentColor = MidnightNavy,
                onClick = onPlay,
                testTag = "play_button",
                modifier = Modifier.fillMaxWidth()
            )
            ArcadeButton(
                text = stringResource(R.string.action_shop),
                icon = Icons.Rounded.Storefront,
                containerColor = BlazeOrange,
                bottomLipColor = BlazeOrangeDark,
                contentColor = WarmWhite,
                onClick = onOpenShop,
                testTag = "shop_button",
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(10.dp))

        // Subtle Control Hint Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MidnightNavy.copy(alpha = 0.58f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = stringResource(R.string.label_controls_hint),
                style = MaterialTheme.typography.bodySmall,
                color = WarmWhite.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun PlayingHudOverlay(
    hud: HudSnapshot,
    soundEnabled: Boolean,
    onPause: () -> Unit,
    onToggleSound: () -> Unit
) {
    val comboScale by animateFloatAsState(
        targetValue = if (hud.comboCount >= 2) 1.0f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "combo_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Top HUD Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Score & Multiplier + Coins
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassStatPill(
                        value = "${hud.score}",
                        accentLabel = "${hud.distanceMeters}m",
                        icon = Icons.Rounded.EmojiEvents,
                        iconTint = ElectricCyan
                    )
                    if (hud.totalMultiplier > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(BlazeOrange, CoinGold)
                                    )
                                )
                                .border(1.5.dp, WarmWhite.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${hud.totalMultiplier}X",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                                color = MidnightNavy
                            )
                        }
                    }
                }
                CoinBadge(amount = hud.coinsRun)
            }

            // Right: Sound + Pause Buttons (48dp touch targets!)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoundToggleIconButton(
                    soundEnabled = soundEnabled,
                    onClick = onToggleSound,
                    testTag = "hud_sound_toggle"
                )
                IconButton(
                    onClick = onPause,
                    modifier = Modifier.testTag("pause_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SurfaceGlass)
                            .border(1.2.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause_game),
                            tint = WarmWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Combo & Trick Meter Pill (appears whenever player lands a trick or near-miss!)
        AnimatedVisibility(
            visible = hud.comboCount > 0 && hud.comboTimerFraction > 0f,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .scale(comboScale)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceGlass)
                    .border(
                        width = 1.5.dp,
                        color = if (hud.comboMultiplier >= 3) BerryPink else CoinGold,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (hud.comboMultiplier >= 3) BerryPink else CoinGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "COMBO x${hud.comboCount}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = CoinGold
                    )
                    Text(
                        text = "(${hud.comboMultiplier}X PTS)",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = ElectricCyan
                    )
                }
                if (hud.activeTrickBanner.isNotEmpty()) {
                    Text(
                        text = "${hud.activeTrickBanner}  +${hud.activeTrickPoints}",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = WarmWhite
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(154.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hud.comboTimerFraction.coerceIn(0f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(ElectricCyan, CoinGold, BlazeOrange)
                                )
                            )
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Active Power-Up Timer Bars stacked cleanly along bottom-left
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimatedVisibility(visible = hud.magnetRemaining > 0f, enter = fadeIn(), exit = fadeOut()) {
                PowerUpTimerBar(
                    type = PowerUpType.MAGNET,
                    fraction = hud.magnetFraction,
                    remainingSec = hud.magnetRemaining
                )
            }
            AnimatedVisibility(visible = hud.shieldRemaining > 0f, enter = fadeIn(), exit = fadeOut()) {
                PowerUpTimerBar(
                    type = PowerUpType.SHIELD,
                    fraction = hud.shieldFraction,
                    remainingSec = hud.shieldRemaining
                )
            }
            AnimatedVisibility(visible = hud.multiplierRemaining > 0f, enter = fadeIn(), exit = fadeOut()) {
                PowerUpTimerBar(
                    type = PowerUpType.MULTIPLIER,
                    fraction = hud.multiplierFraction,
                    remainingSec = hud.multiplierRemaining
                )
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    soundEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightNavy.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(colors = listOf(DeepIndigo, MidnightNavy))
                )
                .border(1.5.dp, SurfaceCardBorder, RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.label_paused),
                style = MaterialTheme.typography.headlineLarge,
                color = WarmWhite
            )
            ArcadeButton(
                text = stringResource(R.string.action_resume),
                icon = Icons.Rounded.PlayArrow,
                containerColor = SignalGreen,
                bottomLipColor = SignalGreenDark,
                contentColor = MidnightNavy,
                onClick = onResume,
                testTag = "resume_button",
                modifier = Modifier.fillMaxWidth()
            )
            ArcadeButton(
                text = stringResource(R.string.action_restart),
                icon = Icons.Rounded.Refresh,
                containerColor = ElectricCyan,
                bottomLipColor = CyanDark,
                contentColor = MidnightNavy,
                onClick = onRestart,
                testTag = "pause_restart_button",
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArcadeButton(
                    text = if (soundEnabled) "SFX ON" else "MUTED",
                    icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    containerColor = SurfaceCard,
                    bottomLipColor = MidnightNavy,
                    onClick = onToggleSound,
                    testTag = "pause_sound_button",
                    modifier = Modifier.weight(1f)
                )
                ArcadeButton(
                    text = stringResource(R.string.action_home),
                    icon = Icons.Rounded.Home,
                    containerColor = BlazeOrange,
                    bottomLipColor = BlazeOrangeDark,
                    onClick = onHome,
                    testTag = "pause_home_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    saved: SavedPlayerData,
    onRestart: () -> Unit,
    onOpenShop: () -> Unit,
    onHome: () -> Unit
) {
    val bestToShow = maxOf(hud.score, saved.highScore)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightNavy.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(colors = listOf(DeepIndigo, MidnightNavy))
                )
                .border(
                    width = 2.dp,
                    color = if (hud.isNewBest) CoinGold else SurfaceCardBorder,
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hud.isNewBest) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CoinGold)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MidnightNavy,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.label_new_best),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = MidnightNavy
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Text(
                text = stringResource(R.string.label_game_over),
                style = MaterialTheme.typography.displayMedium.copy(fontStyle = FontStyle.Italic),
                color = WarmWhite
            )

            Spacer(Modifier.height(14.dp))

            // Primary Score Hero Tile
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0C1528))
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.label_score),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "${hud.score}",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 42.sp),
                    color = WarmWhite
                )
            }

            Spacer(Modifier.height(10.dp))

            // Summary Grid (Best, Coins, Max Combo, Near Misses)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatTile(
                    label = stringResource(R.string.label_best),
                    value = "$bestToShow",
                    accent = CoinGold,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = stringResource(R.string.label_earned),
                    value = "+${hud.coinsRun}",
                    accent = CoinGold,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatTile(
                    label = "MAX COMBO",
                    value = "x${hud.maxCombo}",
                    accent = BerryPink,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = "NEAR MISS",
                    value = "${hud.nearMissCount}",
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = stringResource(R.string.label_distance),
                    value = "${hud.distanceMeters}m",
                    accent = SignalGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(18.dp))

            ArcadeButton(
                text = stringResource(R.string.action_play_again),
                icon = Icons.Rounded.Refresh,
                containerColor = SignalGreen,
                bottomLipColor = SignalGreenDark,
                contentColor = MidnightNavy,
                onClick = onRestart,
                testTag = "restart_button",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArcadeButton(
                    text = stringResource(R.string.action_shop),
                    icon = Icons.Rounded.Storefront,
                    containerColor = BlazeOrange,
                    bottomLipColor = BlazeOrangeDark,
                    onClick = onOpenShop,
                    testTag = "gameover_shop_button",
                    modifier = Modifier.weight(1f)
                )
                ArcadeButton(
                    text = stringResource(R.string.action_home),
                    icon = Icons.Rounded.Home,
                    containerColor = SurfaceCard,
                    bottomLipColor = MidnightNavy,
                    onClick = onHome,
                    testTag = "gameover_home_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceCardBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = MutedSlate,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
            color = accent
        )
    }
}

@Composable
private fun SoundToggleIconButton(
    soundEnabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(SurfaceGlass)
                .border(1.2.dp, Color.White.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = stringResource(R.string.cd_sound_toggle),
                tint = if (soundEnabled) WarmWhite else BlazeOrange,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
