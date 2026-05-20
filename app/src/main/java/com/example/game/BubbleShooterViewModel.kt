package com.example.game

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ScoreEntity
import com.example.data.ScoreRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.*

class BubbleShooterViewModel(application: Application) : AndroidViewModel(application) {

    private val scoreRepository: ScoreRepository
    private var gameLoopJob: Job? = null

    // Immutable Flow for UI observation
    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        scoreRepository = ScoreRepository(database.scoreDao())

        // Fetch top scores reactively
        viewModelScope.launch {
            scoreRepository.topScores.collect { scores ->
                _uiState.update { it.copy(topScoresList = scores) }
                if (scores.isNotEmpty()) {
                    _uiState.update { it.copy(highScore = scores.first().score) }
                }
            }
        }
    }

    // Grid Dimensions
    private val maxRows = 11
    private val evenRowCols = 8
    private val oddRowCols = 7

    // Screen Dimensions in virtual units or dynamically solved via canvas size on tick
    private var canvasWidth = 800f
    private var canvasHeight = 1200f
    private var bubbleRadius = 50f

    fun setCanvasDimensions(width: Float, height: Float) {
        if (width <= 0 || height <= 0) return
        canvasWidth = width
        canvasHeight = height
        bubbleRadius = width / 16f // 8 columns * 2 radius = 16 radius for full width

        // Update active projectile or shooter center if dimensions change
        _uiState.update { state ->
            val shooterX = width / 2f
            val shooterY = height - bubbleRadius * 2.5f

            // Recalculate positions of grid cells if radius changes
            val updatedGrid = recalculateGridCoordinates(state.grid, width)

            state.copy(
                shooterCenter = Offset(shooterX, shooterY),
                grid = updatedGrid
            )
        }
        recalculateAimLine()
    }

    private fun recalculateGridCoordinates(grid: List<List<BubbleUiCell>>, width: Float): List<List<BubbleUiCell>> {
        val r = width / 16f
        val h = sqrt(3f) * r
        return grid.mapIndexed { rowIndex, row ->
            row.mapIndexed { colIndex, cell ->
                val x = if (rowIndex % 2 == 0) {
                    (colIndex * 2f + 1f) * r
                } else {
                    (colIndex * 2f + 2f) * r
                }
                val y = r + rowIndex * h
                cell.copy(cx = x, cy = y)
            }
        }
    }

    fun startGame(playerName: String) {
        val nameToUse = playerName.ifBlank { "RetroShooter" }
        _uiState.update { state ->
            val initialGrid = generateRandomGrid(canvasWidth)
            state.copy(
                playerName = nameToUse,
                gameState = "PLAYING",
                currentScore = 0,
                currentLevel = 1,
                comboMultiplier = 0,
                grid = initialGrid,
                fallingBubbles = emptyList(),
                floatingTexts = emptyList(),
                particles = emptyList(),
                currentProjectile = generateRandomProjectile(state.shooterCenter),
                nextProjectileColor = StandardBubbleColor.getRandom(),
                nextProjectilePowerUp = null,
                missCount = 0,
                equippedPowerUp = null,
                powerUps = GamePowerUpInventory() // Standard count
            )
        }
        recalculateAimLine()
        startGameLoop()
    }

    fun resumeGame() {
        _uiState.update { it.copy(gameState = "PLAYING") }
        startGameLoop()
    }

    fun pauseGame() {
        _uiState.update { it.copy(gameState = "PAUSED") }
        stopGameLoop()
    }

    fun showLeaderboard() {
        _uiState.update { it.copy(gameState = "LEADERBOARD") }
        stopGameLoop()
    }

    fun returnToMenu() {
        _uiState.update { it.copy(gameState = "MENU") }
        stopGameLoop()
    }

    fun changePlayerName(newName: String) {
        _uiState.update { it.copy(playerName = newName) }
    }

    fun clearLeaderboard() {
        viewModelScope.launch {
            scoreRepository.clearAllScores()
        }
    }

    private fun generateRandomGrid(width: Float): List<List<BubbleUiCell>> {
        val r = width / 16f
        val h = sqrt(3f) * r
        val generated = mutableListOf<List<BubbleUiCell>>()

        // Total 11 rows (0 to 10)
        for (rowIndex in 0 until maxRows) {
            val cols = if (rowIndex % 2 == 0) evenRowCols else oddRowCols
            val rowList = mutableListOf<BubbleUiCell>()
            for (colIndex in 0 until cols) {
                val cx = if (rowIndex % 2 == 0) {
                    (colIndex * 2f + 1f) * r
                } else {
                    (colIndex * 2f + 2f) * r
                }
                val cy = r + rowIndex * h

                // Populate only top 4 rows
                val color = if (rowIndex < 4) StandardBubbleColor.getRandom() else null
                rowList.add(
                    BubbleUiCell(
                        row = rowIndex,
                        col = colIndex,
                        cx = cx,
                        cy = cy,
                        color = color,
                        powerUpType = null
                    )
                )
            }
            generated.add(rowList)
        }
        return generated
    }

    private fun generateRandomProjectile(center: Offset): ProjectileBubble {
        return ProjectileBubble(
            x = center.x,
            y = center.y,
            vx = 0f,
            vy = 0f,
            color = StandardBubbleColor.getRandom(),
            powerUpType = null,
            active = false
        )
    }

    // Aim cannon towards coordinates
    fun aimAt(touchX: Float, touchY: Float) {
        val state = _uiState.value
        if (state.gameState != "PLAYING" || state.currentProjectile.active) return

        val shooter = state.shooterCenter
        // Direction vector from shooter to touch
        val dx = touchX - shooter.x
        val dy = touchY - shooter.y

        // Calculate angle in radians
        var angleRad = atan2(dy, dx)

        // Restrict to upwards only: from -170 degrees (-2.96 rad) to -10 degrees (-0.17 rad)
        val minAngle = -170f * (PI.toFloat() / 180f)
        val maxAngle = -10f * (PI.toFloat() / 180f)

        if (angleRad > 0 && angleRad < PI.toFloat() / 2f) {
            angleRad = maxAngle
        } else if (angleRad > PI.toFloat() / 2f) {
            angleRad = minAngle
        } else {
            angleRad = max(minAngle, min(maxAngle, angleRad))
        }

        _uiState.update { it.copy(aimAngle = angleRad * (180f / PI.toFloat())) }
        recalculateAimLine()
    }

    // Toggle swap between current in-cannon bubble and next bubble
    fun swapBubbles() {
        val state = _uiState.value
        if (state.gameState != "PLAYING" || state.currentProjectile.active) return

        _uiState.update { s ->
            val curr = s.currentProjectile
            val nextC = s.nextProjectileColor
            val nextP = s.nextProjectilePowerUp

            s.copy(
                currentProjectile = curr.copy(
                    color = nextC,
                    powerUpType = nextP
                ),
                nextProjectileColor = curr.color ?: StandardBubbleColor.getRandom(),
                nextProjectilePowerUp = curr.powerUpType
            )
        }
        recalculateAimLine()
    }

    // Activate power-up
    fun selectPowerUp(type: BubbleType) {
        val state = _uiState.value
        if (state.gameState != "PLAYING" || state.currentProjectile.active) return

        _uiState.update { s ->
            val count = when (type) {
                BubbleType.BOMB -> s.powerUps.bombCount
                BubbleType.FIREBALL -> s.powerUps.fireballCount
                BubbleType.RAINBOW -> s.powerUps.rainbowCount
                else -> 0
            }

            if (count > 0) {
                // Equipping the power up transforms the projectile into this power up
                val newProj = s.currentProjectile.copy(
                    color = if (type == BubbleType.RAINBOW) null else StandardBubbleColor.getRandom(),
                    powerUpType = type
                )

                // Substract inventory
                val newInventory = when (type) {
                    BubbleType.BOMB -> s.powerUps.copy(bombCount = s.powerUps.bombCount - 1)
                    BubbleType.FIREBALL -> s.powerUps.copy(fireballCount = s.powerUps.fireballCount - 1)
                    BubbleType.RAINBOW -> s.powerUps.copy(rainbowCount = s.powerUps.rainbowCount - 1)
                    else -> s.powerUps
                }

                s.copy(
                    currentProjectile = newProj,
                    equippedPowerUp = type,
                    powerUps = newInventory
                )
            } else {
                // Add a floating warning
                val newTexts = s.floatingTexts + FloatingText(
                    x = canvasWidth / 2f,
                    y = s.shooterCenter.y - 120f,
                    text = "Out of ${type.getDisplayName()}!",
                    color = Color.Red
                )
                s.copy(floatingTexts = newTexts)
            }
        }
        recalculateAimLine()
    }

    // Launch the bubble!
    fun fireProjectile() {
        val state = _uiState.value
        if (state.gameState != "PLAYING" || state.currentProjectile.active) return

        _uiState.update { s ->
            val angleRad = s.aimAngle * (PI.toFloat() / 180f)
            val speed = canvasWidth * 0.025f // Proportional smooth speed (e.g. 20f on 800f width)
            val vx = speed * cos(angleRad)
            val vy = speed * sin(angleRad)

            s.copy(
                currentProjectile = s.currentProjectile.copy(
                    vx = vx,
                    vy = vy,
                    active = true
                ),
                equippedPowerUp = null // Consumed
            )
        }
    }

    private fun recalculateAimLine() {
        val state = _uiState.value
        val origin = state.shooterCenter
        val angleRad = state.aimAngle * (PI.toFloat() / 180f)

        var px = origin.x
        var py = origin.y
        var pvx = cos(angleRad)
        var pvy = sin(angleRad)

        val points = mutableListOf<Pair<Float, Float>>()
        points.add(Pair(px, py))

        val step = 15f
        var bounceCount = 0
        val maxBounces = 3
        val maxPoints = 40

        // Simulate projection
        for (i in 0 until maxPoints) {
            px += pvx * step
            py += pvy * step

            // Left/Right walls bounce
            val rVal = bubbleRadius
            if (px <= rVal) {
                px = rVal
                pvx = -pvx
                bounceCount++
                points.add(Pair(px, py))
            } else if (px >= canvasWidth - rVal) {
                px = canvasWidth - rVal
                pvx = -pvx
                bounceCount++
                points.add(Pair(px, py))
            }

            if (bounceCount >= maxBounces) break

            // Collision check along trajectory to stop dotted line where it hits
            var hitGrid = false
            for (row in state.grid) {
                for (cell in row) {
                    if (cell.color != null || cell.powerUpType != null) {
                        val dx = px - cell.cx
                        val dy = py - cell.cy
                        val dist = sqrt(dx*dx + dy*dy)
                        if (dist <= bubbleRadius * 1.9f) {
                            hitGrid = true
                            break
                        }
                    }
                }
                if (hitGrid) break
            }

            if (hitGrid || py <= bubbleRadius) {
                points.add(Pair(px, py))
                break
            }

            // Add regular points along direct path
            if (i % 2 == 0) {
                points.add(Pair(px, py))
            }
        }

        _uiState.update { it.copy(aimLinePoints = points) }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            while (true) {
                tick()
                delay(16) // ~60 FPS
            }
        }
    }

    private fun stopGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = null
    }

    private fun tick() {
        val state = _uiState.value
        if (state.gameState != "PLAYING") return

        var updatedProjectile = state.currentProjectile
        var updatedGrid = state.grid
        var updatedScore = state.currentScore
        var updatedCombo = state.comboMultiplier
        var updatedMissCount = state.missCount
        var projectileHit = false

        // 1. Move Projectile
        if (updatedProjectile.active) {
            var newX = updatedProjectile.x + updatedProjectile.vx
            var newY = updatedProjectile.y + updatedProjectile.vy
            var newVx = updatedProjectile.vx
            var newVy = updatedProjectile.vy

            // Wall Collision
            if (newX <= bubbleRadius) {
                newX = bubbleRadius
                newVx = -newVx
            } else if (newX >= canvasWidth - bubbleRadius) {
                newX = canvasWidth - bubbleRadius
                newVx = -newVx
            }

            // Top Ceiling Collision
            if (newY <= bubbleRadius) {
                newY = bubbleRadius
                projectileHit = true
            }

            // Grid Bubbles Collision Check
            var cellHit: BubbleUiCell? = null
            if (!projectileHit) {
                loop@ for (row in state.grid) {
                    for (cell in row) {
                        if (cell.color != null || cell.powerUpType != null) {
                            val dx = newX - cell.cx
                            val dy = newY - cell.cy
                            val dist = sqrt(dx * dx + dy * dy)
                            // Allow tighter collisions (sliding) with a 0.95 overlapping buffer
                            if (dist <= bubbleRadius * 1.9f) {
                                projectileHit = true
                                cellHit = cell
                                break@loop
                            }
                        }
                    }
                }
            }

            if (projectileHit) {
                // Settle Projectile in Grid
                val (newGrid, snappedCell) = settleBubbleInGrid(newX, newY, updatedGrid, updatedProjectile)
                updatedGrid = newGrid

                if (snappedCell != null) {
                    // Trigger match clearing
                    val matchResults = processCollisions(snappedCell, updatedGrid, updatedProjectile)
                    updatedGrid = matchResults.newGrid
                    updatedScore += matchResults.addedPoints
                    if (matchResults.clearedCount > 0) {
                        updatedCombo++
                        // Combo bonus!
                        if (updatedCombo > 1) {
                            val comboBonus = (updatedCombo - 1) * 50
                            updatedScore += comboBonus
                            triggerComboFloatText(snappedCell.cx, snappedCell.cy, updatedCombo, comboBonus)
                        }
                    } else {
                        updatedCombo = 0
                        updatedMissCount++
                    }

                    // Floating/hanging bubbles check
                    val dropResults = checkAndDropFloatingBubbles(updatedGrid)
                    updatedGrid = dropResults.newGrid
                    updatedScore += dropResults.addedPoints

                    // Spawn popping particles from matches
                    spawnParticles(matchResults.clearedCells, dropResults.droppedCells)

                    // Reset Projectile for next shot
                    updatedProjectile = ProjectileBubble(
                        x = state.shooterCenter.x,
                        y = state.shooterCenter.y,
                        vx = 0f,
                        vy = 0f,
                        color = state.nextProjectileColor,
                        powerUpType = state.nextProjectilePowerUp,
                        active = false
                    )

                    // Generate next shot
                    _uiState.update { s ->
                        // Sometimes grant a free random Power-Up in queue when score crosses milestones
                        val odds = (1..100).random()
                        val earnsPowerup = odds <= 12 // 12% chance for special bubble in next queue
                        val powerType = if (earnsPowerup) {
                            listOf(BubbleType.BOMB, BubbleType.FIREBALL, BubbleType.RAINBOW).random()
                        } else null

                        s.copy(
                            nextProjectileColor = StandardBubbleColor.getRandom(),
                            nextProjectilePowerUp = powerType
                        )
                    }

                    // Check for Ceiling Drop due to too many misses
                    val maxMissesBeforeDrop = max(3, 6 - state.currentLevel)
                    if (updatedMissCount >= maxMissesBeforeDrop) {
                        updatedMissCount = 0
                        val dropCeilingResults = dropCeiling(updatedGrid)
                        updatedGrid = dropCeilingResults.newGrid
                        if (dropCeilingResults.isGameOver) {
                            triggerGameOver(updatedScore)
                            return
                        }
                    }

                    // Check level completed
                    if (isGridEmpty(updatedGrid)) {
                        triggerLevelClear(updatedScore, state.currentLevel)
                        return
                    }

                    // Check Game Over (if any active bubble reaches final row)
                    if (checkGameOverHeight(updatedGrid)) {
                        triggerGameOver(updatedScore)
                        return
                    }
                } else {
                    // Critical snap failed or game over
                    triggerGameOver(updatedScore)
                    return
                }
            } else {
                updatedProjectile = updatedProjectile.copy(x = newX, y = newY, vx = newVx, vy = newVy)
            }
        }

        // 2. Animate and Tick falling/floating effects
        val animatedFalling = tickFallingBubbles(state.fallingBubbles)
        val animatedTexts = tickFloatingTexts(state.floatingTexts)
        val animatedParticles = tickParticles(state.particles)

        // 3. Emit update
        _uiState.update {
            it.copy(
                currentProjectile = updatedProjectile,
                grid = updatedGrid,
                currentScore = updatedScore,
                comboMultiplier = updatedCombo,
                missCount = updatedMissCount,
                fallingBubbles = animatedFalling,
                floatingTexts = animatedTexts,
                particles = animatedParticles
            )
        }
    }

    private fun isGridEmpty(grid: List<List<BubbleUiCell>>): Boolean {
        for (row in grid) {
            for (cell in row) {
                if (cell.color != null || cell.powerUpType != null) {
                    return false
                }
            }
        }
        return true
    }

    private fun checkGameOverHeight(grid: List<List<BubbleUiCell>>): Boolean {
        // Row index 9 or 10 having standard bubbles means they have breached containment zone
        val dangerRows = listOf(9, 10)
        for (rIndex in dangerRows) {
            if (rIndex < grid.size) {
                for (cell in grid[rIndex]) {
                    if (cell.color != null || cell.powerUpType != null) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun settleBubbleInGrid(
        px: Float,
        py: Float,
        grid: List<List<BubbleUiCell>>,
        proj: ProjectileBubble
    ): Pair<List<List<BubbleUiCell>>, BubbleUiCell?> {
        // Find closest empty cell
        var closestCell: BubbleUiCell? = null
        var minDist = Float.MAX_VALUE

        for (row in grid) {
            for (cell in row) {
                if (cell.color == null && cell.powerUpType == null) {
                    val dx = px - cell.cx
                    val dy = py - cell.cy
                    val dist = dx * dx + dy * dy
                    if (dist < minDist) {
                        minDist = dist
                        closestCell = cell
                    }
                }
            }
        }

        if (closestCell == null) {
            return Pair(grid, null)
        }

        // Settle color in selected empty cell
        val updatedGrid = grid.map { row ->
            row.map { cell ->
                if (cell.row == closestCell.row && cell.col == closestCell.col) {
                    cell.copy(
                        color = proj.color,
                        powerUpType = proj.powerUpType
                    )
                } else {
                    cell
                }
            }
        }

        // Return snapped grid cell
        val actualCell = updatedGrid[closestCell.row][closestCell.col]
        return Pair(updatedGrid, actualCell)
    }

    data class MatchResults(
        val newGrid: List<List<BubbleUiCell>>,
        val clearedCount: Int,
        val addedPoints: Int,
        val clearedCells: List<BubbleUiCell>
    )

    private fun processCollisions(
        snapped: BubbleUiCell,
        grid: List<List<BubbleUiCell>>,
        proj: ProjectileBubble
    ): MatchResults {
        val powerType = proj.powerUpType

        if (powerType == BubbleType.BOMB) {
            // EXPLOSION IN 2-RING RADIUS!
            val toExplode = mutableSetOf<BubbleUiCell>()
            toExplode.add(snapped)

            // Ring 1 neighbors
            val ring1 = getNeighbors(snapped, grid)
            toExplode.addAll(ring1)

            // Ring 2 neighbors
            val ring2 = mutableSetOf<BubbleUiCell>()
            for (cell1 in ring1) {
                ring2.addAll(getNeighbors(cell1, grid))
            }
            toExplode.addAll(ring2)

            // Clear them!
            val clearedList = toExplode.filter { it.color != null || it.powerUpType != null }
            val pointsEarned = clearedList.size * 15

            val updatedGrid = grid.map { row ->
                row.map { cell ->
                    val explodeMatch = toExplode.any { it.row == cell.row && it.col == cell.col }
                    if (explodeMatch) {
                        cell.copy(color = null, powerUpType = null)
                    } else {
                        cell
                    }
                }
            }

            // Spawn floating text
            triggerFloatText(snapped.cx, snapped.cy, "+$pointsEarned BOMB!", Color(0xFFFF5722))

            return MatchResults(
                newGrid = updatedGrid,
                clearedCount = clearedList.size,
                addedPoints = pointsEarned,
                clearedCells = clearedList
            )
        }

        if (powerType == BubbleType.FIREBALL) {
            // Flies through and pops vertical columns
            // Direct vertical beam clearance from shooter center up!
            // To emulate fireball properly, let's pop all bubbles that align with snapped col, or inside 1.5 radius of beam
            val colX = snapped.cx
            val toPop = mutableListOf<BubbleUiCell>()

            for (row in grid) {
                for (cell in row) {
                    if (cell.color != null || cell.powerUpType != null) {
                        val dx = abs(cell.cx - colX)
                        if (dx <= bubbleRadius * 1.5f && cell.cy <= snapped.cy) {
                            toPop.add(cell)
                        }
                    }
                }
            }

            val pointsEarned = toPop.size * 15
            val updatedGrid = grid.map { row ->
                row.map { cell ->
                    val popMatch = toPop.any { it.row == cell.row && it.col == cell.col }
                    if (popMatch) {
                        cell.copy(color = null, powerUpType = null)
                    } else {
                        cell
                    }
                }
            }

            triggerFloatText(snapped.cx, snapped.cy - 100f, "+$pointsEarned BURST!", Color(0xFFFFC107))

            return MatchResults(
                newGrid = updatedGrid,
                clearedCount = toPop.size,
                addedPoints = pointsEarned,
                clearedCells = toPop
            )
        }

        if (powerType == BubbleType.RAINBOW) {
            // Matches whatever color it lands next to!
            // First find neighbors of snapped, pick the most common color (or any color) as target
            val neighborsColors = getNeighbors(snapped, grid).mapNotNull { it.color }
            val targetColor = if (neighborsColors.isNotEmpty()) {
                neighborsColors.groupBy { it }.maxBy { it.value.size }.key
            } else {
                StandardBubbleColor.getRandom()
            }

            // Perform color BFS for targetColor starting at snapped cell!
            val matched = findConnectedColorGroup(snapped.copy(color = targetColor), grid, targetColor)
            if (matched.size >= 2) { // 2 matching adjacent plus rainbow itself = 3!
                val pointsEarned = matched.size * 10
                val updatedGrid = grid.map { row ->
                    row.map { cell ->
                        val isCleared = matched.any { it.row == cell.row && it.col == cell.col } || (cell.row == snapped.row && cell.col == snapped.col)
                        if (isCleared) {
                            cell.copy(color = null, powerUpType = null)
                        } else {
                            cell
                        }
                    }
                }

                val fullMatchedList = matched + snapped
                triggerFloatText(snapped.cx, snapped.cy, "+$pointsEarned PRISM!", Color(0xFFE040FB))

                return MatchResults(
                    newGrid = updatedGrid,
                    clearedCount = fullMatchedList.size,
                    addedPoints = pointsEarned,
                    clearedCells = fullMatchedList
                )
            } else {
                // Settle standard rainbow bubble as whatever color we chose so player can pop it next!
                val updatedGrid = grid.map { row ->
                    row.map { cell ->
                        if (cell.row == snapped.row && cell.col == snapped.col) {
                            cell.copy(color = targetColor, powerUpType = null)
                        } else {
                            cell
                        }
                    }
                }
                return MatchResults(updatedGrid, 0, 0, emptyList())
            }
        }

        // STANDARD BUBBLE MATCHING
        val matchColor = snapped.color
        if (matchColor != null) {
            val matchedGroup = findConnectedColorGroup(snapped, grid, matchColor)
            if (matchedGroup.size >= 3) {
                // Pop them!
                val pointsEarned = matchedGroup.size * 10
                val updatedGrid = grid.map { row ->
                    row.map { cell ->
                        val matched = matchedGroup.any { it.row == cell.row && it.col == cell.col }
                        if (matched) {
                            cell.copy(color = null, powerUpType = null)
                        } else {
                            cell
                        }
                    }
                }

                triggerFloatText(snapped.cx, snapped.cy, "+$pointsEarned", matchColor.composeColor)

                return MatchResults(
                    newGrid = updatedGrid,
                    clearedCount = matchedGroup.size,
                    addedPoints = pointsEarned,
                    clearedCells = matchedGroup
                )
            }
        }

        return MatchResults(grid, 0, 0, emptyList())
    }

    private fun findConnectedColorGroup(
        start: BubbleUiCell,
        grid: List<List<BubbleUiCell>>,
        targetColor: StandardBubbleColor
    ): List<BubbleUiCell> {
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<BubbleUiCell>()
        val matchedGroup = mutableListOf<BubbleUiCell>()

        queue.addLast(start)
        visited.add("${start.row},${start.col}")

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            matchedGroup.add(current)

            val neighbors = getNeighbors(current, grid)
            for (neighbor in neighbors) {
                val key = "${neighbor.row},${neighbor.col}"
                if (!visited.contains(key) && neighbor.color == targetColor) {
                    visited.add(key)
                    queue.addLast(neighbor)
                }
            }
        }

        return matchedGroup
    }

    private fun getNeighbors(cell: BubbleUiCell, grid: List<List<BubbleUiCell>>): List<BubbleUiCell> {
        val r = cell.row
        val c = cell.col
        val neighbors = mutableListOf<BubbleUiCell>()

        // Left/Right
        addCellIfExists(r, c - 1, grid, neighbors)
        addCellIfExists(r, c + 1, grid, neighbors)

        // Alternating Stagger offset calculations
        if (r % 2 == 0) {
            // Even rows connect to c-1 and c in rows above and below
            addCellIfExists(r - 1, c - 1, grid, neighbors)
            addCellIfExists(r - 1, c, grid, neighbors)
            addCellIfExists(r + 1, c - 1, grid, neighbors)
            addCellIfExists(r + 1, c, grid, neighbors)
        } else {
            // Odd rows connect to c and c+1 in rows above and below
            addCellIfExists(r - 1, c, grid, neighbors)
            addCellIfExists(r - 1, c + 1, grid, neighbors)
            addCellIfExists(r + 1, c, grid, neighbors)
            addCellIfExists(r + 1, c + 1, grid, neighbors)
        }

        return neighbors
    }

    private fun addCellIfExists(
        row: Int,
        col: Int,
        grid: List<List<BubbleUiCell>>,
        list: MutableList<BubbleUiCell>
    ) {
        if (row < 0 || row >= grid.size) return
        val rowCells = grid[row]
        if (col < 0 || col >= rowCells.size) return
        list.add(rowCells[col])
    }

    data class DropResults(
        val newGrid: List<List<BubbleUiCell>>,
        val addedPoints: Int,
        val droppedCells: List<BubbleUiCell>
    )

    private fun checkAndDropFloatingBubbles(grid: List<List<BubbleUiCell>>): DropResults {
        // Run BFS starting from ALL bubbles in row 0 that are NOT empty.
        // These are our anchors, connected to the top.
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<BubbleUiCell>()

        // Initialize queue with Row 0 filled cells
        for (col in grid[0].indices) {
            val cell = grid[0][col]
            if (cell.color != null || cell.powerUpType != null) {
                queue.addLast(cell)
                visited.add("0,$col")
            }
        }

        // Traverse entire reachable components
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val neighbors = getNeighbors(current, grid)
            for (neighbor in neighbors) {
                if (neighbor.color != null || neighbor.powerUpType != null) {
                    val key = "${neighbor.row},${neighbor.col}"
                    if (!visited.contains(key)) {
                        visited.add(key)
                        queue.addLast(neighbor)
                    }
                }
            }
        }

        // Identify cells that are filled but never visited
        val floating = mutableListOf<BubbleUiCell>()
        val updatedGrid = grid.map { row ->
            row.map { cell ->
                val hasValue = cell.color != null || cell.powerUpType != null
                val isReachable = visited.contains("${cell.row},${cell.col}")

                if (hasValue && !isReachable) {
                    floating.add(cell)
                    cell.copy(color = null, powerUpType = null) // Clear from grid
                } else {
                    cell
                }
            }
        }

        if (floating.isNotEmpty()) {
            val points = floating.size * 20
            // Spawn falling bubble animations
            _uiState.update { s ->
                val newFalls = s.fallingBubbles + floating.map { f ->
                    AnimatedFallingBubble(
                        x = f.cx,
                        y = f.cy,
                        color = f.color,
                        powerUpType = f.powerUpType,
                        vy = (3..8).random().toFloat(),
                        vx = (-3..3).random().toFloat()
                    )
                }
                val newTexts = s.floatingTexts + FloatingText(
                    x = canvasWidth / 2f,
                    y = canvasHeight / 2f - 100f,
                    text = "CASCADE +$points!",
                    color = Color(0xFF00F5D4),
                    scale = 1.3f
                )
                s.copy(fallingBubbles = newFalls, floatingTexts = newTexts)
            }
            return DropResults(updatedGrid, points, floating)
        }

        return DropResults(grid, 0, emptyList())
    }

    data class CeilingDropResults(
        val newGrid: List<List<BubbleUiCell>>,
        val isGameOver: Boolean
    )

    private fun dropCeiling(grid: List<List<BubbleUiCell>>): CeilingDropResults {
        var isBreached = false

        // Shift All rows down by 1. Keep coordinates matching the cell!
        val newGrid = List(maxRows) { rowIndex ->
            val cols = if (rowIndex % 2 == 0) evenRowCols else oddRowCols
            List(cols) { colIndex ->
                val cx = if (rowIndex % 2 == 0) {
                    (colIndex * 2f + 1f) * bubbleRadius
                } else {
                    (colIndex * 2f + 2f) * bubbleRadius
                }
                val cy = bubbleRadius + rowIndex * (sqrt(3f) * bubbleRadius)

                if (rowIndex == 0) {
                    // Pre-fill row 0 with fully fresh random colors
                    BubbleUiCell(
                        row = rowIndex,
                        col = colIndex,
                        cx = cx,
                        cy = cy,
                        color = StandardBubbleColor.getRandom(),
                        powerUpType = null
                    )
                } else {
                    // Copy value from row above
                    val sourceRowIndex = rowIndex - 1
                    val sourceColIndex = colIndex
                    val sourceCellList = grid[sourceRowIndex]

                    val sourceValColor: StandardBubbleColor?
                    val sourceValPowerType: BubbleType?

                    // Account for alternating columns safely
                    if (sourceColIndex < sourceCellList.size) {
                        sourceValColor = sourceCellList[sourceColIndex].color
                        sourceValPowerType = sourceCellList[sourceColIndex].powerUpType
                    } else {
                        sourceValColor = null
                        sourceValPowerType = null
                    }

                    if (rowIndex >= maxRows - 2 && (sourceValColor != null || sourceValPowerType != null)) {
                        // Breached floor! Game Over trigger
                        isBreached = true
                    }

                    BubbleUiCell(
                        row = rowIndex,
                        col = colIndex,
                        cx = cx,
                        cy = cy,
                        color = sourceValColor,
                        powerUpType = sourceValPowerType
                    )
                }
            }
        }

        // Add visual text indicating ceiling drop
        _uiState.update { s ->
            val newTexts = s.floatingTexts + FloatingText(
                x = canvasWidth / 2f,
                y = bubbleRadius * 3f,
                text = "CEILING DROP!",
                color = Color.Red,
                scale = 1.2f
            )
            s.copy(floatingTexts = newTexts)
        }

        return CeilingDropResults(newGrid, isBreached)
    }

    private fun triggerGameOver(finalScore: Int) {
        stopGameLoop()
        _uiState.update { it.copy(gameState = "GAME_OVER") }

        // Save high score to Room database
        viewModelScope.launch {
            val player = _uiState.value.playerName
            val currentL = _uiState.value.currentLevel
            scoreRepository.insertScore(
                ScoreEntity(
                    playerName = player,
                    score = finalScore,
                    level = currentL
                )
            )
        }
    }

    private fun triggerLevelClear(finalScore: Int, oldLevel: Int) {
        val nextL = oldLevel + 1
        val levelBonus = oldLevel * 500
        val newScore = finalScore + levelBonus

        _uiState.update { s ->
            val newTexts = s.floatingTexts + FloatingText(
                x = canvasWidth / 2f,
                y = canvasHeight / 2f,
                text = "STAGE CLEAR! +$levelBonus",
                color = Color(0xFFFEE440),
                scale = 1.5f
            )

            // Spawn next level grid (and increase power-ups inventory as reward!)
            val nextGrid = generateRandomGrid(canvasWidth)
            val inventory = s.powerUps.copy(
                bombCount = s.powerUps.bombCount + 1,
                fireballCount = s.powerUps.fireballCount + 1,
                rainbowCount = s.powerUps.rainbowCount + 1
            )

            s.copy(
                currentScore = newScore,
                currentLevel = nextL,
                grid = nextGrid,
                comboMultiplier = 0,
                missCount = 0,
                floatingTexts = newTexts,
                powerUps = inventory,
                currentProjectile = generateRandomProjectile(s.shooterCenter)
            )
        }
        recalculateAimLine()
    }

    private fun triggerFloatText(x: Float, y: Float, text: String, color: Color) {
        _uiState.update { s ->
            s.copy(
                floatingTexts = s.floatingTexts + FloatingText(x = x, y = y, text = text, color = color)
            )
        }
    }

    private fun triggerComboFloatText(x: Float, y: Float, combo: Int, bonus: Int) {
        _uiState.update { s ->
            s.copy(
                floatingTexts = s.floatingTexts + FloatingText(
                    x = x,
                    y = y - 50f,
                    text = "$combo COMBO! +$bonus",
                    color = Color(0xFFFF2A6D),
                    scale = 1.2f
                )
            )
        }
    }

    private fun spawnParticles(popped: List<BubbleUiCell>, dropped: List<BubbleUiCell>) {
        val state = _uiState.value
        val allPopped = popped + dropped
        val newParticles = mutableListOf<VisualParticle>()

        for (cell in allPopped) {
            val baseColor = cell.color?.composeColor ?: cell.powerUpType?.getColor() ?: Color.Cyan
            // Each cell spawns 8 burst particles
            for (i in 0 until 9) {
                val angle = (0..359).random() * (PI.toFloat() / 180f)
                val speed = (2..6).random().toFloat()
                newParticles.add(
                    VisualParticle(
                        x = cell.cx,
                        y = cell.cy,
                        vx = speed * cos(angle),
                        vy = speed * sin(angle),
                        color = baseColor,
                        size = (3..7).random().toFloat()
                    )
                )
            }
        }

        // Concatenate to state particles
        _uiState.update { s ->
            s.copy(particles = s.particles + newParticles)
        }
    }

    private fun tickFallingBubbles(falls: List<AnimatedFallingBubble>): List<AnimatedFallingBubble> {
        val activeFalls = mutableListOf<AnimatedFallingBubble>()
        val gravity = 0.5f

        for (b in falls) {
            b.y += b.vy
            b.vy += gravity
            b.alpha = max(0f, b.alpha - 0.02f)

            if (b.y < canvasHeight + bubbleRadius * 2 && b.alpha > 0) {
                activeFalls.add(b)
            }
        }
        return activeFalls
    }

    private fun tickFloatingTexts(texts: List<FloatingText>): List<FloatingText> {
        val activeTexts = mutableListOf<FloatingText>()
        for (t in texts) {
            t.py -= 2f
            t.alpha = max(0f, t.alpha - 0.015f)
            if (t.alpha > 0) {
                activeTexts.add(t)
            }
        }
        return activeTexts
    }

    private fun tickParticles(parts: List<VisualParticle>): List<VisualParticle> {
        val activeParts = mutableListOf<VisualParticle>()
        for (p in parts) {
            p.x += p.vx
            p.y += p.vy
            p.life++
            p.alpha = max(0f, 1f - p.life / p.maxLife)
            if (p.life < p.maxLife && p.alpha > 0) {
                activeParts.add(p)
            }
        }
        return activeParts
    }
}

// Representing visual bubbles drawn inside Compose canvas
data class BubbleUiCell(
    val row: Int,
    val col: Int,
    val cx: Float = 0f,
    val cy: Float = 0f,
    val color: StandardBubbleColor? = null,
    val powerUpType: BubbleType? = null
)

// Main State Model
data class GameUiState(
    val playerName: String = "Player 1",
    val gameState: String = "MENU",
    val currentScore: Int = 0,
    val highScore: Int = 0,
    val currentLevel: Int = 1,
    val comboMultiplier: Int = 0,
    val missCount: Int = 0,
    val grid: List<List<BubbleUiCell>> = emptyList(),
    val shooterCenter: Offset = Offset(0f, 0f),
    val currentProjectile: ProjectileBubble = ProjectileBubble(0f, 0f, 0f, 0f, StandardBubbleColor.PINK),
    val nextProjectileColor: StandardBubbleColor = StandardBubbleColor.CYAN,
    val nextProjectilePowerUp: BubbleType? = null,
    val equippedPowerUp: BubbleType? = null,
    val powerUps: GamePowerUpInventory = GamePowerUpInventory(),
    val aimAngle: Float = -90f,
    val aimLinePoints: List<Pair<Float, Float>> = emptyList(),
    val fallingBubbles: List<AnimatedFallingBubble> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val particles: List<VisualParticle> = emptyList(),
    val topScoresList: List<ScoreEntity> = emptyList()
)
