package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ScoreEntity
import com.example.game.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@Composable
fun BubbleShooterApp(viewModel: BubbleShooterViewModel) {
    val state by viewModel.uiState.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF1A1C1E) // Immersive UI Main Dark Background
    ) {
        // Shared animated space stars backdrop
        SpaceStarsBackdrop()

        Crossfade(targetState = state.gameState, label = "ScreenTransition") { currentScreen ->
            when (currentScreen) {
                "MENU" -> MainMenuScreen(state, viewModel)
                "LEADERBOARD" -> LeaderboardScreen(state, viewModel)
                "PLAYING" -> GamePlayScreen(state, viewModel)
                "PAUSED" -> GamePlayScreen(state, viewModel) // Showing Pause model overlay on top
                "GAME_OVER" -> GamePlayScreen(state, viewModel) // Showing Game Over model overlay
            }
        }
    }
}

@Composable
fun SpaceStarsBackdrop() {
    val infiniteTransition = rememberInfiniteTransition(label = "Stars")
    val starAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StarAlpha"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val random = Random(42) // Fixed seed for stars positions

        for (i in 0 until 60) {
            val sx = random.nextFloat() * width
            val sy = random.nextFloat() * height
            val r = (1f..3f).random(random)
            val speedFactor = if (i % 3 == 0) starAlpha else 0.5f
            drawCircle(
                color = Color.White.copy(alpha = speedFactor),
                radius = r,
                center = Offset(sx, sy)
            )
        }

        // Draw soft grid lines for cyberpunk neon atmosphere
        val cols = 10
        val rows = 15
        val cellW = width / cols
        val cellH = height / rows

        for (col in 0..cols) {
            drawLine(
                color = Color(0xFF05D9E8).copy(alpha = 0.05f),
                start = Offset(col * cellW, 0f),
                end = Offset(col * cellW, height),
                strokeWidth = 1f
            )
        }
        for (row in 0..rows) {
            drawLine(
                color = Color(0xFFFF2A6D).copy(alpha = 0.05f),
                start = Offset(0f, row * cellH),
                end = Offset(width, row * cellH),
                strokeWidth = 1f
            )
        }
    }
}

// Fixed float random extension
private fun ClosedRange<Float>.random(random: Random): Float {
    return start + random.nextFloat() * (endInclusive - start)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainMenuScreen(state: GameUiState, viewModel: BubbleShooterViewModel) {
    var localName by remember { mutableStateOf(state.playerName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .navigationBarsPadding()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Main glowing title
        Text(
            text = "BUBBLE SHOOTER",
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF05D9E8), // Electric Cyan
            textAlign = TextAlign.Center,
            modifier = Modifier
                .shadow(12.dp, CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        Text(
            text = "SYNTHWAVE ARCADE EDITION",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFFFF2A6D), // Neon Pink/Rose
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 48.dp)
        )

        // Custom High Score Banner
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(bottom = 36.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF004A77).copy(alpha = 0.25f)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF00639B).copy(alpha = 0.8f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Trophy",
                    tint = Color(0xFFD1E4FF),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ALL-TIME HIGH SCORE",
                        fontSize = 11.sp,
                        color = Color(0xFFD1E4FF).copy(alpha = 0.7f),
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "${state.highScore}",
                        fontSize = 22.sp,
                        color = Color(0xFFD1E4FF),
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Nickname Input Box
        OutlinedTextField(
            value = localName,
            onValueChange = {
                localName = it
                viewModel.changePlayerName(it)
            },
            label = { Text("PLAYER TAG", color = Color(0xFFD1E4FF).copy(alpha = 0.7f), fontFamily = FontFamily.Monospace) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(bottom = 24.dp)
                .testTag("player_name_input"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF00639B),
                unfocusedBorderColor = Color(0xFF3E4759),
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            ),
            trailingIcon = {
                Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFFD1E4FF))
            }
        )

        // PLAY Button
        Button(
            onClick = { viewModel.startGame(localName) },
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(56.dp)
                .padding(bottom = 8.dp)
                .testTag("play_button"),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77), contentColor = Color(0xFFD1E4FF)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF00639B)),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play", modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "START PROJECTILE SYSTEMS",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Leaderboards Button
        Button(
            onClick = { viewModel.showLeaderboard() },
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(56.dp)
                .padding(bottom = 24.dp)
                .testTag("leaderboards_button"),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E4759), contentColor = Color(0xFFD1E4FF)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.List, contentDescription = "Leaderboard", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "RECORDS & LEADERBOARDS",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Tech tip summary bottom of splash
        Text(
            text = "Aim using drags, release to shoot. Pop groups of 3! Laser columns and Bomb explosions grant immense multipliers. Stage speed increases each level.",
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
            lineHeight = 14.sp
        )
    }
}

