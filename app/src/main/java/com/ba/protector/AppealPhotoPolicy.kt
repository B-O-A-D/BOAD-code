package com.ba.protector

object AppealPhotoPolicy {
    const val MAX_PHOTOS = 3

    fun availableSlots(existingCount: Int): Int = (MAX_PHOTOS - existingCount).coerceAtLeast(0)

    fun <T> accept(selection: List<T>, existingCount: Int): List<T> =
        selection.take(availableSlots(existingCount))
}
