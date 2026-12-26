package com.parlourcards.engine

import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

data class GoFishState(
    val pond: List<PlayingCard>,
    val playerOneHand: List<PlayingCard>,
    val playerTwoHand: List<PlayingCard>,
    val playerOneBooks: List<Rank> = emptyList(),
    val playerTwoBooks: List<Rank> = emptyList(),
    val turn: CardSeat = CardSeat.PLAYER_ONE,
    val lastAskedRank: Rank? = null,
    val lastAskSucceeded: Boolean? = null,
    val lastAskCount: Int = 0,
    val knownPlayerOneRanks: Set<Rank> = emptySet(), // Ranks P1 recently asked for (AI memory)
    val hintRank: Rank? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Tap any card in your hand to ask for that rank!"
) {
    fun handFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOneHand else playerTwoHand
}

data class GoFishStep(
    val state: GoFishState,
    val gotMatch: Boolean = false,
    val drewWish: Boolean = false,
    val completedBooks: List<Rank> = emptyList()
)

object GoFishEngine {
    fun initialState(random: Random = Random.Default): GoFishState {
        val deck = DeckFactory.standardDeck(random).toMutableList()
        val rawP1 = deck.take(7)
        repeat(7) { deck.removeAt(0) }
        val rawP2 = deck.take(7)
        repeat(7) { deck.removeAt(0) }

        val (p1Hand, p1Books) = extractBooks(rawP1)
        val (p2Hand, p2Books) = extractBooks(rawP2)

        return GoFishState(
            pond = deck,
            playerOneHand = DeckFactory.sortByRankThenSuit(p1Hand),
            playerTwoHand = DeckFactory.sortByRankThenSuit(p2Hand),
            playerOneBooks = p1Books,
            playerTwoBooks = p2Books,
            turn = CardSeat.PLAYER_ONE,
            statusNote = "Tap a rank in your hand to fish from your opponent."
        )
    }

    fun legalRanks(state: GoFishState, seat: CardSeat = state.turn): List<Rank> =
        state.handFor(seat).map { it.rank }.distinct()

    fun askForRank(state: GoFishState, rank: Rank, passAndPlay: Boolean = false): GoFishStep {
        if (state.outcome != MatchOutcome.ONGOING) return GoFishStep(state)
        val asker = state.turn
        val defender = asker.other()
        val askerHand = state.handFor(asker)
        if (askerHand.none { it.rank == rank }) return GoFishStep(state)

        val defenderHand = state.handFor(defender)
        val matching = defenderHand.filter { it.rank == rank }
        var pond = state.pond
        var knownP1 = state.knownPlayerOneRanks
        if (asker == CardSeat.PLAYER_ONE) {
            knownP1 = knownP1 + rank
        } else {
            knownP1 = knownP1 - rank
        }

        if (matching.isNotEmpty()) {
            val combinedAsker = askerHand + matching
            val remainingDefender = defenderHand.filterNot { it.rank == rank }
            val (afterBookAsker, newBooks) = extractBooks(combinedAsker)
            if (newBooks.isNotEmpty()) knownP1 = knownP1 - newBooks.toSet()

            var finalAsker = DeckFactory.sortByRankThenSuit(afterBookAsker)
            var finalDefender = DeckFactory.sortByRankThenSuit(remainingDefender)

            // Refill empty hand if pond still has cards
            if (finalAsker.isEmpty() && pond.isNotEmpty()) {
                finalAsker = listOf(pond.first())
                pond = pond.drop(1)
            }
            if (finalDefender.isEmpty() && pond.isNotEmpty()) {
                finalDefender = listOf(pond.first())
                pond = pond.drop(1)
            }

            val p1Hand = if (asker == CardSeat.PLAYER_ONE) finalAsker else finalDefender
            val p2Hand = if (asker == CardSeat.PLAYER_TWO) finalAsker else finalDefender
            val p1Books = if (asker == CardSeat.PLAYER_ONE) state.playerOneBooks + newBooks else state.playerOneBooks
            val p2Books = if (asker == CardSeat.PLAYER_TWO) state.playerTwoBooks + newBooks else state.playerTwoBooks

            val outcome = evaluateOutcome(pond, p1Hand, p2Hand, p1Books, p2Books)
            val nextTurn = when {
                outcome != MatchOutcome.ONGOING -> asker
                finalAsker.isNotEmpty() -> asker // Go again!
                else -> defender
            }
            val bookNote = if (newBooks.isNotEmpty()) " Completed Book of ${newBooks.joinToString { it.label }}s!" else ""
            val who = asker.subjectLabel(passAndPlay)
            val goAgain = if (outcome == MatchOutcome.ONGOING && nextTurn == asker) " Go again!" else ""
            val note = "$who claimed ${matching.size} × ${rank.label}!$bookNote$goAgain"

            return GoFishStep(
                state = state.copy(
                    pond = pond,
                    playerOneHand = p1Hand,
                    playerTwoHand = p2Hand,
                    playerOneBooks = p1Books,
                    playerTwoBooks = p2Books,
                    turn = nextTurn,
                    lastAskedRank = rank,
                    lastAskSucceeded = true,
                    lastAskCount = matching.size,
                    knownPlayerOneRanks = knownP1,
                    hintRank = null,
                    outcome = outcome,
                    statusNote = note
                ),
                gotMatch = true,
                completedBooks = newBooks
            )
        } else {
            // Go Fish! Draw 1 from pond if available
            var drewWish = false
            var combinedAsker = askerHand
            if (pond.isNotEmpty()) {
                val drawn = pond.first()
                pond = pond.drop(1)
                combinedAsker = askerHand + drawn
                drewWish = drawn.rank == rank
            }

            val (afterBookAsker, newBooks) = extractBooks(combinedAsker)
            if (newBooks.isNotEmpty()) knownP1 = knownP1 - newBooks.toSet()

            var finalAsker = DeckFactory.sortByRankThenSuit(afterBookAsker)
            var finalDefender = DeckFactory.sortByRankThenSuit(defenderHand)

            if (finalAsker.isEmpty() && pond.isNotEmpty()) {
                finalAsker = listOf(pond.first())
                pond = pond.drop(1)
            }
            if (finalDefender.isEmpty() && pond.isNotEmpty()) {
                finalDefender = listOf(pond.first())
                pond = pond.drop(1)
            }

            val p1Hand = if (asker == CardSeat.PLAYER_ONE) finalAsker else finalDefender
            val p2Hand = if (asker == CardSeat.PLAYER_TWO) finalAsker else finalDefender
            val p1Books = if (asker == CardSeat.PLAYER_ONE) state.playerOneBooks + newBooks else state.playerOneBooks
            val p2Books = if (asker == CardSeat.PLAYER_TWO) state.playerTwoBooks + newBooks else state.playerTwoBooks

            val outcome = evaluateOutcome(pond, p1Hand, p2Hand, p1Books, p2Books)
            val nextTurn = when {
                outcome != MatchOutcome.ONGOING -> asker
                drewWish && finalAsker.isNotEmpty() -> asker
                finalDefender.isNotEmpty() -> defender
                else -> asker
            }
            val who = asker.subjectLabel(passAndPlay)
            val bookNote = if (newBooks.isNotEmpty()) " Book of ${newBooks.joinToString { it.label }}s!" else ""
            val note = when {
                drewWish -> "Go Fish! $who fished a ${rank.label} from the pond!$bookNote Bonus turn!"
                else -> "Go Fish! No ${rank.label}s — $who drew from the pond.$bookNote"
            }

            return GoFishStep(
                state = state.copy(
                    pond = pond,
                    playerOneHand = p1Hand,
                    playerTwoHand = p2Hand,
                    playerOneBooks = p1Books,
                    playerTwoBooks = p2Books,
                    turn = nextTurn,
                    lastAskedRank = rank,
                    lastAskSucceeded = false,
                    lastAskCount = 0,
                    knownPlayerOneRanks = knownP1,
                    hintRank = null,
                    outcome = outcome,
                    statusNote = note
                ),
                gotMatch = false,
                drewWish = drewWish,
                completedBooks = newBooks
            )
        }
    }

