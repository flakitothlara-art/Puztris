package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Controles táctiles grandes en pantalla diseñados para jugar cómodamente en teléfonos Android.
 * Los botones direccionales admiten pulsación continua con repetición rápida.
 */
@Composable
fun TouchControlsBar(
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Grupo izquierdo: Izquierda, Bajar, Derecha (con repetición al mantener pulsado)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepeatableControlButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDesc = stringResource(R.string.cd_move_left),
                onTrigger = onMoveLeft,
                initialDelayMs = 150L,
                repeatDelayMs = 60L,
                modifier = Modifier
                    .size(width = 56.dp, height = 58.dp)
                    .testTag("btn_move_left")
            )
            RepeatableControlButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDesc = stringResource(R.string.cd_soft_drop),
                onTrigger = onSoftDrop,
                initialDelayMs = 110L,
                repeatDelayMs = 45L,
                modifier = Modifier
                    .size(width = 56.dp, height = 58.dp)
                    .testTag("btn_soft_drop")
            )
            RepeatableControlButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDesc = stringResource(R.string.cd_move_right),
                onTrigger = onMoveRight,
                initialDelayMs = 150L,
                repeatDelayMs = 60L,
                modifier = Modifier
                    .size(width = 56.dp, height = 58.dp)
                    .testTag("btn_move_right")
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Grupo derecho: Rotar y Caída instantánea (botones grandes de acción)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionControlButton(
                icon = Icons.Rounded.RotateRight,
                label = stringResource(R.string.btn_rotate_label),
                contentDesc = stringResource(R.string.cd_rotate),
                accentColor = NeonCyan,
                onClick = onRotate,
                modifier = Modifier
                    .size(width = 68.dp, height = 58.dp)
                    .testTag("btn_rotate")
            )
            ActionControlButton(
                icon = Icons.Rounded.KeyboardDoubleArrowDown,
                label = stringResource(R.string.btn_drop_label),
                contentDesc = stringResource(R.string.cd_hard_drop),
                accentColor = NeonGold,
                onClick = onHardDrop,
                modifier = Modifier
                    .size(width = 68.dp, height = 58.dp)
                    .testTag("btn_hard_drop")
            )
        }
    }
}

@Composable
private fun RepeatableControlButton(
    icon: ImageVector,
    contentDesc: String,
    onTrigger: () -> Unit,
    initialDelayMs: Long,
    repeatDelayMs: Long,
    modifier: Modifier = Modifier
) {
    val currentTrigger by rememberUpdatedState(onTrigger)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    val bgColor = if (pressed) NeonCyan.copy(alpha = 0.25f) else ObsidianSurfaceHigh
    val borderColor = if (pressed) NeonCyan else ObsidianBorder

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .semantics {
                contentDescription = contentDesc
                role = Role.Button
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val job = scope.launch {
                        currentTrigger()
                        delay(initialDelayMs)
                        while (true) {
                            currentTrigger()
                            delay(repeatDelayMs)
                        }
                    }
                    waitForUpOrCancellation()
                    job.cancel()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (pressed) NeonCyan else TextPrimary,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun ActionControlButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = 0.16f))
            .border(1.5.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentColor),
                role = Role.Button,
                onClickLabel = contentDesc,
                onClick = onClick
            )
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1
            )
        }
    }
}
