package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.BoardCell
import com.example.game.GameEngine
import com.example.game.GameUiState
import com.example.game.PieceType
import com.example.ui.theme.BoardBg
import com.example.ui.theme.BoardGridLine
import com.example.ui.theme.GarbageHardGapHint
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonGoldDeep
import com.example.ui.theme.ObsidianBorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tablero principal de 10 columnas × 20 filas dibujado en Jetpack Compose Canvas.
 * Incluye bloques con brillo y bordes suaves, sombra guía, mecha animada de bomba,
 * animaciones al completar líneas, ondas explosivas y partículas.
 */
@Composable
fun GameBoardCanvas(
    uiState: GameUiState,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "board_anim")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spark_phase"
    )

    val shakeX = if (uiState.screenShake > 0.01f) {
        (sin(animPhase * 40f * PI) * uiState.screenShake * 14f).roundToInt()
    } else 0
    val shakeY = if (uiState.screenShake > 0.01f) {
        (cos(animPhase * 34f * PI) * uiState.screenShake * 10f).roundToInt()
    } else 0

    val borderColor = if (uiState.activePiece?.type == PieceType.GIANT_BAR) {
        NeonGold.copy(alpha = 0.85f)
    } else if (uiState.activePiece?.type == PieceType.BOMB) {
        Color(0xFFFF6D00).copy(alpha = 0.9f)
    } else {
        ObsidianBorder
    }

    Box(
        modifier = modifier
            .offset { IntOffset(shakeX, shakeY) }
            .aspectRatio(GameEngine.COLS.toFloat() / GameEngine.ROWS.toFloat())
            .clip(RoundedCornerShape(14.dp))
            .background(BoardBg)
            .border(width = 2.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .testTag("game_board_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellSize = minOf(size.width / GameEngine.COLS, size.height / GameEngine.ROWS)
            val boardWidth = cellSize * GameEngine.COLS
            val boardHeight = cellSize * GameEngine.ROWS
            val offsetX = (size.width - boardWidth) / 2f
            val offsetY = (size.height - boardHeight) / 2f

            // Fondo sutil degradado del tablero
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0F1F), Color(0xFF050811))
                ),
                topLeft = Offset(offsetX, offsetY),
                size = Size(boardWidth, boardHeight)
            )

            // Líneas de la cuadrícula 10×20
            for (c in 1 until GameEngine.COLS) {
                val x = offsetX + c * cellSize
                drawLine(
                    color = BoardGridLine,
                    start = Offset(x, offsetY),
                    end = Offset(x, offsetY + boardHeight),
                    strokeWidth = 1f
                )
            }
            for (r in 1 until GameEngine.ROWS) {
                val y = offsetY + r * cellSize
                drawLine(
                    color = BoardGridLine,
                    start = Offset(offsetX, y),
                    end = Offset(offsetX + boardWidth, y),
                    strokeWidth = 1f
                )
            }

            // En nivel 12+, sombrear sutilmente el hueco de las filas de basura para aumentar el reto visual
            for (r in uiState.hardGarbageRows) {
                if (r in 0 until GameEngine.ROWS) {
                    for (c in 0 until GameEngine.COLS) {
                        if (uiState.board[r][c] == null) {
                            val left = offsetX + c * cellSize
                            val top = offsetY + r * cellSize
                            drawRoundRect(
                                color = GarbageHardGapHint,
                                topLeft = Offset(left + 2f, top + 2f),
                                size = Size(cellSize - 4f, cellSize - 4f),
                                cornerRadius = CornerRadius(cellSize * 0.14f)
                            )
                        }
                    }
                }
            }

            // Bloques fijados en el tablero
            for (r in 0 until GameEngine.ROWS) {
                val isClearing = r in uiState.clearingRows
                for (c in 0 until GameEngine.COLS) {
                    val cell = uiState.board[r][c] ?: continue
                    val left = offsetX + c * cellSize
                    val top = offsetY + r * cellSize
                    if (isClearing) {
                        drawClearingBlock(
                            left = left,
                            top = top,
                            cellSize = cellSize,
                            baseColor = cell.color,
                            progress = uiState.clearingProgress
                        )
                    } else {
                        drawStyledBlock(
                            left = left,
                            top = top,
                            cellSize = cellSize,
                            cell = cell,
                            animPhase = animPhase
                        )
                    }
                }
            }

            // Pieza fantasma (sombra guía donde caerá la pieza)
            val active = uiState.activePiece
            if (active != null && uiState.clearingRows.isEmpty()) {
                val ghostColor = if (active.type == PieceType.BOMB) Color(0xFFFF7043) else active.type.color
                for (pt in uiState.ghostCells) {
                    if (pt.row in 0 until GameEngine.ROWS && pt.col in 0 until GameEngine.COLS) {
                        val left = offsetX + pt.col * cellSize
                        val top = offsetY + pt.row * cellSize
                        val pad = cellSize * 0.09f
                        drawRoundRect(
                            color = ghostColor.copy(alpha = 0.14f),
                            topLeft = Offset(left + pad, top + pad),
                            size = Size(cellSize - pad * 2, cellSize - pad * 2),
                            cornerRadius = CornerRadius(cellSize * 0.18f)
                        )
                        drawRoundRect(
                            color = ghostColor.copy(alpha = 0.55f),
                            topLeft = Offset(left + pad, top + pad),
                            size = Size(cellSize - pad * 2, cellSize - pad * 2),
                            cornerRadius = CornerRadius(cellSize * 0.18f),
                            style = Stroke(width = 1.6f)
                        )
                    }
                }

                // Pieza activa cayendo
                val activeCell = BoardCell.fromPiece(active.type)
                for (pt in active.absoluteCells()) {
                    if (pt.row in 0 until GameEngine.ROWS && pt.col in 0 until GameEngine.COLS) {
                        drawStyledBlock(
                            left = offsetX + pt.col * cellSize,
                            top = offsetY + pt.row * cellSize,
                            cellSize = cellSize,
                            cell = activeCell,
                            animPhase = animPhase
                        )
                    }
                }
            }

            // Ondas expansivas de explosión de bomba (área 5×5)
            for (ring in uiState.explosionRings) {
                val cx = offsetX + ring.centerCol * cellSize
                val cy = offsetY + ring.centerRow * cellSize
                val maxRadius = cellSize * 3.4f
                val currentRadius = cellSize * 0.4f + maxRadius * ring.progress
                val alpha = (1f - ring.progress).coerceIn(0f, 1f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = alpha * 0.75f),
                            NeonGold.copy(alpha = alpha * 0.55f),
                            Color(0xFFFF3D00).copy(alpha = alpha * 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = currentRadius.coerceAtLeast(1f)
                    ),
                    radius = currentRadius,
                    center = Offset(cx, cy)
                )

                drawCircle(
                    color = NeonGold.copy(alpha = alpha * 0.9f),
                    radius = currentRadius * 0.92f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (1f - ring.progress) * 6f + 1.5f)
                )
            }

            // Partículas luminosas (explosiones y líneas completadas)
            for (p in uiState.particles) {
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val px = offsetX + p.x * cellSize
                val py = offsetY + p.y * cellSize
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = (p.radius * cellSize * (0.5f + 0.5f * alpha)).coerceAtLeast(1.5f),
                    center = Offset(px, py)
                )
            }
        }
    }
}

