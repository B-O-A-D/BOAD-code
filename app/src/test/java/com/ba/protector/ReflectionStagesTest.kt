package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Test

class ReflectionStagesTest {
    @Test fun progressMovesFromPhotosToMessage() {
        val first = ReflectionStages(photoCount = 3, current = 0)
        assertEquals(4, first.count)
        assertEquals(ReflectionStageState.CURRENT, first.stateAt(0))
        assertEquals(ReflectionStageState.UPCOMING, first.stateAt(3))

        val third = ReflectionStages(photoCount = 3, current = 2)
        assertEquals(ReflectionStageState.VIEWED, third.stateAt(0))
        assertEquals(ReflectionStageState.CURRENT, third.stateAt(2))
        assertEquals(ReflectionStageState.UPCOMING, third.stateAt(3))

        val message = ReflectionStages(photoCount = 3, current = 3)
        assertEquals(ReflectionStageState.VIEWED, message.stateAt(2))
        assertEquals(ReflectionStageState.CURRENT, message.stateAt(3))
        assertEquals("Etapa 4 de 4: mensagem pessoal", message.description)
    }

    @Test fun noPhotosStartAtMessage() {
        val stages = ReflectionStages(photoCount = 0, current = 0)
        assertEquals(1, stages.count)
        assertEquals(ReflectionStageState.CURRENT, stages.stateAt(0))
    }
}
