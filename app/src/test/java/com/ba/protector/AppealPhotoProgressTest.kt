package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppealPhotoProgressTest {
    @Test fun threePhotosRequireThreeAdvances() {
        var progress = AppealPhotoProgress()
        assertEquals(0, progress.currentIndex(3))
        progress = progress.advance(3)
        assertEquals(1, progress.currentIndex(3))
        progress = progress.advance(3)
        assertEquals(2, progress.currentIndex(3))
        progress = progress.advance(3)
        assertNull(progress.currentIndex(3))
    }

    @Test fun zeroPhotosGoDirectlyToMessage() {
        assertNull(AppealPhotoProgress().currentIndex(0))
    }

    @Test fun aNewRequestStartsWithFirstPhoto() {
        val completed = AppealPhotoProgress().advance(1)
        assertNull(completed.currentIndex(1))
        assertEquals(0, AppealPhotoProgress().currentIndex(1))
    }

    @Test fun restoredProgressResumesCurrentPhoto() {
        assertEquals(1, AppealPhotoProgress(viewed = 1).currentIndex(3))
    }
}
