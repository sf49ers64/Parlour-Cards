package com.parlourcards.engine

import kotlin.random.Random

enum class Suit(
    val symbol: String,
    val displayName: String,
    val isRed: Boolean,
    val sortOrder: Int
) {
    CLUBS("♣", "Clubs", false, 0),
    DIAMONDS("♦", "Diamonds", true, 1),
    SPADES("♠", "Spades", false, 2),
    HEARTS("♥", "Hearts", true, 3)
}

enum class Rank(
    val label: String,
    val pipValue: Int,
    val spadesOrder: Int,
    val ginValue: Int,
    val cribbageValue: Int
) {
    ACE("A", 1, 14, 1, 1),
    TWO("2", 2, 2, 2, 2),
    THREE("3", 3, 3, 3, 3),
    FOUR("4", 4, 4, 4, 4),
    FIVE("5", 5, 5, 5, 5),
    SIX("6", 6, 6, 6, 6),
    SEVEN("7", 7, 7, 7, 7),
    EIGHT("8", 8, 8, 8, 8),
    NINE("9", 9, 9, 9, 9),
    TEN("10", 10, 10, 10, 10),
    JACK("J", 11, 11, 10, 10),
    QUEEN("Q", 12, 12, 10, 10),
    KING("K", 13, 13, 10, 10)
}

data class PlayingCard(
    val suit: Suit,
    val rank: Rank
) {
    val id: String get() = "${rank.label}_${suit.name}"
    val shortLabel: String get() = "${rank.label}${suit.symbol}"
    override fun toString(): String = shortLabel
}

enum class CardSeat {
    PLAYER_ONE,
    PLAYER_TWO;

    fun other(): CardSeat = if (this == PLAYER_ONE) PLAYER_TWO else PLAYER_ONE

    fun subjectLabel(passAndPlay: Boolean): String = when {
        !passAndPlay && this == PLAYER_ONE -> "You"
        !passAndPlay -> "Rival"
        this == PLAYER_ONE -> "Player 1"
        else -> "Player 2"
    }

    fun possessiveLabel(passAndPlay: Boolean): String = when {
        !passAndPlay && this == PLAYER_ONE -> "Your"
        !passAndPlay -> "Rival's"
        this == PLAYER_ONE -> "Player 1's"
        else -> "Player 2's"
    }

    fun verb(passAndPlay: Boolean, secondPerson: String, thirdPerson: String): String =
        if (!passAndPlay && this == PLAYER_ONE) secondPerson else thirdPerson
}

object DeckFactory {
    fun standardDeck(random: Random = Random.Default): List<PlayingCard> {
        val cards = ArrayList<PlayingCard>(52)
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                cards.add(PlayingCard(suit, rank))
            }
        }
        cards.shuffle(random)
        return cards
    }

    fun sortBySuitThenRank(cards: List<PlayingCard>, aceHigh: Boolean = false): List<PlayingCard> =
        cards.sortedWith(
            compareBy<PlayingCard> { it.suit.sortOrder }
                .thenBy { if (aceHigh) it.rank.spadesOrder else it.rank.pipValue }
        )

    fun sortByRankThenSuit(cards: List<PlayingCard>): List<PlayingCard> =
        cards.sortedWith(
            compareBy<PlayingCard> { it.rank.pipValue }
                .thenBy { it.suit.sortOrder }
        )
}