/**
 * Dibuja un bloque con estilo moderno: bordes redondeados, brillo superior,
 * bisel interior, destello dorado para la Barra Gigante o mecha animada para la Bomba.
 */
internal fun DrawScope.drawStyledBlock(
    left: Float,
    top: Float,
    cellSize: Float,
    cell: BoardCell,
    animPhase: Float
) {
    val pad = cellSize * 0.06f
    val blockSize = cellSize - pad * 2f
    val corner = CornerRadius(cellSize * 0.20f)
    val tl = Offset(left + pad, top + pad)

    if (cell.isBomb) {
        drawBombBlock(left, top, cellSize, animPhase)
        return
    }

    // Resplandor sutil exterior para piezas vivas (más intenso en la Barra Gigante dorada)
    if (!cell.isGarbage) {
        drawRoundRect(
            color = cell.color.copy(alpha = if (cell.isGold) 0.34f else 0.16f),
            topLeft = Offset(left, top),
            size = Size(cellSize, cellSize),
            cornerRadius = CornerRadius(cellSize * 0.24f)
        )
    }

    // Cuerpo degradado del bloque
    val topColor = cell.color.lighten(if (cell.isGold) 0.32f else 0.22f)
    val bottomColor = cell.color.darken(if (cell.isGarbage) 0.28f else 0.24f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(topColor, cell.color, bottomColor),
            startY = tl.y,
            endY = tl.y + blockSize
        ),
        topLeft = tl,
        size = Size(blockSize, blockSize),
        cornerRadius = corner
    )

    // Brillo especular superior suave
    val glossHeight = blockSize * 0.38f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (cell.isGarbage) 0.14f else 0.42f),
                Color.White.copy(alpha = 0.02f)
            ),
            startY = tl.y + blockSize * 0.06f,
            endY = tl.y + glossHeight
        ),
        topLeft = Offset(tl.x + blockSize * 0.08f, tl.y + blockSize * 0.06f),
        size = Size(blockSize * 0.84f, glossHeight),
        cornerRadius = CornerRadius(cellSize * 0.14f)
    )

    // Destello dorado animado para la Barra Gigante de 6 bloques
    if (cell.isGold) {
        val shimmer = (sin(animPhase * 2f * PI).toFloat() + 1f) * 0.5f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f + shimmer * 0.22f),
            topLeft = tl,
            size = Size(blockSize, blockSize),
            cornerRadius = corner,
            style = Stroke(width = 2.2f)
        )
    } else {
        // Borde suave definido
        drawRoundRect(
            color = Color.White.copy(alpha = if (cell.isGarbage) 0.12f else 0.28f),
            topLeft = tl,
            size = Size(blockSize, blockSize),
            cornerRadius = corner,
            style = Stroke(width = 1.2f)
        )
    }
}