@Composable
fun LeaderboardScreen(state: GameUiState, viewModel: BubbleShooterViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.returnToMenu() },
                modifier = Modifier
                    .background(Color(0xFF3E4759).copy(alpha = 0.5f), CircleShape)
                    .border(1.dp, Color(0xFF00639B).copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFFD1E4FF))
            }
            Text(
                text = "HIGH SCORES",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFD1E4FF)
            )
            IconButton(
                onClick = { viewModel.clearLeaderboard() },
                modifier = Modifier.background(Color.Red.copy(alpha = 0.15f), CircleShape)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Clear", tint = Color.Red)
            }
        }

        if (state.topScoresList.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFD1E4FF).copy(alpha = 0.3f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "NO COMPLETED MISSIONS YET",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFD1E4FF).copy(alpha = 0.6f)
                    )
                    Text(
                        text = "Fly into the bubble void and log your first high score!",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFD1E4FF).copy(alpha = 0.4f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(state.topScoresList) { index, item ->
                    LeaderboardRow(index, item)
                }
            }
        }

        Button(
            onClick = { viewModel.returnToMenu() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77), contentColor = Color(0xFFD1E4FF)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF00639B)),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(50.dp)
        ) {
            Text(
                text = "RETURN TO CONTROL ROOM",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun LeaderboardRow(index: Int, item: ScoreEntity) {
    val gradientColors = when (index) {
        0 -> listOf(Color(0xFFFEE440), Color(0xFFFF9F1C)) // Gold Tier
        1 -> listOf(Color(0xFF05D9E8), Color(0xFF00F5D4)) // Silver Tier
        2 -> listOf(Color(0xFFFF2A6D), Color(0xFF9B51E0)) // Bronze Tier
        else -> listOf(Color.White.copy(alpha = 0.1f), Color.White.copy(alpha = 0.05f))
    }

    val isTop3 = index < 3

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isTop3) Color(0xFF004A77).copy(alpha = 0.25f) else Color(0xFF3E4759).copy(alpha = 0.15f)
        ),
        border = if (isTop3) BorderStroke(1.dp, Color(0xFF00639B).copy(alpha = 0.8f)) else BorderStroke(0.5.dp, Color.White.copy(alpha = 0.1f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rank Number Hexagon Badge Custom representation
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isTop3) gradientColors.first() else Color.White.copy(alpha = 0.1f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = if (isTop3) Color(0xFF111315) else Color.White
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.playerName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (isTop3) Color.White else Color.White.copy(alpha = 0.8f)
                )

                val dateFormatted = remember(item.timestamp) {
                    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    sdf.format(Date(item.timestamp))
                }
                Text(
                    text = "STG ${item.level} | $dateFormatted",
                    fontSize = 10.sp,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.5f),
                    fontFamily = FontFamily.Monospace
                )
            }

            Text(
                text = "${item.score}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = if (isTop3) gradientColors.first() else Color(0xFFD1E4FF)
            )
        }
    }
}

