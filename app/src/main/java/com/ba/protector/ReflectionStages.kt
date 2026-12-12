package com.ba.protector

internal enum class ReflectionStageState { VIEWED, CURRENT, UPCOMING }

internal data class ReflectionStages(val photoCount: Int, val current: Int) {
    init {
        require(photoCount in 0..AppealPhotoPolicy.MAX_PHOTOS)
        require(current in 0..photoCount)
    }

    val count: Int get() = photoCount + 1

    fun stateAt(index: Int): ReflectionStageState {
        require(index in 0 until count)
        return when {
            index < current -> ReflectionStageState.VIEWED
            index == current -> ReflectionStageState.CURRENT
            else -> ReflectionStageState.UPCOMING
        }
    }

    val description: String get() = if (current == photoCount) {
        "Etapa ${current + 1} de $count: mensagem pessoal"
    } else {
        "Etapa ${current + 1} de $count: foto ${current + 1} de $photoCount"
    }
}
