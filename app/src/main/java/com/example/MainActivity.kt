package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.ui.components.AuthorCreditBar
import com.example.ui.screens.GameScreen
import com.example.ui.screens.StartScreen
import com.example.ui.theme.BloquesSeisTheme
import com.example.ui.theme.ObsidianBg

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            BloquesSeisTheme {
                val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()
                val focusRequester = remember { FocusRequester() }

                LaunchedEffect(uiState.phase) {
                    runCatching { focusRequester.requestFocus() }
                }

                // Contenedor principal con soporte completo de teclado físico:
                // Flechas izq/der, arriba o X para rotar, abajo para bajar, Espacio caída rápida, P pausar.
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionLeft -> {
                                    gameViewModel.moveLeft()
                                    true
                                }
                                Key.DirectionRight -> {
                                    gameViewModel.moveRight()
                                    true
                                }
                                Key.DirectionUp, Key.X -> {
                                    gameViewModel.rotate()
                                    true
                                }
                                Key.DirectionDown -> {
                                    gameViewModel.softDrop()
                                    true
                                }
                                Key.Spacebar -> {
                                    if (uiState.phase == GamePhase.PLAYING) {
                                        gameViewModel.hardDrop()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                Key.P -> {
                                    if (uiState.phase == GamePhase.PLAYING || uiState.phase == GamePhase.PAUSED) {
                                        gameViewModel.togglePause()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                        },
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            AuthorCreditBar(isHeader = true)
                        }
                    },
                    bottomBar = {
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            AuthorCreditBar(isHeader = false)
                        }
                    }
                ) { innerPadding ->
                    when (uiState.phase) {
                        GamePhase.START -> StartScreen(
                            highScore = uiState.highScore,
                            isMuted = uiState.isMuted,
                            onPlay = gameViewModel::startNewGame,
                            onToggleMute = gameViewModel::toggleMute,
                            modifier = Modifier.padding(innerPadding)
                        )
                        else -> GameScreen(
                            uiState = uiState,
                            onMoveLeft = gameViewModel::moveLeft,
                            onMoveRight = gameViewModel::moveRight,
                            onSoftDrop = gameViewModel::softDrop,
                            onRotate = gameViewModel::rotate,
                            onHardDrop = gameViewModel::hardDrop,
                            onTogglePause = gameViewModel::togglePause,
                            onToggleMute = gameViewModel::toggleMute,
                            onRestart = gameViewModel::startNewGame,
                            onReturnHome = gameViewModel::returnToStart,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Pausar automáticamente si el usuario sale momentáneamente de la app
        if (gameViewModel.uiState.value.phase == GamePhase.PLAYING) {
            gameViewModel.togglePause()
        }
    }
}
