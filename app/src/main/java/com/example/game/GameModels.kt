package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PieceBlue
import com.example.ui.theme.PieceBomb
import com.example.ui.theme.PieceCyan
import com.example.ui.theme.PieceGarbage
import com.example.ui.theme.PieceGarbageHard
import com.example.ui.theme.PieceGold
import com.example.ui.theme.PieceGreen
import com.example.ui.theme.PieceOrange
import com.example.ui.theme.PiecePurple
import com.example.ui.theme.PieceRed
import com.example.ui.theme.PieceYellow

/**
 * Coordenada entera dentro de la cuadrícula del tablero o de una pieza.
 */
data class GridPoint(val col: Int, val row: Int)

/**
 * Tipos de piezas disponibles: las 7 clásicas, la Barra Gigante dorada (6 bloques) y la Bomba.
 */
enum class PieceType(val color: Color, val isSpecial: Boolean = false) {
    I(PieceCyan),
    O(PieceYellow),
    T(PiecePurple),
    S(PieceGreen),
    Z(PieceRed),
    J(PieceBlue),
    L(PieceOrange),
    GIANT_BAR(PieceGold, isSpecial = true),
    BOMB(PieceBomb, isSpecial = true)
}

/**
 * Celda ocupada en el tablero.
 * [colorKey] permite comprobar fácilmente si una línea completa tiene un solo color.
 */
data class BoardCell(
    val color: Color,
    val colorKey: String,
    val isBomb: Boolean = false,
    val isGold: Boolean = false,
    val isGarbage: Boolean = false,
    val isHardGarbage: Boolean = false
) {
    companion object {
        fun fromPiece(type: PieceType): BoardCell = BoardCell(
            color = type.color,
            colorKey = type.name,
            isBomb = type == PieceType.BOMB,
            isGold = type == PieceType.GIANT_BAR,
            isGarbage = false,
            isHardGarbage = false
        )

        fun garbage(hardVisibility: Boolean): BoardCell = BoardCell(
            color = if (hardVisibility) PieceGarbageHard else PieceGarbage,
            colorKey = "GARBAGE",
            isBomb = false,
            isGold = false,
            isGarbage = true,
            isHardGarbage = hardVisibility
        )
    }
}

/**
 * Pieza activa cayendo en el tablero.
 * [cells] son coordenadas relativas a ([originCol], [originRow]).
 */
data class ActivePiece(
    val type: PieceType,
    val originCol: Int,
    val originRow: Int,
    val cells: List<GridPoint>,
    val rotationIndex: Int = 0
) {
    fun absoluteCells(): List<GridPoint> = cells.map {
        GridPoint(originCol + it.col, originRow + it.row)
    }
}

/**
 * Partícula animada usada en explosiones de bomba y destrucción de líneas.
 */
data class EffectParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val radius: Float,
    val life: Float,
    val maxLife: Float
)

/**
 * Onda expansiva visual de una explosión de bomba.
 */
data class ExplosionRing(
    val centerCol: Float,
    val centerRow: Float,
    val progress: Float
)

/**
 * Tipo visual de aviso temporal sobre el tablero.
 */
enum class BannerStyle {
    LEVEL,
    COLOR_BONUS,
    SIX_LINES,
    EXPLOSION,
    BOMB_READY
}

/**
 * Mensaje temporal animado que se muestra sobre el tablero.
 */
data class FloatingBanner(
    val id: Long,
    val text: String,
    val style: BannerStyle
)

/**
 * Estados principales de la pantalla de juego.
 */
enum class GamePhase {
    START,
    PLAYING,
    PAUSED,
    GAME_OVER,
    VICTORY
}

/**
 * Estado inmutable completo consumido por la interfaz Compose.
 */
data class GameUiState(
    val phase: GamePhase = GamePhase.START,
    val board: List<List<BoardCell?>> = List(GameEngine.ROWS) { List(GameEngine.COLS) { null } },
    val hardGarbageRows: Set<Int> = emptySet(),
    val activePiece: ActivePiece? = null,
    val ghostCells: List<GridPoint> = emptyList(),
    val nextQueue: List<PieceType> = emptyList(),
    val clearingRows: Set<Int> = emptySet(),
    val clearingProgress: Float = 0f,
    val particles: List<EffectParticle> = emptyList(),
    val explosionRings: List<ExplosionRing> = emptyList(),
    val screenShake: Float = 0f,
    val score: Int = 0,
    val highScore: Int = 0,
    val isNewRecord: Boolean = false,
    val level: Int = 1,
    val lines: Int = 0,
    val isMuted: Boolean = false,
    val levelBanner: FloatingBanner? = null,
    val bonusBanner: FloatingBanner? = null,
    val sixLinesBanner: FloatingBanner? = null,
    val bombPendingNotice: Boolean = false
) {
    /**
     * Cantidad de piezas visibles en la vista previa según el nivel actual:
     * - Niveles 1 a 7: 2 piezas siguientes.
     * - Niveles 8 a 15: 1 pieza siguiente.
     * - Niveles 16 a 20: oculta (0 piezas).
     */
    val visiblePreviewCount: Int
        get() = when {
            level >= 16 -> 0
            level >= 8 -> 1
            else -> 2
        }
}
