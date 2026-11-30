package com.spiderlauncher.gameplay

enum class HidingType {
    WEB_COVERED,
    MOVED_TO_HIDDEN_PAGE,
    TEMPORARILY_REMOVED_FROM_WORKSPACE,
    TEMPORARILY_REMOVED_FROM_APP_DRAWER
}

/**
 * Domain record for a future Room entity. Original coordinates are retained so
 * recovery can restore the app to its previous page and slot.
 */
data class HiddenAppRecord(
    val packageName: String,
    val activityClassName: String,
    val appLabel: String,
    val originalPage: Int,
    val originalPosition: Int,
    val currentPage: Int,
    val currentPosition: Int,
    val hidingType: HidingType,
    val hiddenAtEpochMillis: Long,
    val recoveredAtEpochMillis: Long? = null
) {
    init {
        require(packageName.isNotBlank())
        require(activityClassName.isNotBlank())
        require(appLabel.isNotBlank())
        require(originalPage >= 0)
        require(originalPosition >= 0)
        require(currentPage >= 0)
        require(currentPosition >= 0)
        require(hiddenAtEpochMillis >= 0)
        require(recoveredAtEpochMillis == null || recoveredAtEpochMillis >= hiddenAtEpochMillis)
    }

    val isRecovered: Boolean get() = recoveredAtEpochMillis != null

    fun markRecovered(atEpochMillis: Long): HiddenAppRecord {
        require(atEpochMillis >= hiddenAtEpochMillis)
        return copy(recoveredAtEpochMillis = atEpochMillis)
    }
}
