package kr.escape.car.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DiceTest {
    private val throws = (0 until 40).map { DiceRoll.turns(Random(it)) }.toSet()

    @Test fun aThrowStartsOnItsFaceAndStopsOnAnotherOne() {
        for (face in DiceRoll.FACES.indices) for (turns in throws) {
            assertEquals(face * DiceRoll.STEPS, DiceRoll.frame(0f, face, turns))
            val next = DiceRoll.next(face, turns)
            assertNotEquals(face, next)
            assertEquals(next * DiceRoll.STEPS, DiceRoll.frame(DiceRoll.LAND.toFloat(), face, turns))
        }
    }

    @Test fun itStaysInItsButtonAndRestsInTheMiddle() {
        for (ms in 0..DiceRoll.MS) {
            assertTrue(DiceRoll.height(ms.toFloat()) in 0f..1f)
            assertTrue(DiceRoll.side(ms.toFloat()) in -1f..1f)
            assertTrue(DiceRoll.squash(ms.toFloat()) in 0f..0.11f)
        }
        // no jump from one picture to the next
        for (ms in 0 until DiceRoll.MS step 16) assertTrue(kotlin.math.abs(DiceRoll.side(ms + 16f) - DiceRoll.side(ms.toFloat())) < .25f)
        for (ms in listOf(0f, DiceRoll.LAND.toFloat(), DiceRoll.MS.toFloat())) {
            assertEquals(0f, DiceRoll.height(ms), .001f)
            assertEquals(0f, DiceRoll.side(ms), .001f)
        }
        assertEquals(0f, DiceRoll.light(DiceRoll.MS.toFloat()), .001f)
        assertEquals(0f, DiceRoll.light(DiceRoll.LAND / 2f), 0f)
    }

    @Test fun theNamesFlyPastOnceAndTheLastOneStays() {
        val shown = (0..DiceRoll.LAND).map { DiceRoll.name(it.toFloat(), 7) }
        assertEquals((0..6).toList(), shown.distinct())
        assertEquals(6, shown.last())
    }
}