/**
 * Dibuja la BOMBA: bloque negro brillante con cuerpo esférico metálico
 * y una mecha encendida con chispas animadas.
 */
private fun DrawScope.drawBombBlock(
    left: Float,
    top: Float,
    cellSize: Float,
    animPhase: Float
) {
    val pad = cellSize * 0.05f
    val blockSize = cellSize - pad * 2f
    val tl = Offset(left + pad, top + pad)
    val corner = CornerRadius(cellSize * 0.22f)

    // Fondo negro del bloque con borde naranja pulsante
    val pulse = (sin(animPhase * 2f * PI).toFloat() + 1f) * 0.5f
    drawRoundRect(
        color = Color(0xFF0E1018),
        topLeft = tl,
        size = Size(blockSize, blockSize),
        cornerRadius = corner
    )
    drawRoundRect(
        color = Color(0xFFFF6D00).copy(alpha = 0.55f + pulse * 0.45f),
        topLeft = tl,
        size = Size(blockSize, blockSize),
        cornerRadius = corner,
        style = Stroke(width = 2f)
    )

    // Esfera de la bomba dentro del bloque
    val cx = left + cellSize * 0.48f
    val cy = top + cellSize * 0.60f
    val r = cellSize * 0.28f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF555E75), Color(0xFF1A1E2A), Color(0xFF050609)),
            center = Offset(cx - r * 0.3f, cy - r * 0.3f),
            radius = r * 1.4f
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // Reflejo metálico en la esfera
    drawCircle(
        color = Color.White.copy(alpha = 0.45f),
        radius = r * 0.22f,
        center = Offset(cx - r * 0.35f, cy - r * 0.35f)
    )

    // Mecha curva encendida saliendo por la parte superior
    val fuseStart = Offset(cx + r * 0.1f, cy - r * 0.85f)
    val fuseMid = Offset(cx + cellSize * 0.16f, top + cellSize * 0.18f)
    val fuseTip = Offset(left + cellSize * 0.76f, top + cellSize * 0.20f)
    val fusePath = Path().apply {
        moveTo(fuseStart.x, fuseStart.y)
        quadraticTo(fuseMid.x, fuseMid.y, fuseTip.x, fuseTip.y)
    }
    drawPath(
        path = fusePath,
        color = Color(0xFFD7A86E),
        style = Stroke(width = (cellSize * 0.08f).coerceAtLeast(2f), cap = StrokeCap.Round)
    )

    // Chispa encendida y animada en la punta de la mecha
    val sparkRadius = cellSize * (0.14f + 0.08f * pulse)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, NeonGold, Color(0xFFFF3D00), Color.Transparent),
            center = fuseTip,
            radius = sparkRadius * 1.9f
        ),
        radius = sparkRadius * 1.9f,
        center = fuseTip
    )

    // Rayos pequeños giratorios de la chispa
    for (i in 0 until 4) {
        val angle = animPhase * 2f * PI.toFloat() + i * (PI.toFloat() / 2f)
        val rayEnd = Offset(
            fuseTip.x + cos(angle) * sparkRadius * 1.35f,
            fuseTip.y + sin(angle) * sparkRadius * 1.35f
        )
        drawLine(
            color = NeonGold,
            start = fuseTip,
            end = rayEnd,
            strokeWidth = 1.6f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Animación de destello y contracción al desaparecer una línea completa.
 */
private fun DrawScope.drawClearingBlock(
    left: Float,
    top: Float,
    cellSize: Float,
    baseColor: Color,
    progress: Float
) {
    val scale = (1f - progress * 0.85f).coerceAtLeast(0.05f)
    val sizePx = cellSize * scale
    val offset = (cellSize - sizePx) / 2f
    val flashColor = if (progress < 0.45f) Color.White else NeonCyan
    val blended = Color(
        red = (baseColor.red * (1f - progress) + flashColor.red * progress).coerceIn(0f, 1f),
        green = (baseColor.green * (1f - progress) + flashColor.green * progress).coerceIn(0f, 1f),
        blue = (baseColor.blue * (1f - progress) + flashColor.blue * progress).coerceIn(0f, 1f),
        alpha = (1f - progress * 0.9f).coerceIn(0f, 1f)
    )
    drawRoundRect(
        color = blended,
        topLeft = Offset(left + offset, top + offset),
        size = Size(sizePx, sizePx),
        cornerRadius = CornerRadius(sizePx * 0.25f)
    )
}

private fun Color.lighten(factor: Float): Color = Color(
    red = (red + (1f - red) * factor).coerceIn(0f, 1f),
    green = (green + (1f - green) * factor).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * factor).coerceIn(0f, 1f),
    alpha = alpha
)

private fun Color.darken(factor: Float): Color = Color(
    red = (red * (1f - factor)).coerceIn(0f, 1f),
    green = (green * (1f - factor)).coerceIn(0f, 1f),
    blue = (blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = alpha
)
