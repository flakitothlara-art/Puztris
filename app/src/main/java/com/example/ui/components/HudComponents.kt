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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BoardCell
import com.example.game.GameEngine
import com.example.game.GameUiState
import com.example.game.PieceType
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

/**
 * Barra discreta y elegante con los créditos del autor (parte superior e inferior).
 */
@Composable
fun AuthorCreditBar(
    modifier: Modifier = Modifier,
    isHeader: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianSurface.copy(alpha = 0.85f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.credit_author),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            ),
            color = if (isHeader) NeonGold else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(if (isHeader) "header_credit" else "footer_credit")
        )
    }
}

/**
 * Panel lateral con: puntaje, nivel actual, líneas completadas, récord y vista previa.
 */
@Composable
fun SideHudPanel(
    uiState: GameUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.testTag("side_hud_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Vista previa de la siguiente pieza (se adapta según nivel 1-7, 8-15 y 16+)
        NextPieceCard(
            nextQueue = uiState.nextQueue,
            visibleCount = uiState.visiblePreviewCount
        )

        // Puntaje
        StatCard(
            label = stringResource(R.string.label_score),
            value = uiState.score.toString(),
            accentColor = NeonCyan,
            modifier = Modifier.testTag("stat_score")
        )

        // Nivel (con barra de progreso de las 5 líneas por nivel)
        val levelProgress = (uiState.lines % GameEngine.LINES_PER_LEVEL).toFloat() /
            GameEngine.LINES_PER_LEVEL.toFloat()
        LevelStatCard(
            level = uiState.level,
            progress = levelProgress
        )

        // Líneas completadas
        StatCard(
            label = stringResource(R.string.label_lines),
            value = "${uiState.lines}",
            accentColor = Color(0xFF00E676),
            modifier = Modifier.testTag("stat_lines")
        )

        // Récord persistente
        RecordStatCard(
            highScore = uiState.highScore
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LevelStatCard(
    level: Int,
    progress: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("stat_level"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.label_level).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
        Text(
            text = "$level / ${GameEngine.MAX_LEVEL}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = NeonGold,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = NeonGold,
            trackColor = ObsidianSurfaceHigh
        )
    }
}

@Composable
private fun RecordStatCard(highScore: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, NeonGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("stat_record"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = NeonGold,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.label_record).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = NeonGold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = highScore.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NextPieceCard(
    nextQueue: List<PieceType>,
    visibleCount: Int
) {
    val infiniteTransition = rememberInfiniteTransition(label = "preview_anim")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "preview_spark"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("next_piece_preview"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.label_next).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))

        if (visibleCount <= 0) {
            // Nivel 16 en adelante: vista previa oculta
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianSurfaceHigh.copy(alpha = 0.6f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = stringResource(R.string.preview_hidden),
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.preview_hidden),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.preview_hidden_hint),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = NeonGold.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val shown = nextQueue.take(visibleCount)
            shown.forEachIndexed { index, pieceType ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (index == 0) 48.dp else 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF070B16))
                        .padding(4.dp)
                ) {
                    PieceMiniCanvas(
                        pieceType = pieceType,
                        animPhase = animPhase,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (index < shown.lastIndex) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun PieceMiniCanvas(
    pieceType: PieceType,
    animPhase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val shape = GameEngine.baseShape(pieceType)
        val minC = shape.minOf { it.col }
        val maxC = shape.maxOf { it.col }
        val minR = shape.minOf { it.row }
        val maxR = shape.maxOf { it.row }

        val spanC = (maxC - minC + 1).coerceAtLeast(1)
        val spanR = (maxR - minR + 1).coerceAtLeast(1)
        val maxCell = if (pieceType == PieceType.BOMB) size.minDimension * 0.65f else size.minDimension * 0.48f
        val cellSize = minOf(size.width / spanC, size.height / spanR, maxCell)

        val totalW = spanC * cellSize
        val totalH = spanR * cellSize
        val startX = (size.width - totalW) / 2f
        val startY = (size.height - totalH) / 2f

        val cell = BoardCell.fromPiece(pieceType)
        for (pt in shape) {
            val left = startX + (pt.col - minC) * cellSize
            val top = startY + (pt.row - minR) * cellSize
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
