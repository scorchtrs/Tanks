package com.example.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.correspondence.CorrespondenceManager
import com.example.findActivity
import com.example.model.MatchMode
import com.example.model.Tank
import com.example.viewmodel.GameScreenState
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.ReplayBannerState

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Force landscape mode when in game
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = prevOrientation
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val screenState by viewModel.screenState.collectAsState()
    val tanks by viewModel.tanks.collectAsState()
    val activeIdx by viewModel.activeTankIndex.collectAsState()
    val currentRound by viewModel.currentRound.collectAsState()
    val currentTurnNumber by viewModel.currentTurnNumber.collectAsState()
    val localPlayerIndex by viewModel.localPlayerIndex.collectAsState()
    val currentMatchId by viewModel.currentMatchId.collectAsState()
    val roundScores by viewModel.roundScores.collectAsState()
    val windSpeed by viewModel.windSpeed.collectAsState()
    val powerUpCrates by viewModel.powerUpCrates.collectAsState()
    val projectiles by viewModel.projectiles.collectAsState()
    val particles by viewModel.particles.collectAsState()
    val floatingTexts by viewModel.floatingTexts.collectAsState()
    val trajectoryPoints by viewModel.trajectoryPoints.collectAsState()
    val roundWinner by viewModel.roundWinner.collectAsState()
    val matchWinner by viewModel.matchWinner.collectAsState()
    val lastTurnCode by viewModel.lastTurnCode.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val replayState by viewModel.replayState.collectAsState()
    val practiceTracerEnabled by viewModel.practiceTracerEnabled.collectAsState()
    val practiceHits by viewModel.practiceHits.collectAsState()
    val practiceShots by viewModel.practiceShots.collectAsState()
    val lastShotTrail by viewModel.lastShotTrail.collectAsState()

    var isMuted by remember { mutableStateOf(viewModel.audio.isMuted) }
    var isCheckingRemote by remember { mutableStateOf(false) }
    var showLandscapeRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }

    val activeTank = tanks.getOrNull(activeIdx)
    val isPractice = settings.matchMode == MatchMode.PRACTICE
    val isCorrespondence = settings.matchMode == MatchMode.CORRESPONDENCE
    val isActionActive = screenState == GameScreenState.FIRING || screenState == GameScreenState.REPLAYING

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color(0xFF020617)
    ) {
        if (isLandscape) {
            // Full-bleed landscape layout: canvas occupies 100% of screen behind slim translucent HUD bars
            Box(modifier = Modifier.fillMaxSize()) {
                GameCanvas(
                    terrain = viewModel.terrain,
                    tanks = tanks,
                    activeTankIndex = activeIdx,
                    powerUpCrates = powerUpCrates,
                    projectiles = projectiles,
                    particles = particles,
                    floatingTexts = floatingTexts,
                    trajectoryPoints = trajectoryPoints,
                    windSpeed = windSpeed,
                    isFiring = isActionActive,
                    onAimChange = { angle, power ->
                        if (screenState != GameScreenState.REPLAYING) {
                            viewModel.setAimAngle(angle)
                            viewModel.setAimPower(power)
                        }
                    },
                    lastShotTrail = lastShotTrail,
                    isPracticeMode = isPractice,
                    modifier = Modifier.fillMaxSize()
                )

                // Floating Replay Banner below top HUD
                if (screenState == GameScreenState.REPLAYING && replayState != null) {
                    ReplayBannerCard(
                        rState = replayState!!,
                        onSkip = { viewModel.skipReplay() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 36.dp)
                    )
                }

                // Slim low-opacity floating Top HUD Bar
                Surface(
                    color = Color(0x4D090D16),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .displayCutoutPadding()
                        .padding(start = 6.dp, end = 6.dp, top = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Back + inline Mode/Round/Scores + Active Tank Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { viewModel.returnToMenu() }
                                    .testTag("back_to_menu_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Menu",
                                    tint = Color(0xFFE2E8F0),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (isPractice) {
                                Text(
                                    text = "PRACTICE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFBBF24),
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$practiceHits/$practiceShots",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFEF08A),
                                    modifier = Modifier.testTag("practice_stats_label"),
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = "R$currentRound/${settings.roundsCount}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF7DD3FC),
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "P1:${roundScores[0] ?: 0}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00E5FF),
                                    maxLines = 1
                                )
                                Text(
                                    text = "P2:${roundScores[1] ?: 0}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF6B6B),
                                    maxLines = 1
                                )

                                if (activeTank != null) {
                                    val turnLabel = when {
                                        screenState == GameScreenState.REPLAYING -> "REPLAY"
                                        isCorrespondence -> activeTank.name.uppercase()
                                        !activeTank.isHuman -> "AI"
                                        else -> activeTank.name.uppercase()
                                    }
                                    val pillAccent = if (isCorrespondence) {
                                        if (activeTank.id == localPlayerIndex) Color(0xFF10B981) else Color(0xFFF59E0B)
                                    } else activeTank.color

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(pillAccent.copy(alpha = 0.18f))
                                            .border(1.dp, pillAccent.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
                                            .let { mod ->
                                                if (isCorrespondence) {
                                                    mod.clickable {
                                                        renameInput = activeTank.name
                                                        showLandscapeRenameDialog = true
                                                    }
                                                } else mod
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = turnLabel,
                                            color = pillAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isCorrespondence) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Rename Player",
                                                tint = pillAccent,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }

                                    if (!isCorrespondence) {
                                        Text(
                                            text = "$${activeTank.cash}",
                                            color = Color(0xFFFFD700),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = "T#$currentTurnNumber",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Center: Compact Wind Pill (clickable in Practice Mode to cycle wind)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .let { mod ->
                                    if (isPractice) {
                                        mod
                                            .clickable(enabled = !isActionActive) {
                                                viewModel.cyclePracticeWind()
                                            }
                                            .testTag("practice_wind_chip")
                                    } else mod
                                }
                        ) {
                            WindIndicator(windSpeed = windSpeed, compact = true)
                        }

                        // Right: Practice Controls OR Correspondence Controls OR Buffs + Armory + Mute
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isPractice) {
                                HudChip(
                                    text = if (practiceTracerEnabled) "ARC ON" else "ARC OFF",
                                    accent = if (practiceTracerEnabled) Color(0xFFD500F9) else Color(0xFF64748B),
                                    onClick = { viewModel.togglePracticeTracer() },
                                    modifier = Modifier.testTag("practice_tracer_toggle")
                                )
                                HudChip(
                                    icon = Icons.Default.TrackChanges,
                                    text = "TARGET",
                                    accent = Color(0xFFF59E0B),
                                    enabled = !isActionActive,
                                    onClick = { viewModel.movePracticeTarget() },
                                    modifier = Modifier.testTag("practice_move_target_button")
                                )
                                HudChip(
                                    icon = Icons.Default.Refresh,
                                    text = "RESET",
                                    accent = Color(0xFF38BDF8),
                                    enabled = !isActionActive,
                                    onClick = { viewModel.resetPracticeArena() },
                                    modifier = Modifier.testTag("practice_reset_button")
                                )
                            } else if (isCorrespondence) {
                                HudChip(
                                    icon = Icons.Default.SwapHoriz,
                                    text = "P${localPlayerIndex + 1}",
                                    accent = Color(0xFFCBD5E1),
                                    onClick = {
                                        val nextRole = (localPlayerIndex + 1) % 2
                                        viewModel.setLocalPlayerIndex(nextRole)
                                        viewModel.addFloatingText("Role set to Player ${nextRole + 1}", 500f, 120f, Color(0xFF38BDF8))
                                    },
                                    modifier = Modifier.testTag("switch_player_role_chip")
                                )
                                HudChip(
                                    icon = if (isCheckingRemote) null else Icons.Default.CloudSync,
                                    text = if (isCheckingRemote) "..." else "SYNC",
                                    accent = Color(0xFF38BDF8),
                                    enabled = !isCheckingRemote,
                                    showSpinner = isCheckingRemote,
                                    onClick = {
                                        isCheckingRemote = true
                                        viewModel.syncCorrespondenceRemote(context) { success, msg ->
                                            isCheckingRemote = false
                                            viewModel.addFloatingText(msg, 500f, 100f, if (success) Color(0xFF10B981) else Color(0xFFEF4444))
                                        }
                                    },
                                    modifier = Modifier.testTag("turn_indicator_sync_button")
                                )
                                HudChip(
                                    text = "ARMORY",
                                    accent = Color(0xFF38BDF8),
                                    enabled = !isActionActive,
                                    onClick = { viewModel.openShop() },
                                    modifier = Modifier.testTag("open_shop_button")
                                )
                            } else if (activeTank != null) {
                                if (activeTank.isShieldActive) {
                                    BuffBadge(icon = Icons.Default.Shield, text = "${activeTank.shield}", color = Color(0xFF00E5FF))
                                }
                                if (activeTank.hasDoubleDamage) {
                                    BuffBadge(icon = Icons.Default.Whatshot, text = "2x", color = Color(0xFFFF1744))
                                }
                                if (activeTank.hasSuperPropulsion) {
                                    BuffBadge(icon = Icons.Default.ElectricBolt, text = "HYP", color = Color(0xFFFFEA00))
                                }
                                if (activeTank.hasLaserGuide) {
                                    BuffBadge(icon = Icons.Default.Whatshot, text = "ARC", color = Color(0xFFD500F9))
                                }
                                HudChip(
                                    text = "ARMORY",
                                    accent = Color(0xFF38BDF8),
                                    enabled = !isActionActive,
                                    onClick = { viewModel.openShop() },
                                    modifier = Modifier.testTag("open_shop_button")
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        isMuted = !isMuted
                                        viewModel.audio.isMuted = isMuted
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = if (isMuted) Color(0xFF94A3B8) else Color(0xFF7DD3FC),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Floating Compact Translucent Bottom Control Deck
                if (activeTank != null) {
                    TacticalControlDeck(
                        activeTank = activeTank,
                        isFiring = isActionActive,
                        onMove = { direction -> viewModel.driveTank(direction) },
                        onAngleChange = { angle -> viewModel.setAimAngle(angle) },
                        onAngleAdjust = { delta -> viewModel.adjustAimAngle(delta) },
                        onPowerChange = { power -> viewModel.setAimPower(power) },
                        onPowerAdjust = { delta -> viewModel.adjustAimPower(delta) },
                        onSelectWeapon = { wpn -> viewModel.selectWeapon(wpn) },
                        onFire = { viewModel.fireWeapon() },
                        onOpenShop = { viewModel.openShop() },
                        isLandscape = true,
                        isPracticeMode = isPractice,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .displayCutoutPadding()
                            .padding(start = 6.dp, end = 6.dp, bottom = 2.dp)
                    )
                }
            }
        } else {
            // Portrait Layout
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xE60F172A))
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.returnToMenu() },
                            modifier = Modifier.testTag("back_to_menu_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Menu",
                                tint = Color(0xFF94A3B8)
                            )
                        }

                        if (isPractice) {
                            Column {
                                Text(
                                    text = "PRACTICE RANGE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFF59E0B),
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "HITS $practiceHits / $practiceShots",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFEF08A)
                                )
                            }
                        } else {
                            Column {
                                Text(
                                    text = "ROUND $currentRound OF ${settings.roundsCount}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF38BDF8),
                                    letterSpacing = 1.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "P1: ${roundScores[0] ?: 0}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF00E5FF)
                                    )
                                    Text(
                                        text = " • ",
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = "P2: ${roundScores[1] ?: 0}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFF5252)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.let { mod ->
                            if (isPractice) mod.clickable(enabled = !isActionActive) { viewModel.cyclePracticeWind() } else mod
                        }
                    ) {
                        WindIndicator(windSpeed = windSpeed)
                    }

                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            viewModel.audio.isMuted = isMuted
                        }
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = if (isMuted) Color(0xFF64748B) else Color(0xFF38BDF8)
                        )
                    }
                }

                if (isPractice) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0B132B))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudChip(
                            text = if (practiceTracerEnabled) "ARC ON" else "ARC OFF",
                            accent = if (practiceTracerEnabled) Color(0xFFD500F9) else Color(0xFF64748B),
                            onClick = { viewModel.togglePracticeTracer() },
                            modifier = Modifier.testTag("practice_tracer_toggle")
                        )
                        HudChip(
                            icon = Icons.Default.TrackChanges,
                            text = "TARGET",
                            accent = Color(0xFFF59E0B),
                            enabled = !isActionActive,
                            onClick = { viewModel.movePracticeTarget() },
                            modifier = Modifier.testTag("practice_move_target_button")
                        )
                        HudChip(
                            icon = Icons.Default.Refresh,
                            text = "RESET",
                            accent = Color(0xFF38BDF8),
                            enabled = !isActionActive,
                            onClick = { viewModel.resetPracticeArena() },
                            modifier = Modifier.testTag("practice_reset_button")
                        )
                    }
                } else if (activeTank != null) {
                    TurnIndicator(
                        activeTank = activeTank,
                        matchMode = settings.matchMode,
                        currentMatchId = currentMatchId,
                        turnNumber = currentTurnNumber,
                        currentRound = currentRound,
                        totalRounds = settings.roundsCount,
                        isFiring = isActionActive,
                        isReplaying = screenState == GameScreenState.REPLAYING,
                        localPlayerIndex = localPlayerIndex,
                        isCheckingRemote = isCheckingRemote,
                        onCheckRemoteTurn = {
                            isCheckingRemote = true
                            viewModel.syncCorrespondenceRemote(context) { success, msg ->
                                isCheckingRemote = false
                                viewModel.addFloatingText(msg, 500f, 100f, if (success) Color(0xFF10B981) else Color(0xFFEF4444))
                            }
                        },
                        onSwitchRole = {
                            val nextRole = (localPlayerIndex + 1) % 2
                            viewModel.setLocalPlayerIndex(nextRole)
                            viewModel.addFloatingText("Role set to Player ${nextRole + 1}", 500f, 120f, Color(0xFF38BDF8))
                        },
                        onRenamePlayer = { tankId, newName ->
                            viewModel.setTankName(tankId, newName, context)
                            viewModel.addFloatingText("Commander renamed to $newName!", 500f, 120f, Color(0xFF10B981))
                        },
                        isLandscape = false
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    GameCanvas(
                        terrain = viewModel.terrain,
                        tanks = tanks,
                        activeTankIndex = activeIdx,
                        powerUpCrates = powerUpCrates,
                        projectiles = projectiles,
                        particles = particles,
                        floatingTexts = floatingTexts,
                        trajectoryPoints = trajectoryPoints,
                        windSpeed = windSpeed,
                        isFiring = isActionActive,
                        onAimChange = { angle, power ->
                            if (screenState != GameScreenState.REPLAYING) {
                                viewModel.setAimAngle(angle)
                                viewModel.setAimPower(power)
                            }
                        },
                        lastShotTrail = lastShotTrail,
                        isPracticeMode = isPractice
                    )

                    if (screenState == GameScreenState.REPLAYING && replayState != null) {
                        ReplayBannerCard(
                            rState = replayState!!,
                            onSkip = { viewModel.skipReplay() },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                        )
                    }
                }

                if (activeTank != null) {
                    TacticalControlDeck(
                        activeTank = activeTank,
                        isFiring = isActionActive,
                        onMove = { direction -> viewModel.driveTank(direction) },
                        onAngleChange = { angle -> viewModel.setAimAngle(angle) },
                        onAngleAdjust = { delta -> viewModel.adjustAimAngle(delta) },
                        onPowerChange = { power -> viewModel.setAimPower(power) },
                        onPowerAdjust = { delta -> viewModel.adjustAimPower(delta) },
                        onSelectWeapon = { wpn -> viewModel.selectWeapon(wpn) },
                        onFire = { viewModel.fireWeapon() },
                        onOpenShop = { viewModel.openShop() },
                        isLandscape = false,
                        isPracticeMode = isPractice,
                        modifier = Modifier.navigationBarsPadding()
                    )
                }
            }
        }

        // Rename Dialog for Landscape Correspondence Mode
        if (showLandscapeRenameDialog && activeTank != null) {
            AlertDialog(
                onDismissRequest = { showLandscapeRenameDialog = false },
                title = {
                    Text("Rename Tank ${activeTank.id + 1}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column {
                        Text(
                            "Set your commander name for this correspondence battle.",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = renameInput,
                            onValueChange = { renameInput = it },
                            label = { Text("Commander Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF1E293B),
                                unfocusedContainerColor = Color(0xFF1E293B),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (renameInput.isNotBlank()) {
                                viewModel.setTankName(activeTank.id, renameInput.trim(), context)
                                viewModel.addFloatingText("Commander renamed to ${renameInput.trim()}!", 500f, 120f, Color(0xFF10B981))
                            }
                            showLandscapeRenameDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                    ) {
                        Text("SAVE")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showLandscapeRenameDialog = false }) {
                        Text("CANCEL")
                    }
                },
                containerColor = Color(0xFF0F172A),
                textContentColor = Color.White,
                titleContentColor = Color.White
            )
        }

        // Overlay Dialogs based on ScreenState
        when (screenState) {
            GameScreenState.SHOP -> {
                if (activeTank != null) {
                    ShopDialog(
                        activeTank = activeTank,
                        onBuyWeapon = { viewModel.buyWeapon(it) },
                        onBuyShield = { viewModel.buyShieldBattery() },
                        onBuyFuel = { viewModel.buyFuelRefill() },
                        onBuyRepair = { viewModel.buyNaniteRepair() },
                        onDismiss = { viewModel.closeShop() }
                    )
                }
            }
            GameScreenState.ROUND_OVER -> {
                RoundOverDialog(
                    roundNumber = currentRound,
                    winner = roundWinner,
                    scores = roundScores,
                    onNextRound = { viewModel.nextRound() },
                    onOpenShop = { viewModel.openShop() }
                )
            }
            GameScreenState.MATCH_OVER -> {
                MatchOverDialog(
                    winner = matchWinner,
                    scores = roundScores,
                    onPlayAgain = { viewModel.startMatch() },
                    onMainMenu = { viewModel.returnToMenu() }
                )
            }
            GameScreenState.CORRESPONDENCE_SHARE -> {
                val p1 = tanks.getOrNull(0)?.name ?: "Player 1"
                val p2 = tanks.getOrNull(1)?.name ?: "Player 2"
                val decodedTurn = remember(lastTurnCode) { CorrespondenceManager.decodeTurn(lastTurnCode) }
                CorrespondenceShareDialog(
                    turnCode = lastTurnCode,
                    matchId = currentMatchId,
                    isGameOver = decodedTurn?.isGameOver ?: false,
                    winnerName = decodedTurn?.winnerName ?: "",
                    p1Name = p1,
                    p2Name = p2,
                    onContinue = { viewModel.continueAfterShare() },
                    onMainMenu = { viewModel.returnToMenu() }
                )
            }
            else -> { /* In normal play or firing */ }
        }
    }
}

