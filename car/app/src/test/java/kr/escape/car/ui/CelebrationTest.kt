package kr.escape.car.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kr.escape.car.engine.Friend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CelebrationTest {
    private val born = Offset(1_500f, 860f)
    private val up = Offset(2_050f, 640f)
    private val home = Offset(2_250f, 60f)
    private val middle = Offset(1_540f, 820f)
    private val hands = Offset(1_560f, 940f)

    private fun star(ms: Float) = StarShow.star(ms, born, up, home, 390f, 54f)
    private fun badge(ms: Float) = BadgeShow.badge(ms, middle, hands, 640f, 410f)

    /** Every 1/60 s from [from] to [to]: nothing in the air jumps further than an eye can follow. */
    private fun assertSmooth(from: Int, to: Int, step: Float, grow: Float, at: (Float) -> Pose?) {
        var last: Pose? = null
        var ms = from.toFloat()
        while (ms < to) {
            val now = at(ms)
            val before = last
            if (now != null && before != null) {
                assertTrue("$ms: moved ${(now.at - before.at).getDistance()}", (now.at - before.at).getDistance() <= step)
                assertTrue("$ms: grew ${now.size - before.size}", kotlin.math.abs(now.size - before.size) <= grow)
            }
            last = now
            ms += 1_000f / 60
        }
    }

    @Test fun theStarComesOutOfTheLightWaitsAndLandsInItsPlace() {
        assertNull(star(0f))
        val waiting = star(1_150f)!!
        assertEquals(up.x, waiting.at.x, 1f)
        assertEquals(390f, waiting.size, 4f)
        // it faces the child while it waits, and again as it arrives
        assertEquals(0f, waiting.turns, .01f)
        val last = star(StarShow.LAND - .1f)!!
        assertEquals(home.x, last.at.x, 2f)
        assertEquals(home.y, last.at.y, 2f)
        assertEquals(54f, last.size, 2f)
        assertEquals(1f, last.turns, .01f)
        assertNull(star(StarShow.LAND.toFloat()))
        assertSmooth(0, StarShow.LAND, step = 75f, grow = 60f, ::star)
    }

    @Test fun theLightCrossesTheWholeStageOnce() {
        assertEquals(0f, StarShow.reveal(0f), 0f)
        assertEquals(1f, StarShow.reveal(StarShow.LAND.toFloat()), 0f)
        assertEquals(0f, BadgeShow.reveal(BadgeShow.MEET.toFloat()), 0f)
        assertEquals(1f, BadgeShow.reveal(BadgeShow.MS.toFloat()), 0f)
        for (ms in 0..StarShow.MS) assertTrue(StarShow.reveal(ms + 1f) >= StarShow.reveal(ms.toFloat()))
    }

    @Test fun everythingIsStillWhenTheShowIsOver() {
        assertEquals(1f, StarShow.bump(StarShow.MS.toFloat()), .001f)
        assertEquals(1f, StarShow.ring(StarShow.MS.toFloat()), 0f)
        assertTrue(StarShow.glints(StarShow.MS.toFloat(), up, 390f, 40f).isEmpty())
        assertNull(badge(BadgeShow.MS.toFloat()))
        assertEquals(0f, BadgeShow.glow(BadgeShow.MS.toFloat()), .001f)
        assertTrue(BadgeShow.landing(BadgeShow.MS.toFloat(), hands, 400f, 40f).isEmpty())
    }

    @Test fun theNewHeartFillsFromEmptyToFullBeforeTheFriendGoesToItsPlace() {
        assertEquals(0f, HeartShow.fill(0f), 0f)
        assertEquals(1f, HeartShow.swell(0f), 0f)
        assertEquals(1f, HeartShow.fill(HeartShow.FULL.toFloat()), 0f)
        for (ms in 0..HeartShow.MS) assertTrue(HeartShow.fill(ms + 1f) >= HeartShow.fill(ms.toFloat()))
        // it changes size without a jump, and is at rest while it is carried
        var last = 1f
        for (ms in 0..HeartShow.MS step 16) HeartShow.swell(ms.toFloat()).let {
            assertTrue("$ms: $it", it in .85f..1.35f && kotlin.math.abs(it - last) < .08f)
            if (HeartShow.back(ms.toFloat()) > 0f) assertEquals(1f, it, .001f)
            last = it
        }
    }

    @Test fun theFriendStartsAloneInTheBookAndEndsInItsPlaceThere() {
        assertEquals(0f, HeartShow.back(HeartShow.FULL.toFloat()), 0f)
        assertEquals(1f, HeartShow.words(HeartShow.FULL.toFloat()), 0f)
        assertEquals(0f, HeartShow.rest(HeartShow.FULL.toFloat()), 0f)
        val end = HeartShow.LAND.toFloat()
        assertEquals(1f, HeartShow.back(end), 0f)
        assertEquals(0f, HeartShow.words(end), 0f)
        assertEquals(1f, HeartShow.rest(end), 0f)
        assertEquals(0f, HeartShow.hop(end), .001f)
        for (ms in 0..HeartShow.MS) assertTrue(HeartShow.back(ms + 1f) >= HeartShow.back(ms.toFloat()))
        // the next friend's hearts are not there yet while these go by
        for (ms in 0..HeartShow.MS) if (HeartShow.back(ms.toFloat()) < .83f) assertEquals("$ms", 0f, HeartShow.rest(ms.toFloat()), 0f)
    }

    @Test fun heartsRiseOnBothSidesOfTheFriendOnceTheHeartIsNearlyFull() {
        val stage = Rect(1_600f, 200f, 2_492f, 1_246f)
        fun rising(ms: Float) = HeartShow.rising(ms, stage, 84f)
        assertTrue(rising(HeartShow.FULL - 200f).isEmpty())
        assertTrue(rising(HeartShow.LAND.toFloat()).isEmpty())
        val all = (0..HeartShow.MS step 10).flatMap { rising(it.toFloat()) }
        assertTrue(all.any { it.at.x < stage.center.x } && all.any { it.at.x > stage.center.x })
        // beside the friend, never over its face, inside the stage, under the bubble and above the book
        for (h in all) {
            assertTrue(kotlin.math.abs(h.at.x - stage.center.x) > stage.width * .2f)
            assertTrue(h.at.x - h.size / 2 > stage.left && h.at.x + h.size / 2 < stage.right)
            assertTrue(h.at.y - h.size / 2 > stage.top + stage.height * .24f && h.at.y + h.size / 2 < stage.top + stage.height * .67f)
        }
    }

    @Test fun everyStarOfTheEpisodeMeetsInTheMiddleAsTheBadgeAppears() {
        for (count in 1..8) for (i in 0 until count) {
            fun at(ms: Float) = BadgeShow.star(ms, i, count, home, middle, 54f)
            val seen = (0 until BadgeShow.MEET).filter { at(it.toFloat()) != null }
            assertTrue("$i of $count", seen.isNotEmpty() && seen.first() > 0)
            assertNull(at(BadgeShow.MEET.toFloat()))
            val end = at(seen.last().toFloat())!!
            assertEquals(middle.x, end.at.x, 3f)
            assertEquals(middle.y, end.at.y, 3f)
        }
        // the last to leave arrives just as the badge is there
        assertNotNull(BadgeShow.star(BadgeShow.MEET - 1f, 4, 5, home, middle, 54f))
        assertNull(badge(BadgeShow.MEET - 1f))
        assertNotNull(badge(BadgeShow.MEET + 1f))
    }

    @Test fun theBadgeEndsWhereThePictureHasIt() {
        val held = badge(BadgeShow.LAND.toFloat())!!
        assertEquals(hands.x, held.at.x, .5f)
        assertEquals(hands.y, held.at.y, .5f)
        assertEquals(410f, held.size, 1f)
        assertEquals(0f, held.turns, .001f)
        assertSmooth(BadgeShow.MEET, BadgeShow.MS, step = 12f, grow = 100f, ::badge)
    }

    @Test fun theBadgesPlaceFollowsHowThePictureIsCut() {
        // the picture's own shape: straight from its pixels
        val whole = Hands.on(Size(1_536f, 1_024f), Friend.BANTE)
        assertEquals(815f, whole.at.x, .5f)
        assertEquals(656f, whole.at.y, .5f)
        // a wider stage cuts the top and bottom, a taller one the sides; the middle of the picture stays in the middle
        val wide = Hands.on(Size(3_072f, 1_024f), Friend.BANTE)
        assertEquals(1_536f + 47f * 2, wide.at.x, .5f)
        assertEquals(512f + 144f * 2, wide.at.y, .5f)
        val tall = Hands.on(Size(1_000f, 2_048f), Friend.BANTE)
        assertEquals(500f + 47f * 2, tall.at.x, .5f)
        for (f in Friend.entries) assertTrue(f.name, Hands.on(Size(1_952f, 1_290f), f).at.let { it.x in 900f..1_100f && it.y in 780f..900f })
    }

    @Test fun theOutlineComesOutOfTheBubbleAndOpensInTheMiddleOfTheStage() {
        val stage = Size(892f, 1_056f)
        val from = Offset(134f, 316f)
        val to = MeetShow.friendOn(stage)
        fun medal(ms: Float) = MeetShow.medal(ms, from, to, 340f)
        assertEquals(from, medal(0f)!!.at)
        assertEquals(0f, medal(0f)!!.alpha, 0f)
        // upright where the friend's own middle is as it opens, and gone before the friend speaks
        val opening = medal(MeetShow.OPEN.toFloat())!!
        assertEquals(to.x, opening.at.x, .5f)
        assertEquals(to.y, opening.at.y, .5f)
        assertEquals(0f, opening.turns, .001f)
        assertNull(medal(MeetShow.LAND.toFloat()))
        assertEquals(0f, MeetShow.glow(MeetShow.LAND.toFloat()), .001f)
        // whole on the stage and clear of the bubble at its top all along
        for (ms in 400..MeetShow.OPEN) medal(ms.toFloat())!!.let { assertTrue(it.at.y - it.size / 2 > 250f && it.at.x - it.size / 2 > 0f) }
        assertSmooth(0, MeetShow.OPEN + 220, step = 24f, grow = 45f, ::medal)
    }

    @Test fun theNewFriendShowsWhereTheOutlineWasAndNotTheOldOne() {
        val stage = Size(892f, 1_056f)
        val at = MeetShow.friendOn(stage)
        fun light(ms: Int) = reach(stage, at) * MeetShow.reveal(ms.toFloat())
        fun outline(ms: Int) = MeetShow.medal(ms.toFloat(), Offset(134f, 316f), at, 340f)
        // out of sight behind the outline at first
        assertTrue(light(MeetShow.OPEN) < outline(MeetShow.OPEN)!!.size / 2)
        // once it can be seen through, there is only the new friend behind it
        for (ms in MeetShow.OPEN..MeetShow.OPEN + 219) outline(ms)!!.let { if (it.alpha < .7f) assertTrue("$ms", light(ms) * (1f - FEATHER) >= it.size / 2) }
        for (ms in MeetShow.OPEN + 1..MeetShow.OPEN + 780) assertTrue(light(ms) >= light(ms - 1))
    }

    @Test fun theGlintsStayUnderTheBubble() {
        for (ms in 0..MeetShow.MS step 10) for (g in MeetShow.glints(ms.toFloat(), Size(892f, 1_056f), 340f, 60f)) assertTrue("$ms", g.at.y - g.size / 2 > 184f)
    }

    @Test fun theNewFriendIsThereBeforeItSpeaksAndItsCardComesAfter() {
        assertEquals(0f, MeetShow.reveal(MeetShow.OPEN - 1f), 0f)
        assertEquals(1f, MeetShow.dim(MeetShow.OPEN.toFloat()), 0f)
        assertEquals(0f, MeetShow.card(MeetShow.LAND.toFloat()), .001f)
        val end = MeetShow.MS.toFloat()
        assertEquals(1f, MeetShow.reveal(end), 0f)
        assertEquals(1f, MeetShow.card(end), .001f)
        assertEquals(1f, MeetShow.face(end), .001f)
        assertTrue(MeetShow.glints(end, Size(892f, 1_056f), 340f, 60f).isEmpty())
    }
}
