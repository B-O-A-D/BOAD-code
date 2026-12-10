package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVersionLabelTest {
    @Test fun footerShowsTheInstalledVersionName() {
        assertEquals("Versão 0.0.8", AppVersionLabel.text("0.0.8"))
    }
}
