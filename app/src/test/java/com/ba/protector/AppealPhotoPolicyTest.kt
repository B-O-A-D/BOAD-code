package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class AppealPhotoPolicyTest {
    @Test fun limitsSelectionToThreePhotos() {
        assertEquals(3, AppealPhotoPolicy.availableSlots(0))
        assertEquals(1, AppealPhotoPolicy.availableSlots(2))
        assertEquals(0, AppealPhotoPolicy.availableSlots(3))
        assertEquals(0, AppealPhotoPolicy.availableSlots(4))
    }

    @Test fun acceptsOnlyRemainingSelections() {
        assertEquals(listOf("a"), AppealPhotoPolicy.accept(listOf("a", "b"), 2))
        assertEquals(emptyList<String>(), AppealPhotoPolicy.accept(listOf("a"), 3))
    }
}
