package com.professorflask.client.input

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration

/**
 * Compose wrapper around [GestureRecognizer]: converts pointer events to dp and forwards commands.
 * Call [GestureRecognizer.onSpawn] when a new capsule appears to re-enable input after HARD.
 * touchSlop is taken from the platform ViewConfiguration.
 */
fun Modifier.gestureInput(
    recognizer: GestureRecognizer,
    onCommand: (InputCommand) -> Unit,
): Modifier = composed {
    val density = LocalDensity.current.density
    val slopDp = LocalViewConfiguration.current.touchSlop / density
    recognizer.config = recognizer.config.copy(touchSlopDp = slopDp)
    pointerInput(recognizer, density) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val widthDp = size.width / density
            recognizer.onDown(down.position.x / density, down.position.y / density, down.uptimeMillis, widthDp)
                .forEach(onCommand)
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    recognizer.onCancel()
                    break
                }
                val x = change.position.x / density
                val y = change.position.y / density
                if (change.pressed) {
                    recognizer.onMove(x, y, change.uptimeMillis).forEach(onCommand)
                    change.consume()
                } else {
                    recognizer.onUp(x, y, change.uptimeMillis).forEach(onCommand)
                    change.consume()
                    break
                }
            }
        }
    }
}
