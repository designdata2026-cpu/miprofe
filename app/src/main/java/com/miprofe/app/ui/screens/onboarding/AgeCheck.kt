package com.miprofe.app.ui.screens.onboarding

private const val MIN_AGE = 18
private const val MAX_AGE = 100

enum class AgeResult { INVALID, ASK_BIRTHDAY, ADULT, UNDERAGE }

/** [hadBirthday] solo cuenta si este año cumple la edad mínima. El año no se guarda en ningún lado. */
fun checkAge(birthYear: String, currentYear: Int, hadBirthday: Boolean? = null): AgeResult {
    val year = birthYear.takeIf { it.length == 4 }?.toIntOrNull() ?: return AgeResult.INVALID
    val turning = currentYear - year
    return when {
        turning < 0 || turning > MAX_AGE -> AgeResult.INVALID
        turning > MIN_AGE -> AgeResult.ADULT
        turning < MIN_AGE -> AgeResult.UNDERAGE
        hadBirthday == null -> AgeResult.ASK_BIRTHDAY
        hadBirthday -> AgeResult.ADULT
        else -> AgeResult.UNDERAGE
    }
}