@Composable
fun GamePlayScreen(state: GameUiState, viewModel: BubbleShooterViewModel) {
    // Determine bounds dynamically
    var sizeInitialized by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // TOP HEADER - PREMIUM IMMERSIVE UI STYLING
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1C1E).copy(alpha = 0.8f))
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stats left: SCORE
            Column {
                Text(
                    text = "SCORE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.7f),
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${state.currentScore}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD1E4FF),
                    fontFamily = FontFamily.Monospace
                )
            }

            // Middle: LEVEL BADGE with bg-[#004A77] border border-[#00639B] rounded-full
            Row(
                modifier = Modifier
                    .background(Color(0xFF004A77), RoundedCornerShape(50.dp))
                    .border(1.dp, Color(0xFF00639B), RoundedCornerShape(50.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LEVEL ${state.currentLevel}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD1E4FF),
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            // Stats right: BEST (High score)
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "BEST",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.7f),
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${max(state.highScore, state.currentScore)}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.8f),
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Active Combos / Ceiling Warning Notification Bar
        AnimatedVisibility(
            visible = state.comboMultiplier >= 2,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color(0xFFFF2A6D).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFFF2A6D),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MULTIPLIER BOOST ACTIVE: ${state.comboMultiplier}X!",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                }
            }
        }

        // Main game Canvas play zone
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .border(2.dp, Color(0xFF00639B).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF111315).copy(alpha = 0.9f))
                .onGloballyPositioned { coordinates ->
                    val size = coordinates.size
                    viewModel.setCanvasDimensions(size.width.toFloat(), size.height.toFloat())
                    sizeInitialized = true
                }
                .pointerInput(sizeInitialized) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            viewModel.aimAt(offset.x, offset.y)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            viewModel.aimAt(change.position.x, change.position.y)
                        },
                        onDragEnd = {
                            viewModel.fireProjectile()
                        }
                    )
                }
                .pointerInput(sizeInitialized) {
                    detectTapGestures { offset ->
                        // Fine-tuned single tapped: aim and fire directly
                        viewModel.aimAt(offset.x, offset.y)
                        viewModel.fireProjectile()
                    }
                }
                .testTag("game_canvas_box")
        ) {
            GameEngineCanvas(state)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // PREMIUM IMMERSIVE UI FOOTER PANEL
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 24.dp, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Color(0xFF111315))
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // CONTROLS PANEL: Power-ups inventory and Queue swapper inside
                GamePlayControls(state, viewModel)

                // Navigation/Option status block
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Control Room Back Menu icon
                    IconButton(
                        onClick = { viewModel.returnToMenu() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Home",
                            tint = Color(0xFFC2C7CF),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Play (Active Run) Capsule badge
                    Row(
                        modifier = Modifier
                            .background(Color(0xFF004A77), RoundedCornerShape(50.dp))
                            .border(1.dp, Color(0xFF00639B), RoundedCornerShape(50.dp))
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFFD1E4FF),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "PLAYING",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD1E4FF),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Settings / Pause overlay trigger button
                    IconButton(
                        onClick = { viewModel.pauseGame() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Menu / Pause",
                            tint = Color(0xFFC2C7CF),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }

    // Modal overlays
    if (state.gameState == "PAUSED") {
        PauseMenuModal(state, viewModel)
    }

    if (state.gameState == "GAME_OVER") {
        GameOverModal(state, viewModel)
    }
}

@Composable
fun GameEngineCanvas(state: GameUiState) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val r = width / 16f // Bubble radius matching state calculations

        // 1. Draw Dotted Aiming Trajectory Line (only when projectile is idle)
        if (!state.currentProjectile.active) {
            state.aimLinePoints.forEach { point ->
                drawCircle(
                    color = Color(0xFF05D9E8).copy(alpha = 0.6f),
                    radius = 3f,
                    center = Offset(point.first, point.second)
                )
            }
        }

        // 2. Draw Bubbles Grid
        state.grid.forEach { row ->
            row.forEach { cell ->
                if (cell.color != null) {
                    drawGlowingBubble(cell.cx, cell.cy, r, cell.color.composeColor)
                } else if (cell.powerUpType != null) {
                    drawPowerUpBubble(cell.cx, cell.cy, r, cell.powerUpType)
                }
            }
        }

        // 3. Draw Projectile Bubble is shot
        val proj = state.currentProjectile
        if (proj.active) {
            if (proj.powerUpType != null) {
                drawPowerUpBubble(proj.x, proj.y, r, proj.powerUpType)
            } else if (proj.color != null) {
                drawGlowingBubble(proj.x, proj.y, r, proj.color.composeColor)
            }
        } else {
            // Drawn nestled in shooter cannon launcher
            if (proj.powerUpType != null) {
                drawPowerUpBubble(state.shooterCenter.x, state.shooterCenter.y, r, proj.powerUpType)
            } else if (proj.color != null) {
                drawGlowingBubble(state.shooterCenter.x, state.shooterCenter.y, r, proj.color.composeColor)
            }
        }

        // 4. Draw Falling/Floating Bubble Cascades
        state.fallingBubbles.forEach { b ->
            if (b.color != null) {
                drawGlowingBubble(b.x, b.y, r, b.color.composeColor, b.alpha)
            } else if (b.powerUpType != null) {
                drawPowerUpBubble(b.x, b.y, r, b.powerUpType, b.alpha)
            }
        }

        // 5. Draw Shooter Cannon Launcher visuals
        drawShooterCannon(state.shooterCenter.x, state.shooterCenter.y, r * 1.5f, state.aimAngle)

        // 6. Draw Sparkle explosion particles
        state.particles.forEach { p ->
            drawCircle(
                color = p.color.copy(alpha = p.alpha),
                radius = p.size,
                center = Offset(p.x, p.y)
            )
        }

        // 7. Render Floating Text indicators (Combos, Points) directly
        // Inside Compose custom drawings canvas, doing text is possible via native canvas drawContext
        // We can let compose render beautiful HTML equivalent overlays or draw directly using drawContext.canvas.nativeCanvas
        // Wait, doing Canvas-based typography in Android remains complex on multi-API level, so we can overlay normal Compose text blocks in the Box!
        // Yes, having floating compose Text elements in coordinates is extremely modular, crisp, and robust! Let's do that via Compose overlays!
    }

    // Compose Text Overlay Box for Points / Drifting notifications
    Box(modifier = Modifier.fillMaxSize()) {
        state.floatingTexts.forEach { ft ->
            Text(
                text = ft.text,
                fontSize = (13f * ft.scale).sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = ft.color.copy(alpha = ft.alpha),
                modifier = Modifier
                    .offset(
                        x = LocalContext.current.resources.displayMetrics.scaledDensity.let { d ->
                            val scaleDensity = if (d > 0) d else 2.6f
                            (ft.x / scaleDensity - 40f).dp // Recalculate roughly
                        },
                        y = LocalContext.current.resources.displayMetrics.scaledDensity.let { d ->
                            val scaleDensity = if (d > 0) d else 2.6f
                            (ft.py / scaleDensity).dp
                        }
                    )
            )
        }

        // Limit warning: alert when too many misses push ceiling down or bubble row breaches
        val rowsFilled = state.grid.count { r -> r.any { it.color != null || it.powerUpType != null } }
        val tooClose = rowsFilled >= 8
        if (tooClose) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color.Red),
                    modifier = Modifier.padding(top = 100.dp)
                ) {
                    Text(
                        text = "WARNING: CONTAINMENT ZONE BREACH IMMINENT!",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// Draw sphere shiny glossy glowing bubble
fun DrawScope.drawGlowingBubble(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float = 1.0f) {
    // Glow aura
    drawCircle(
        color = color.copy(alpha = 0.22f * alpha),
        radius = radius * 1.25f,
        center = Offset(cx, cy)
    )

    // Main Sphere Gradient
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha),
                color.copy(alpha = alpha),
                color.copy(alpha = 0.8f * alpha),
                Color.Black.copy(alpha = 0.9f * alpha)
            ),
            center = Offset(cx - radius * 0.3f, cy - radius * 0.3f),
            radius = radius * 1.1f
        ),
        radius = radius,
        center = Offset(cx, cy)
    )

    // Outer Neon Ring Edge
    drawCircle(
        color = Color.White.copy(alpha = 0.7f * alpha),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 1.5f)
    )

    // Gloss / Specular Highlights
    drawCircle(
        color = Color.White.copy(alpha = 0.82f * alpha),
        radius = radius * 0.22f,
        center = Offset(cx - radius * 0.45f, cy - radius * 0.45f)
    )
}

