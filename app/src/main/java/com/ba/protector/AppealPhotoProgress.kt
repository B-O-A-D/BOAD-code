package com.ba.protector

data class AppealPhotoProgress(val viewed: Int = 0) {
    fun currentIndex(total: Int): Int? = viewed.takeIf { total > 0 && it in 0 until total }

    fun advance(total: Int): AppealPhotoProgress {
        require(currentIndex(total) != null) { "There is no photo left to view." }
        return copy(viewed = viewed + 1)
    }
}
