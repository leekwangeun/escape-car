package kr.escape.car.story

import kr.escape.car.engine.Age
import kr.escape.car.engine.CarState
import kr.escape.car.engine.Device
import kr.escape.car.engine.Questions
import kr.escape.car.engine.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CarKeyTest {
    private val all = Device.entries.toSet()
    private val bank = QuestionBank.parse(File("src/main/assets/question_bank.json").readText())

    @Test
    fun everyButtonIsShownFromSevenUpAndTheYoungestSeeOnlyTheOnesTheyAreAsked() {
        for (questions in listOf(bank, Questions.ANY)) {
            assertEquals(CarKey.entries, CarKey.asked(Age.CAPTAIN, all, questions))
            assertEquals(CarKey.entries, CarKey.asked(Age.DETECTIVE, all, questions))
            assertEquals(
                listOf(CarKey.FAN, CarKey.AC, CarKey.TEMP, CarKey.SEAT, CarKey.LIGHT),
                CarKey.asked(Age.LITTLE, all, questions),
            )
        }
    }

    @Test
    fun aButtonTheCarDoesNotHaveIsNotShown() {
        assertEquals(CarKey.entries - CarKey.SEAT, CarKey.asked(Age.CAPTAIN, all - Device.SEAT_HEAT, bank))
        assertEquals(emptyList<CarKey>(), CarKey.asked(Age.CAPTAIN, emptySet(), bank))
    }

    @Test
    fun theFriendSaysTheButtonsNameWithNoSlashInIt() {
        for (key in CarKey.entries) {
            assertTrue(key.line, key.line.startsWith(key.label.replace('/', ' ')))
            assertFalse(key.line, '/' in key.line)
        }
    }

    @Test
    fun aKeyIsLitAsTheCarHasIt() {
        val s = CarState(
            fanSpeed = 3, acOn = false, tempLeft = 21.5f, recirculation = true, seatHeat = 2, defrostFront = false,
            readingLights = mapOf(Seat.DRIVER to true, Seat.REAR_LEFT to true, Seat.REAR_RIGHT to false),
        )
        assertEquals(listOf(true, false, null, true, true, false, true), CarKey.entries.map { it.on(s) })
        assertEquals("key_recirc_on", CarKey.RECIRC.picture(on = CarKey.RECIRC.on(s) == true))
        assertEquals("key_ac_off", CarKey.AC.picture(on = CarKey.AC.on(s) == true))
    }

    @Test
    fun aCarThatHasNotAnsweredYetLightsNoKey() {
        for (key in CarKey.entries) assertNull("$key", key.on(CarState()))
    }

    @Test
    fun everyKeyHasItsPictures() {
        val img = File("src/main/assets/img")
        for (key in CarKey.entries) for (on in listOf(true, false)) assertTrue("$key", File(img, "${key.picture(on)}.webp").isFile)
    }
}