    fun chooseBestRank(
        state: GoFishState,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): Rank? {
        val hand = state.handFor(state.turn)
        if (hand.isEmpty()) return null
        val counts = hand.groupingBy { it.rank }.eachCount()
        val available = counts.keys.toList()

        if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.55f) {
            return available.random(random)
        }

        // If AI is PLAYER_TWO and knows ranks PLAYER_ONE recently asked for, raid them!
        if (state.turn == CardSeat.PLAYER_TWO) {
            val memoryOverlap = available.filter { it in state.knownPlayerOneRanks }
            if (memoryOverlap.isNotEmpty() && (difficulty == Difficulty.MASTER || random.nextFloat() < 0.72f)) {
                return memoryOverlap.maxByOrNull { counts[it] ?: 0 }
            }
        }

        // Otherwise ask for a rank we hold the most copies of (closest to completing a Book!)
        val maxCount = counts.values.maxOrNull() ?: 1
        val topRanks = available.filter { (counts[it] ?: 0) == maxCount }
        return topRanks.random(random)
    }

    private fun extractBooks(cards: List<PlayingCard>): Pair<List<PlayingCard>, List<Rank>> {
        val grouped = cards.groupBy { it.rank }
        val completed = grouped.filterValues { it.size == 4 }.keys.sortedBy { it.pipValue }
        val remaining = cards.filterNot { it.rank in completed }
        return remaining to completed
    }

    private fun evaluateOutcome(
        pond: List<PlayingCard>,
        p1Hand: List<PlayingCard>,
        p2Hand: List<PlayingCard>,
        p1Books: List<Rank>,
        p2Books: List<Rank>
    ): MatchOutcome {
        val totalBooks = p1Books.size + p2Books.size
        if (totalBooks < 13 && (p1Hand.isNotEmpty() || p2Hand.isNotEmpty() || pond.isNotEmpty())) {
            // Still cards to play if at least one player has a card
            if (p1Hand.isNotEmpty() && p2Hand.isNotEmpty()) return MatchOutcome.ONGOING
            if (pond.isNotEmpty()) return MatchOutcome.ONGOING
        }
        return when {
            p1Books.size > p2Books.size -> MatchOutcome.PLAYER_ONE_WIN
            p2Books.size > p1Books.size -> MatchOutcome.PLAYER_TWO_WIN
            else -> MatchOutcome.DRAW
        }
    }
}
