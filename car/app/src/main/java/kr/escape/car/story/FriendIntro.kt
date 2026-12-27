package kr.escape.car.story

import kr.escape.car.engine.Book
import kr.escape.car.engine.Friend

/**
 * What the friend shows and says while its story is being written (about a minute): the car's buttons the puzzles use,
 * then itself, its hearts, and the rare friends still to meet. Every line is recorded once and
 * shipped in assets/voice, so it plays at once even while the server is busy writing, or with no server at all.
 */
object FriendIntro {
    /** One card on the waiting screen, with what the friend says for it, one line after another (none: nothing said). */
    sealed interface Card {
        val lines: List<String>

        /** The car's buttons: a word before them, then a line for each of [keys] in turn. */
        data class Buttons(val keys: List<CarKey>) : Card {
            override val lines: List<String> get() = listOf(BUTTONS) + keys.map { it.line }

            /** The button the [step]-th line is about; null for the word before them. */
            fun at(step: Int): CarKey? = keys.getOrNull(step - 1)
        }

        data class Me(val friend: Friend) : Card {
            override val lines: List<String> get() = listOf(about(friend))
        }

        /** [canMeet]: more hearts open a rare friend (a base friend that has not opened one yet, while one is left). */
        data class Hearts(val friend: Friend, val hearts: Int, val canMeet: Boolean) : Card {
            override val lines: List<String> get() = if (canMeet) listOf(HEARTS) else emptyList()
        }

        data class Mystery(val friends: List<Friend>) : Card {
            override val lines: List<String> get() = listOf(MYSTERY)
        }
    }

    /** The child looks for the real buttons and leaves them be: one pressed now could already answer a puzzle to come. */
    const val BUTTONS = "탐험에서 쓸 차 버튼을 알려 줄게. 누르지 말고 눈으로 찾아봐!"
    const val HEARTS = "하트를 다섯 개 모으면 새로운 친구를 만날 수 있어!"
    const val MYSTERY = "아직 만나지 못한 친구가 있어. 누구일까?"

    /** The friend telling the child about itself, in its own words. */
    fun about(f: Friend): String = when (f) {
        Friend.BANTE -> "나는 아반떼를 닮은 강아지 반테야. 처음 해 보는 일도 용기 내서 먼저 해 봐."
        Friend.KONYANG -> "나는 코나를 닮은 고양이 코냥이야. 작은 것도 놓치지 않고 꼼꼼히 살펴봐."
        Friend.RIA -> "나는 스타리아를 닮은 토끼 리아야. 새롭고 재미있는 생각을 잘 떠올려."
        Friend.TUBUGI -> "나는 투싼을 닮은 거북이 투부기야. 어려워도 포기하지 않고 끝까지 해."
        Friend.PAPPI -> "나는 파비스를 닮은 뱁새 파삐야. 친구들과 힘을 모으는 걸 제일 좋아해."
        Friend.POTTO -> "나는 포터를 닮은 판다 포또야. 맛있는 간식이 생기면 친구들과 꼭 나눠 먹어."
        Friend.IO -> "나는 아이오닉을 닮은 여우 이오야. 막힐 때면 재치 있는 생각으로 길을 찾아."
        Friend.SSOLRANG -> "나는 쏠라티를 닮은 호랑이 쏠랑이야. 앞장서서 친구들을 따뜻하게 챙겨."
        Friend.CASPIN -> "나는 캐스퍼를 닮은 상어 캐스핀이야. 나랑 다르게 생긴 친구와도 금방 친해져."
    }

    /** "아반떼를 닮은 강아지", shown under the friend's name. */
    fun looksLike(f: Friend): String = "${Lines.objectOf(f.car)} 닮은 ${f.animal}"

    /**
     * The cards in the order they are shown: the car's buttons ([keys]), the friend, its hearts, then the rare friends
     * still locked (if any).
     */
    fun cards(f: Friend, book: Book, keys: List<CarKey>): List<Card> = buildList {
        if (keys.isNotEmpty()) add(Card.Buttons(keys))
        add(Card.Me(f))
        add(Card.Hearts(f, book.hearts(f), canMeet = !f.rare && f !in book.opened.values && book.nextRare != null))
        val locked = Friend.RARE.filter { it !in book.opened }
        if (locked.isNotEmpty()) add(Card.Mystery(locked))
    }

    /**
     * The recordings shipped with the app (assets/voice/<name>.wav), each with the line it says. They are named by
     * button and friend, not by the voice cache's key, so the app works the key out when it copies them in; a line changed here
     * needs its recording made again.
     */
    val RECORDINGS: Map<String, String>
        get() = mapOf("button_all" to BUTTONS) + CarKey.entries.associate { "button_${it.name.lowercase()}" to it.line } +
            Friend.entries.associate { "intro_${it.name.lowercase()}" to about(it) } +
            mapOf("intro_hearts" to HEARTS, "intro_mystery" to MYSTERY)

    /** Every line a card can say. */
    val ALL: List<String> get() = RECORDINGS.values.toList()
}
