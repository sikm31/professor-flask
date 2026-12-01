package com.professorflask.client.data

/** Campaign progress: sequential unlock of levels 0..[MAX_LEVEL]. */
data class CampaignProgress(
    val maxUnlockedLevel: Int = 0,
    val campaignCompleted: Boolean = false,
) {
    companion object {
        const val MAX_LEVEL = 20
    }
}

/** User settings. [sensitivityDp] is dp per board column for horizontal drag. */
data class Settings(
    val sensitivityDp: Int = DEFAULT_SENSITIVITY_DP,
    val splitRotate: Boolean = false,
    val colorblindShapes: Boolean = false,
) {
    companion object {
        const val MIN_SENSITIVITY_DP = 16
        const val MAX_SENSITIVITY_DP = 40
        const val DEFAULT_SENSITIVITY_DP = 24
    }
}