// Draw specialized power-up bubbles (Bomb, Fireball, Rainbow)
fun DrawScope.drawPowerUpBubble(cx: Float, cy: Float, radius: Float, type: BubbleType, alpha: Float = 1.0f) {
    val coreColor = type.getColor()

    // Pulsing aura ring
    drawCircle(
        color = coreColor.copy(alpha = 0.15f * alpha),
        radius = radius * 1.4F,
        center = Offset(cx, cy)
    )

    // Solid base sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha),
                coreColor.copy(alpha = alpha),
                Color.Black.copy(alpha = 0.9f * alpha)
            ),
            center = Offset(cx, cy),
            radius = radius
        ),
        radius = radius,
        center = Offset(cx, cy)
    )

    // Inner custom Vector symbol depending on power type
    when (type) {
        BubbleType.BOMB -> {
            // Draw a cross plus sign for fuse/volatility
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(cx - radius * 0.4f, cy),
                end = Offset(cx + radius * 0.4f, cy),
                strokeWidth = 3f
            )
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(cx, cy - radius * 0.4f),
                end = Offset(cx, cy + radius * 0.4f),
                strokeWidth = 3f
            )
        }
        BubbleType.FIREBALL -> {
            // Draw upward pointing spike laser arrow
            val pPath = Path().apply {
                moveTo(cx, cy - radius * 0.5f)
                lineTo(cx - radius * 0.4f, cy + radius * 0.3f)
                lineTo(cx + radius * 0.4f, cy + radius * 0.3f)
                close()
            }
            drawPath(pPath, color = Color.White.copy(alpha = alpha))
        }
        BubbleType.RAINBOW -> {
            // Spectrum circles
            drawCircle(
                color = Color.Cyan.copy(alpha = 0.8f * alpha),
                radius = radius * 0.5f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = Color(0xFFFF2A6D).copy(alpha = 0.8f * alpha),
                radius = radius * 0.3f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )
        }
        else -> {}
    }

    // Outer glowing stroke
    drawCircle(
        color = coreColor.copy(alpha = alpha),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f)
    )
}

