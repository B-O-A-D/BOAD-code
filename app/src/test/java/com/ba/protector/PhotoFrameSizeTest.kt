package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoFrameSizeTest {
    @Test fun landscapePhotoUsesItsOwnHeightWithoutLetterboxing() {
        assertEquals(PhotoFrameSize(900, 600), PhotoFrameSize.fit(1200, 800, 900, 700))
    }

    @Test fun portraitPhotoFitsAvailableHeightAndKeepsItsAspectRatio() {
        assertEquals(PhotoFrameSize(467, 700), PhotoFrameSize.fit(800, 1200, 900, 700))
    }

    @Test fun squarePhotoStaysInsideBothBounds() {
        assertEquals(PhotoFrameSize(700, 700), PhotoFrameSize.fit(1000, 1000, 900, 700))
    }
}
