package com.professorflask.client.input

/**
 * Gesture thresholds. All distances are in dp, times in milliseconds.
 *
 * @property touchSlopDp movement below this distance keeps the touch a potential tap.
 * @property columnDp horizontal drag distance for one column; clamped to [MIN_COLUMN_DP]..[MAX_COLUMN_DP].
 * @property splitRotate if true, taps on the left half rotate CCW and on the right half CW.
 */
data class GestureConfig(
    val touchSlopDp: Float = 8f,
    val columnDp: Float = DEFAULT_COLUMN_DP,
    val splitRotate: Boolean = false,
    val tapMaxMillis: Long = 200L,
    val softStepDp: Float = 24f,
    val flickVelocityDpPerSec: Float = 1500f,
    val flickMinDistanceDp: Float = 48f,
    val velocityWindowMillis: Long = 100L,
) {
    /** Column step after clamping to the allowed range. */
    val effectiveColumnDp: Float get() = columnDp.coerceIn(MIN_COLUMN_DP, MAX_COLUMN_DP)

    companion object {
        const val MIN_COLUMN_DP = 16f
        const val MAX_COLUMN_DP = 40f
        const val DEFAULT_COLUMN_DP = 24f
    }
}