// Draw Cannon assembly that rotates with angle
fun DrawScope.drawShooterCannon(cx: Float, cy: Float, sizeLimit: Float, angleDegree: Float) {
    val angleRad = angleDegree * (PI.toFloat() / 180f)

    // Rotate drawing coordinates about (cx, cy)
    val barrelLength = sizeLimit * 1.5f
    val barrelWidth = sizeLimit * 0.5f

    // Direction vector of cannon pointer
    val px = cos(angleRad)
    val py = sin(angleRad)

    // Base glowing bracket dome
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF2A6D), Color(0xFF05D9E8))
        ),
        radius = sizeLimit * 0.7f,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = Color(0xFF03001e),
        radius = sizeLimit * 0.5f,
        center = Offset(cx, cy)
    )

    // Draw glowing barrel tube pointing in direction
    val barrelEnd = Offset(cx + px * barrelLength, cy + py * barrelLength)
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF05D9E8), Color(0xFFFF2A6D))
        ),
        start = Offset(cx, cy),
        end = barrelEnd,
        strokeWidth = barrelWidth,
        cap = StrokeCap.Round
    )

    // Visual core laser node in center
    drawCircle(
        color = Color(0xFF00F5D4),
        radius = sizeLimit * 0.25f,
        center = Offset(cx, cy)
    )
}

@Composable
fun GamePlayControls(state: GameUiState, viewModel: BubbleShooterViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Column: Swapper queue displays
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(Color(0xFF3E4759).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF00639B).copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .clickable { viewModel.swapBubbles() }
                .padding(8.dp)
                .testTag("swap_panel_button")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NEXT",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(4.dp))

                // Swap cue capsule
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            state.nextProjectilePowerUp?.getColor()
                                ?: state.nextProjectileColor.composeColor
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.nextProjectilePowerUp != null) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = { viewModel.swapBubbles() },
                modifier = Modifier
                    .size(28.dp)
                    .background(Color(0xFF004A77).copy(alpha = 0.6f), CircleShape)
                    .border(1.dp, Color(0xFF00639B).copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Swap queue",
                    tint = Color(0xFFD1E4FF),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Right Column: POWER UP SYSTEM inventory
        Row(
            modifier = Modifier
                .background(Color(0xFF3E4759).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF00639B).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PowerUpItemBadge(
                type = BubbleType.BOMB,
                count = state.powerUps.bombCount,
                isSelected = state.equippedPowerUp == BubbleType.BOMB,
                onClick = { viewModel.selectPowerUp(BubbleType.BOMB) }
            )
            PowerUpItemBadge(
                type = BubbleType.FIREBALL,
                count = state.powerUps.fireballCount,
                isSelected = state.equippedPowerUp == BubbleType.FIREBALL,
                onClick = { viewModel.selectPowerUp(BubbleType.FIREBALL) }
            )
            PowerUpItemBadge(
                type = BubbleType.RAINBOW,
                count = state.powerUps.rainbowCount,
                isSelected = state.equippedPowerUp == BubbleType.RAINBOW,
                onClick = { viewModel.selectPowerUp(BubbleType.RAINBOW) }
            )
        }
    }
}

