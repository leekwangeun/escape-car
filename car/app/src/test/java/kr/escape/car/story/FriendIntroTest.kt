package kr.escape.car.story

import kr.escape.car.engine.Book
import kr.escape.car.engine.Friend
import kr.escape.car.voice.VoiceCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FriendIntroTest {
    @Test
    fun aNewFriendShowsItselfItsHeartsAndTheRareFriendsToMeet() {
        val cards = FriendIntro.cards(Friend.PAPPI, Book(), emptyList())
        assertEquals(FriendIntro.Card.Me(Friend.PAPPI), cards[0])
        assertEquals(FriendIntro.Card.Hearts(Friend.PAPPI, 0, canMeet = true), cards[1])
        assertEquals(FriendIntro.Card.Mystery(Friend.RARE), cards[2])
        assertEquals(listOf(FriendIntro.HEARTS), cards[1].lines)
    }

    @Test
    fun theCarsButtonsComeFirstEachWithItsOwnLine() {
        val card = FriendIntro.cards(Friend.PAPPI, Book(), CarKey.entries)[0] as FriendIntro.Card.Buttons
        assertEquals(CarKey.entries.size + 1, card.lines.size)
        assertEquals(null, card.at(0))
        for ((i, key) in CarKey.entries.withIndex()) {
            assertEquals(key, card.at(i + 1))
            assertEquals(key.line, card.lines[i + 1])
        }
    }

    @Test
    fun aFriendThatOpenedItsRareFriendNoLongerPromisesOne() {
        val book = Book(hearts = mapOf(Friend.BANTE to 5), opened = mapOf(Friend.IO to Friend.BANTE))
        val hearts = FriendIntro.cards(Friend.BANTE, book, emptyList())[1] as FriendIntro.Card.Hearts
        assertFalse(hearts.canMeet)
        assertEquals(emptyList<String>(), hearts.lines)
        assertEquals(FriendIntro.Card.Mystery(listOf(Friend.SSOLRANG, Friend.CASPIN)), FriendIntro.cards(Friend.BANTE, book, emptyList())[2])
    }

    @Test
    fun withEveryRareFriendOpenThereIsNoMysteryCard() {
        val book = Book(opened = mapOf(Friend.IO to Friend.BANTE, Friend.SSOLRANG to Friend.RIA, Friend.CASPIN to Friend.POTTO))
        val cards = FriendIntro.cards(Friend.CASPIN, book, emptyList())
        assertEquals(2, cards.size)
        assertFalse((cards[1] as FriendIntro.Card.Hearts).canMeet)
    }

    @Test
    fun theCarItLooksLikeTakesTheRightParticle() {
        assertEquals("투싼을 닮은 거북이", FriendIntro.looksLike(Friend.TUBUGI))
        assertEquals("아반떼를 닮은 강아지", FriendIntro.looksLike(Friend.BANTE))
        assertEquals("아이오닉을 닮은 여우", FriendIntro.looksLike(Friend.IO))
    }

    @Test
    fun everyFriendSaysItsOwnNameAndCar() {
        for (f in Friend.entries) {
            val line = FriendIntro.about(f)
            assertTrue(line, line.contains(f.label) && line.contains(f.car) && line.contains(f.animal))
        }
    }

    @Test
    fun everyLineOfTheCardsShipsRecordedAndNothingElseDoes() {
        val names = FriendIntro.RECORDINGS.keys.map { "$it.wav" }.toSet()
        val shipped = File("src/main/assets/voice").listFiles().orEmpty().map { it.name }.toSet()
        assertEquals(names, shipped)
        val said = Friend.entries.flatMap { FriendIntro.cards(it, Book(), CarKey.entries) }.flatMap { it.lines }.toSet()
        assertEquals(said, FriendIntro.ALL.toSet())
    }
}
