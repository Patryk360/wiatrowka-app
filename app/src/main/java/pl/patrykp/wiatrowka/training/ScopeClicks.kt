package pl.patrykp.wiatrowka.training

import kotlin.math.roundToInt

data class ScopeCorrection(
    val verticalClicks: Int,
    val horizontalClicks: Int,
    val mmPerClick: Double,
) {
    val verticalLabel: String
        get() = when {
            verticalClicks > 0 -> "$verticalClicks klików w górę"
            verticalClicks < 0 -> "${-verticalClicks} klików w dół"
            else -> "bez korekty góra-dół"
        }

    val horizontalLabel: String
        get() = when {
            horizontalClicks > 0 -> "$horizontalClicks klików w prawo"
            horizontalClicks < 0 -> "${-horizontalClicks} klików w lewo"
            else -> "bez korekty lewo-prawo"
        }
}

object ScopeClicks {

    const val MOA_MM_PER_METER = 0.290888
    const val CLICK_MOA = 0.25

    fun mmPerClick(distanceMeters: Int): Double {
        return CLICK_MOA * MOA_MM_PER_METER * distanceMeters.coerceAtLeast(1)
    }

    fun correction(
        offsetXMm: Double,
        offsetYMm: Double,
        distanceMeters: Int,
    ): ScopeCorrection {
        val perClick = mmPerClick(distanceMeters)
        val vertical = (-offsetYMm / perClick).roundToInt()
        val horizontal = (-offsetXMm / perClick).roundToInt()
        return ScopeCorrection(
            verticalClicks = vertical,
            horizontalClicks = horizontal,
            mmPerClick = perClick,
        )
    }
}
