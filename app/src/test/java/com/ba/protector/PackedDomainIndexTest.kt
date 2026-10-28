package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackedDomainIndexTest {
    @Test fun findsOnlyExactEntriesInUnsortedInput() {
        val index = PackedDomainIndex.fromDomains(sequenceOf("z.example", "a.example", "z.example"))

        assertEquals(2, index.size)
        assertTrue(index.contains("a.example"))
        assertTrue(index.contains("z.example"))
        assertFalse(index.contains("example"))
        assertFalse(index.contains("aa.example"))
    }

    @Test fun keepsSmallListWithinCompactMemoryBudget() {
        val index = PackedDomainIndex.fromDomains(sequenceOf("a.example", "z.example"))

        assertTrue(index.byteSize <= 40)
    }
}
