package kr.escape.car.ui

import kr.escape.car.engine.Friend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WavesTest {
    /** Width and height in the header of a moving webp. */
    private fun size(file: File): Pair<Int, Int> {
        val b = file.readBytes()
        assertEquals("VP8X", String(b, 12, 4))
        fun at(i: Int) = 1 + (b[i].toInt() and 255) + ((b[i + 1].toInt() and 255) shl 8) + ((b[i + 2].toInt() and 255) shl 16)
        return at(24) to at(27)
    }

    @Test fun everyWaveFitsItsPlaceOnTheHomePicture() {
        assertEquals(Friend.entries.toSet(), Waves.AREAS.keys)
        for ((friend, area) in Waves.AREAS) {
            assertEquals(area.width to area.height, size(File("src/main/assets/img/${Waves.asset(friend)}.webp")))
            assertTrue(area.left >= 0 && area.top >= 0 && area.right <= Waves.HOME_WIDTH && area.bottom <= Waves.HOME_HEIGHT)
        }
    }
}