@Composable
fun PowerUpItemBadge(type: BubbleType, count: Int, isSelected: Boolean, onClick: () -> Unit) {
    val icon = when (type) {
        BubbleType.BOMB -> Icons.Default.Warning // representing bomb
        BubbleType.FIREBALL -> Icons.Default.Build
        BubbleType.RAINBOW -> Icons.Default.Refresh
        else -> Icons.Default.Build
    }

    val glowColor = type.getColor()

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) Color(0xFF004A77) else Color(0xFF3E4759)
            )
            .border(
                1.dp,
                if (isSelected) Color(0xFF00639B) else Color.White.copy(alpha = 0.15f),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .testTag("powerup_${type.name.lowercase()}_button"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = type.getDisplayName(),
                tint = if (isSelected) Color(0xFFD1E4FF) else if (count > 0) Color(0xFFD1E4FF).copy(alpha = 0.8f) else Color.Gray,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "$count",
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = if (isSelected) Color(0xFFD1E4FF) else if (count > 0) Color(0xFFD1E4FF).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
fun PauseMenuModal(state: GameUiState, viewModel: BubbleShooterViewModel) {
    Dialog(onDismissRequest = { viewModel.resumeGame() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .shadow(16.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C1E)),
            border = BorderStroke(1.dp, Color(0xFF00639B).copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "TRANSMISSION PAUSED",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFD1E4FF),
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                Button(
                    onClick = { viewModel.resumeGame() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(bottom = 12.dp)
                        .testTag("resume_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77), contentColor = Color(0xFFD1E4FF)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF00639B))
                ) {
                    Text(
                        text = "RESUME ACTION",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Button(
                    onClick = { viewModel.startGame(state.playerName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(bottom = 12.dp)
                        .testTag("restart_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E4759), contentColor = Color(0xFFD1E4FF)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "RESTART RUN",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                TextButton(
                    onClick = { viewModel.returnToMenu() },
                    modifier = Modifier.fillMaxWidth()
                        .testTag("exit_to_menu_button")
                ) {
                    Text(
                        text = "ABANDON & RETURN TO CONTROL ROOM",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun GameOverModal(state: GameUiState, viewModel: BubbleShooterViewModel) {
    Dialog(onDismissRequest = { viewModel.returnToMenu() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .shadow(24.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1C1E)),
            border = BorderStroke(1.dp, Color(0xFF00639B).copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "MISSION TERMINATED",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFD1E4FF),
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Bubbles breached containment vertical zone.",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFD1E4FF).copy(alpha = 0.5f),
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // Stats Dashboard inside Dialog
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF3E4759).copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF00639B).copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "FINAL SCORE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFD1E4FF).copy(alpha = 0.5f)
                        )
                        Text(
                            text = "${state.currentScore}",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFD1E4FF)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "LEVEL REACHED",
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFD1E4FF).copy(alpha = 0.5f)
                                )
                                Text(
                                    text = "${state.currentLevel}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "PLAYER ID",
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFD1E4FF).copy(alpha = 0.5f)
                                )
                                Text(
                                    text = state.playerName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { viewModel.startGame(state.playerName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(bottom = 12.dp)
                        .testTag("game_over_retry_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004A77), contentColor = Color(0xFFD1E4FF)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF00639B))
                ) {
                    Text(
                        text = "LAUNCH NEW MISSION",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Button(
                    onClick = { viewModel.returnToMenu() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("game_over_menu_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E4759), contentColor = Color(0xFFD1E4FF)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "RETURN TO CONTROL ROOM",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

// Border glow custom shader simulator utility
fun borderStrokeGlow(color: Color) = BorderStroke(1.2.dp, color)
