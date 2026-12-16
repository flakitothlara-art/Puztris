package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ArcadeSoundEngine
import com.example.data.ScoreRepository
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonGoldDeep
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ViewModel principal del juego Bloques 6.
 * Gestiona el bucle de caída, colisiones, animaciones de líneas y explosiones,
 * progresión de 20 niveles, filas de basura, audio sintetizado y récord persistente.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ScoreRepository(application.applicationContext)
    private val soundEngine = ArcadeSoundEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var dropJob: Job? = null
    private var effectsJob: Job? = null
    private var resolvingLines = false
    private var piecesPlacedSinceGarbage = 0
    private var bannerIdCounter = 0L

    init {
        // Cargar récord y preferencia de silencio al iniciar
        viewModelScope.launch {
            repository.highScoreFlow.collect { savedRecord ->
                _uiState.update { it.copy(highScore = maxOf(it.highScore, savedRecord)) }
            }
        }
        viewModelScope.launch {
            repository.isMutedFlow.collect { muted ->
                soundEngine.isMuted = muted
                _uiState.update { it.copy(isMuted = muted) }
            }
        }
    }

    /**
     * Inicia una nueva partida desde el nivel 1.
     */
    fun startNewGame() {
        dropJob?.cancel()
        effectsJob?.cancel()
        resolvingLines = false
        piecesPlacedSinceGarbage = 0

        val initialQueue = MutableList(4) { GameEngine.nextRandomPiece(level = 1) }
        val firstType = initialQueue.removeAt(0)
        initialQueue.add(GameEngine.nextRandomPiece(level = 1))

        val board = GameEngine.emptyBoard()
        val active = GameEngine.spawnPiece(firstType)
        val ghost = GameEngine.computeGhostPiece(board, active).absoluteCells()

        _uiState.update { current ->
            GameUiState(
                phase = GamePhase.PLAYING,
                board = board,
                hardGarbageRows = emptySet(),
                activePiece = active,
                ghostCells = ghost,
                nextQueue = initialQueue,
                score = 0,
                highScore = current.highScore,
                isNewRecord = false,
                level = 1,
                lines = 0,
                isMuted = current.isMuted
            )
        }

        showLevelBanner(1)
        startDropLoop()
        startEffectsLoop()
    }

    /**
     * Vuelve a la pantalla de inicio deteniendo la partida en curso.
     */
    fun returnToStart() {
        dropJob?.cancel()
        effectsJob?.cancel()
        resolvingLines = false
        _uiState.update { it.copy(phase = GamePhase.START, activePiece = null, ghostCells = emptyList()) }
    }

    /**
     * Alterna entre pausa y juego activo (tecla P o botón de pausa).
     */
    fun togglePause() {
        val phase = _uiState.value.phase
        if (phase == GamePhase.PLAYING) {
            dropJob?.cancel()
            _uiState.update { it.copy(phase = GamePhase.PAUSED) }
        } else if (phase == GamePhase.PAUSED) {
            _uiState.update { it.copy(phase = GamePhase.PLAYING) }
            startDropLoop()
            startEffectsLoop()
        }
    }

    /**
     * Silencia o activa los efectos de sonido.
     */
    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        soundEngine.isMuted = nextMuted
        _uiState.update { it.copy(isMuted = nextMuted) }
        viewModelScope.launch {
            repository.setMuted(nextMuted)
        }
    }

    fun moveLeft() {
        moveHorizontal(-1)
    }

    fun moveRight() {
        moveHorizontal(1)
    }

    private fun moveHorizontal(deltaCol: Int) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || resolvingLines) return
        val piece = state.activePiece ?: return
        val moved = GameEngine.tryMove(state.board, piece, deltaCol, 0) ?: return
        val ghost = GameEngine.computeGhostPiece(state.board, moved).absoluteCells()
        soundEngine.playMove()
        _uiState.update { it.copy(activePiece = moved, ghostCells = ghost) }
    }

    /**
     * Rota la pieza activa en sentido horario con ajuste simple contra paredes.
     */
    fun rotate() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || resolvingLines) return
        val piece = state.activePiece ?: return
        val rotated = GameEngine.tryRotate(state.board, piece) ?: return
        val ghost = GameEngine.computeGhostPiece(state.board, rotated).absoluteCells()
        soundEngine.playRotate()
        _uiState.update { it.copy(activePiece = rotated, ghostCells = ghost) }
    }

    /**
     * Baja la pieza una fila manualmente (flecha abajo) otorgando +1 punto por fila.
     */
    fun softDrop() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || resolvingLines) return
        val piece = state.activePiece ?: return
        val moved = GameEngine.tryMove(state.board, piece, 0, 1)
        if (moved != null) {
            val newScore = state.score + 1
            updateScoreState(newScore) { current ->
                current.copy(activePiece = moved)
            }
        } else {
            lockActivePieceAndAdvance()
        }
    }

    /**
     * Caída instantánea hasta el fondo (barra espaciadora o botón táctil).
     */
    fun hardDrop() {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || resolvingLines) return
        val piece = state.activePiece ?: return
        val ghost = GameEngine.computeGhostPiece(state.board, piece)
        val distance = (ghost.originRow - piece.originRow).coerceAtLeast(0)
        val bonusScore = distance * 2
        val updatedScore = state.score + bonusScore

        updateScoreState(updatedScore) { current ->
            current.copy(activePiece = ghost, ghostCells = ghost.absoluteCells())
        }
        lockActivePieceAndAdvance()
    }

    /**
     * Bucle principal de gravedad cuya velocidad depende del nivel (1000 ms -> 80 ms).
     */
    private fun startDropLoop() {
        dropJob?.cancel()
        dropJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                if (state.phase != GamePhase.PLAYING) break
                val waitMs = GameEngine.dropIntervalMs(state.level)
                delay(waitMs)
                if (_uiState.value.phase != GamePhase.PLAYING) break
                if (!resolvingLines) {
                    stepGravity()
                }
            }
        }
    }

    /**
     * Bucle a ~60 FPS para actualizar partículas de explosión, ondas y sacudida de pantalla.
     */
    private fun startEffectsLoop() {
        effectsJob?.cancel()
        effectsJob = viewModelScope.launch {
            while (isActive) {
                delay(16L)
                val state = _uiState.value
                if (state.particles.isEmpty() && state.explosionRings.isEmpty() && state.screenShake <= 0.01f) {
                    continue
                }
                val dt = 0.016f
                val updatedParticles = state.particles.mapNotNull { p ->
                    val nextLife = p.life - dt
                    if (nextLife <= 0f) {
                        null
                    } else {
                        p.copy(
                            x = p.x + p.vx * dt,
                            y = p.y + p.vy * dt,
                            vy = p.vy + 14f * dt, // gravedad suave de partículas
                            life = nextLife
                        )
                    }
                }
                val updatedRings = state.explosionRings.mapNotNull { ring ->
                    val next = ring.progress + dt * 2.4f
                    if (next >= 1f) null else ring.copy(progress = next)
                }
                val nextShake = (state.screenShake - dt * 2.8f).coerceAtLeast(0f)
                _uiState.update {
                    it.copy(
                        particles = updatedParticles,
                        explosionRings = updatedRings,
                        screenShake = nextShake
                    )
                }
            }
        }
    }

    private fun stepGravity() {
        val state = _uiState.value
        val piece = state.activePiece ?: return
        val moved = GameEngine.tryMove(state.board, piece, 0, 1)
        if (moved != null) {
            _uiState.update { it.copy(activePiece = moved) }
        } else {
            lockActivePieceAndAdvance()
        }
    }

    /**
     * Fija la pieza actual, otorga puntos por colocación, detecta líneas completas,
     * ejecuta animaciones, explosiones de bomba, subida de nivel y filas de basura.
     */
    private fun lockActivePieceAndAdvance() {
        val state = _uiState.value
        val piece = state.activePiece ?: return
        val lockedBoard = GameEngine.lockPiece(state.board, piece)
        // +10 puntos pequeños por cada pieza colocada
        val scoreAfterLock = state.score + 10
        soundEngine.playLand()

        val fullRows = GameEngine.findFullRows(lockedBoard)
        if (fullRows.isNotEmpty()) {
            resolvingLines = true
            updateScoreState(scoreAfterLock) { current ->
                current.copy(
                    board = lockedBoard,
                    activePiece = null,
                    ghostCells = emptyList(),
                    clearingRows = fullRows,
                    clearingProgress = 0f
                )
            }
            viewModelScope.launch {
                // Animación breve de destello al desaparecer las líneas completadas
                val steps = 10
                for (i in 1..steps) {
                    delay(20L)
                    _uiState.update { it.copy(clearingProgress = i.toFloat() / steps) }
                }
                finishLineResolution(lockedBoard, state.hardGarbageRows, fullRows)
            }
        } else {
            updateScoreState(scoreAfterLock) { current ->
                current.copy(board = lockedBoard, activePiece = null, ghostCells = emptyList())
            }
            handleGarbageAndSpawn(
                board = lockedBoard,
                hardGarbageRows = state.hardGarbageRows,
                level = state.level,
                queueOverride = null
            )
        }
    }

    private fun finishLineResolution(
        lockedBoard: List<List<BoardCell?>>,
        hardGarbageRows: Set<Int>,
        fullRows: Set<Int>
    ) {
        val currentState = _uiState.value
        val result = GameEngine.resolveClearedLines(
            board = lockedBoard,
            hardGarbageRows = hardGarbageRows,
            fullRows = fullRows,
            level = currentState.level
        )

        val newLines = currentState.lines + result.linesCleared
        val totalAwarded = result.baseLinePoints + result.bombPoints
        val newScore = currentState.score + totalAwarded

        // Partículas de destello en las filas eliminadas
        val lineParticles = spawnLineParticles(lockedBoard, fullRows)
        val bombParticles = if (result.bombCenters.isNotEmpty()) {
            spawnExplosionParticles(result.bombCenters)
        } else {
            emptyList()
        }
        val rings = result.bombCenters.map { ExplosionRing(it.col + 0.5f, it.row + 0.5f, 0f) }

        if (result.bombCenters.isNotEmpty()) {
            soundEngine.playExplosion()
            showBonusBanner(
                text = "¡EXPLOSIÓN! +${result.bombPoints}",
                style = BannerStyle.EXPLOSION,
                durationMs = 1700L
            )
        } else {
            soundEngine.playLineClear(result.linesCleared, result.singleColorLines > 0)
        }

        if (result.singleColorLines > 0) {
            showBonusBanner(
                text = "¡Línea de un solo color! x2",
                style = BannerStyle.COLOR_BONUS,
                durationMs = 1900L
            )
        }

        // Si se completaron 6 líneas a la vez: frase grande + siguiente pieza será BOMBA
        val updatedQueue = currentState.nextQueue.toMutableList()
        if (result.triggerSixLineBonus) {
            val phrase = GameEngine.SIX_LINES_PHRASES.random()
            showSixLinesBanner(phrase)
            updatedQueue.add(0, PieceType.BOMB)
        }

        // Comprobar victoria al completar el nivel 20 (100 líneas)
        if (newLines >= GameEngine.VICTORY_LINES) {
            resolvingLines = false
            dropJob?.cancel()
            soundEngine.playVictory()
            updateScoreState(newScore) { current ->
                current.copy(
                    phase = GamePhase.VICTORY,
                    board = result.board,
                    hardGarbageRows = result.hardGarbageRows,
                    clearingRows = emptySet(),
                    clearingProgress = 0f,
                    lines = newLines,
                    level = GameEngine.MAX_LEVEL,
                    particles = current.particles + lineParticles + bombParticles,
                    explosionRings = current.explosionRings + rings,
                    screenShake = if (result.bombCenters.isNotEmpty()) 1f else current.screenShake,
                    nextQueue = updatedQueue
                )
            }
            return
        }

        val newLevel = GameEngine.levelForLines(newLines)
        val leveledUp = newLevel > currentState.level

        updateScoreState(newScore) { current ->
            current.copy(
                board = result.board,
                hardGarbageRows = result.hardGarbageRows,
                clearingRows = emptySet(),
                clearingProgress = 0f,
                lines = newLines,
                level = newLevel,
                particles = current.particles + lineParticles + bombParticles,
                explosionRings = current.explosionRings + rings,
                screenShake = if (result.bombCenters.isNotEmpty()) 1f else current.screenShake,
                nextQueue = updatedQueue,
                bombPendingNotice = result.triggerSixLineBonus
            )
        }

        if (leveledUp) {
            soundEngine.playLevelUp()
            showLevelBanner(newLevel)
            // Reiniciar el bucle de caída para aplicar de inmediato la nueva velocidad
            startDropLoop()
        }

        resolvingLines = false
        handleGarbageAndSpawn(
            board = result.board,
            hardGarbageRows = result.hardGarbageRows,
            level = newLevel,
            queueOverride = updatedQueue
        )
    }

    /**
     * Evalúa si toca empujar una fila de basura desde abajo (nivel 3+) y luego genera la siguiente pieza.
     */
    private fun handleGarbageAndSpawn(
        board: List<List<BoardCell?>>,
        hardGarbageRows: Set<Int>,
        level: Int,
        queueOverride: List<PieceType>?
    ) {
        var workingBoard = board
        var workingHardRows = hardGarbageRows

        piecesPlacedSinceGarbage++
        val interval = GameEngine.garbageEveryNPieces(level)
        if (interval != null && piecesPlacedSinceGarbage >= interval) {
            piecesPlacedSinceGarbage = 0
            val (pushedBoard, pushedHardRows, overflowed) = GameEngine.pushGarbageRow(
                board = workingBoard,
                hardGarbageRows = workingHardRows,
                level = level
            )
            workingBoard = pushedBoard
            workingHardRows = pushedHardRows
            if (overflowed) {
                triggerGameOver(workingBoard, workingHardRows)
                return
            }
        }

        val queue = (queueOverride ?: _uiState.value.nextQueue).toMutableList()
        while (queue.size < 4) {
            queue.add(GameEngine.nextRandomPiece(level))
        }
        val nextType = queue.removeAt(0)
        while (queue.size < 4) {
            queue.add(GameEngine.nextRandomPiece(level))
        }

        val spawned = GameEngine.spawnPiece(nextType)
        if (!GameEngine.isValidPosition(workingBoard, spawned)) {
            triggerGameOver(workingBoard, workingHardRows)
            return
        }

        val ghost = GameEngine.computeGhostPiece(workingBoard, spawned).absoluteCells()
        _uiState.update {
            it.copy(
                board = workingBoard,
                hardGarbageRows = workingHardRows,
                activePiece = spawned,
                ghostCells = ghost,
                nextQueue = queue,
                bombPendingNotice = nextType == PieceType.BOMB
            )
        }
    }

    private fun triggerGameOver(
        finalBoard: List<List<BoardCell?>>,
        finalHardRows: Set<Int>
    ) {
        dropJob?.cancel()
        resolvingLines = false
        soundEngine.playGameOver()
        val score = _uiState.value.score
        viewModelScope.launch {
            repository.saveHighScoreIfGreater(score)
        }
        _uiState.update { current ->
            current.copy(
                phase = GamePhase.GAME_OVER,
                board = finalBoard,
                hardGarbageRows = finalHardRows,
                activePiece = null,
                ghostCells = emptyList(),
                highScore = maxOf(current.highScore, score)
            )
        }
    }

    private fun updateScoreState(
        newScore: Int,
        transform: (GameUiState) -> GameUiState
    ) {
        var beatRecord = false
        _uiState.update { current ->
            val updatedHigh = if (newScore > current.highScore) {
                beatRecord = true
                newScore
            } else {
                current.highScore
            }
            transform(current).copy(
                score = newScore,
                highScore = updatedHigh,
                isNewRecord = current.isNewRecord || beatRecord
            )
        }
        if (beatRecord) {
            viewModelScope.launch {
                repository.saveHighScoreIfGreater(newScore)
            }
        }
    }

    private fun showLevelBanner(level: Int) {
        val id = ++bannerIdCounter
        val banner = FloatingBanner(id, "Nivel $level", BannerStyle.LEVEL)
        _uiState.update { it.copy(levelBanner = banner) }
        viewModelScope.launch {
            delay(1500L)
            _uiState.update { if (it.levelBanner?.id == id) it.copy(levelBanner = null) else it }
        }
    }

    private fun showBonusBanner(text: String, style: BannerStyle, durationMs: Long) {
        val id = ++bannerIdCounter
        val banner = FloatingBanner(id, text, style)
        _uiState.update { it.copy(bonusBanner = banner) }
        viewModelScope.launch {
            delay(durationMs)
            _uiState.update { if (it.bonusBanner?.id == id) it.copy(bonusBanner = null) else it }
        }
    }

    private fun showSixLinesBanner(phrase: String) {
        val id = ++bannerIdCounter
        val banner = FloatingBanner(id, phrase, BannerStyle.SIX_LINES)
        _uiState.update { it.copy(sixLinesBanner = banner) }
        viewModelScope.launch {
            delay(2400L)
            _uiState.update { if (it.sixLinesBanner?.id == id) it.copy(sixLinesBanner = null) else it }
        }
    }

    private fun spawnLineParticles(
        board: List<List<BoardCell?>>,
        rows: Set<Int>
    ): List<EffectParticle> {
        val list = mutableListOf<EffectParticle>()
        for (r in rows) {
            for (c in 0 until GameEngine.COLS) {
                val color = board[r][c]?.color ?: Color.White
                repeat(2) {
                    val angle = Random.nextFloat() * (2f * Math.PI.toFloat())
                    val speed = 1.8f + Random.nextFloat() * 4.5f
                    list.add(
                        EffectParticle(
                            x = c + 0.5f,
                            y = r + 0.5f,
                            vx = cos(angle) * speed,
                            vy = sin(angle) * speed - 2f,
                            color = color,
                            radius = 0.14f + Random.nextFloat() * 0.12f,
                            life = 0.45f,
                            maxLife = 0.45f
                        )
                    )
                }
            }
        }
        return list
    }

    private fun spawnExplosionParticles(centers: List<GridPoint>): List<EffectParticle> {
        val palette = listOf(Color.White, NeonGold, NeonGoldDeep, NeonCoral, Color(0xFFFF6D00))
        val list = mutableListOf<EffectParticle>()
        for (center in centers) {
            repeat(42) {
                val angle = Random.nextFloat() * (2f * Math.PI.toFloat())
                val speed = 2.5f + Random.nextFloat() * 11f
                val maxLife = 0.55f + Random.nextFloat() * 0.40f
                list.add(
                    EffectParticle(
                        x = center.col + 0.5f,
                        y = center.row + 0.5f,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed - 2.5f,
                        color = palette[Random.nextInt(palette.size)],
                        radius = 0.16f + Random.nextFloat() * 0.22f,
                        life = maxLife,
                        maxLife = maxLife
                    )
                )
            }
        }
        return list
    }

    override fun onCleared() {
        super.onCleared()
        dropJob?.cancel()
        effectsJob?.cancel()
        soundEngine.release()
    }
}
