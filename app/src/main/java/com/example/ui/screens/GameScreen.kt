package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.ui.components.BoardBannersOverlay
import com.example.ui.components.GameBoardCanvas
import com.example.ui.components.GameOverOverlay
import com.example.ui.components.PauseOverlay
import com.example.ui.components.SideHudPanel
import com.example.ui.components.TouchControlsBar
import com.example.ui.components.VictoryOverlay
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextSecondary

/**
 * Pantalla activa de juego adaptable a teléfonos pequeños y pantallas amplias.
 * Reúne barra de acciones (silencio/pausa), tablero 10×20, panel lateral y controles táctiles grandes.
 */
@Composable
fun GameScreen(
    uiState: GameUiState,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onRestart: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Manejar el botón Atrás del sistema para pausar o volver al inicio sin salir abruptamente
    BackHandler {
        when (uiState.phase) {
            GamePhase.PLAYING -> onTogglePause()
            GamePhase.PAUSED -> onTogglePause()
            GamePhase.GAME_OVER, GamePhase.VICTORY -> onReturnHome()
            GamePhase.START -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C1224), ObsidianBg)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            // Barra superior compacta de partida con título, silencio y pausa
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = NeonGold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("mute_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = stringResource(
                                if (uiState.isMuted) R.string.cd_unmute else R.string.cd_mute
                            ),
                            tint = if (uiState.isMuted) TextSecondary else NeonCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.phase == GamePhase.PAUSED) {
                                Icons.Rounded.PlayArrow
                            } else {
                                Icons.Rounded.Pause
                            },
                            contentDescription = stringResource(
                                if (uiState.phase == GamePhase.PAUSED) R.string.cd_resume else R.string.cd_pause
                            ),
                            tint = NeonGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Área central adaptable: tablero 10×20 + panel lateral
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                val panelWidth = (maxWidth * 0.30f).coerceIn(104.dp, 152.dp)
                val gap = 10.dp
                val maxBoardWidth = (maxWidth - panelWidth - gap).coerceAtLeast(140.dp)
                val maxBoardHeight = maxHeight

                // Ajustar exactamente la relación 1:2 (10 columnas × 20 filas) dentro del espacio disponible
                val boardWidthFromHeight = maxBoardHeight * 0.5f
                val finalBoardWidth = minOf(maxBoardWidth, boardWidthFromHeight)
                val finalBoardHeight = finalBoardWidth * 2f

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(finalBoardWidth)
                            .height(finalBoardHeight)
                    ) {
                        GameBoardCanvas(
                            uiState = uiState,
                            modifier = Modifier.fillMaxSize()
                        )
                        BoardBannersOverlay(
                            levelBanner = uiState.levelBanner,
                            bonusBanner = uiState.bonusBanner,
                            sixLinesBanner = uiState.sixLinesBanner
                        )
                    }

                    Spacer(modifier = Modifier.width(gap))

                    SideHudPanel(
                        uiState = uiState,
                        modifier = Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                    )
                }
            }

            // Controles táctiles grandes para jugar cómodamente desde Android
            TouchControlsBar(
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onSoftDrop = onSoftDrop,
                onRotate = onRotate,
                onHardDrop = onHardDrop
            )
        }

        // Superposiciones modales de Pausa, Fin del juego y Victoria
        when (uiState.phase) {
            GamePhase.PAUSED -> PauseOverlay(
                onResume = onTogglePause,
                onRestart = onRestart,
                onHome = onReturnHome
            )
            GamePhase.GAME_OVER -> GameOverOverlay(
                uiState = uiState,
                onRetry = onRestart,
                onHome = onReturnHome
            )
            GamePhase.VICTORY -> VictoryOverlay(
                uiState = uiState,
                onPlayAgain = onRestart,
                onHome = onReturnHome
            )
            else -> Unit
        }
    }
}