@Composable
private fun HudChip(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
    showSpinner: Boolean = false
) {
    Row(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = if (enabled) 0.12f else 0.06f))
            .border(1.dp, accent.copy(alpha = if (enabled) 0.55f else 0.25f), RoundedCornerShape(6.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (showSpinner) {
            CircularProgressIndicator(
                modifier = Modifier.size(10.dp),
                color = accent,
                strokeWidth = 1.6.dp
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = if (enabled) accent else Color(0xFF64748B),
                modifier = Modifier.size(11.dp)
            )
        }
        Text(
            text = text,
            color = if (enabled) accent else Color(0xFF64748B),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ReplayBannerCard(
    rState: ReplayBannerState,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.testTag("correspondence_replay_banner"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xE60F172A)),
        border = BorderStroke(1.5.dp, Color(0xFFF59E0B))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FastRewind,
                    contentDescription = "Replay",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(16.dp)
                )
            }

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "REPLAY: ${rState.shooterName.uppercase()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFF59E0B),
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = " (T#${rState.turnNumber})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF94A3B8)
                    )
                }
                Text(
                    text = "${rState.weaponName} • ${rState.angle.toInt()}° • ${rState.power.toInt()}%",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFE2E8F0)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Button(
                onClick = onSkip,
                modifier = Modifier
                    .height(30.dp)
                    .testTag("skip_replay_button"),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                border = BorderStroke(1.dp, Color(0xFF475569))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "SKIP",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.Default.FastForward,
                        contentDescription = "Skip Replay",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

