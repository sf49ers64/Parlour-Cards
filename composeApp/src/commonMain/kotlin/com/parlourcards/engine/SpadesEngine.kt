package com.parlourcards.engine

import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

enum class SpadesPhase {
    BIDDING,
    PLAYING,
    TRICK_COMPLETE
}

data class TrickPlay(
    val seat: CardSeat,
    val card: PlayingCard
)

data class SpadesState(
    val playerOneHand: List<PlayingCard>,
    val playerTwoHand: List<PlayingCard>,
    val phase: SpadesPhase = SpadesPhase.BIDDING,
    val turn: CardSeat = CardSeat.PLAYER_ONE,
    val playerOneBid: Int? = null,
    val playerTwoBid: Int? = null,
    val playerOneTricks: Int = 0,
    val playerTwoTricks: Int = 0,
    val currentTrick: List<TrickPlay> = emptyList(),
    val pendingTrickWinner: CardSeat? = null,
    val spadesBroken: Boolean = false,
    val playerOneScore: Int = 0,
    val playerTwoScore: Int = 0,
    val hintCardId: String? = null,
    val hintBid: Int? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Inspect your 13 cards and bid how many tricks you'll win."
) {
    fun handFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOneHand else playerTwoHand
    val leadSuit: Suit? get() = currentTrick.firstOrNull()?.card?.suit
}

data class SpadesStep(
    val state: SpadesState,
    val brokeSpades: Boolean = false,
    val trickCompleted: Boolean = false,
    val wonTrickBy: CardSeat? = null
)

object SpadesEngine {
    fun initialState(random: Random = Random.Default): SpadesState {
        val deck = DeckFactory.standardDeck(random)
        val p1 = DeckFactory.sortBySuitThenRank(deck.subList(0, 13), aceHigh = true)
        val p2 = DeckFactory.sortBySuitThenRank(deck.subList(13, 26), aceHigh = true)
        return SpadesState(
            playerOneHand = p1,
            playerTwoHand = p2,
            phase = SpadesPhase.BIDDING,
            turn = CardSeat.PLAYER_ONE,
            statusNote = "Spades are trump! Bid how many of the 13 tricks you expect to claim."
        )
    }

    fun submitBid(state: SpadesState, bid: Int, passAndPlay: Boolean = false): SpadesState {
        if (state.phase != SpadesPhase.BIDDING || state.outcome != MatchOutcome.ONGOING) return state
        val clamped = bid.coerceIn(1, 13)
        return if (state.turn == CardSeat.PLAYER_ONE) {
            val bothBid = state.playerTwoBid != null
            val p1Name = CardSeat.PLAYER_ONE.subjectLabel(passAndPlay)
            val waitFor = if (passAndPlay) "Player 2's" else "opponent's"
            state.copy(
                playerOneBid = clamped,
                phase = if (bothBid) SpadesPhase.PLAYING else SpadesPhase.BIDDING,
                turn = if (bothBid) CardSeat.PLAYER_ONE else CardSeat.PLAYER_TWO,
                hintBid = null,
                statusNote = if (bothBid) "Bidding complete — lead the first trick!" else "$p1Name bid $clamped tricks. Waiting for $waitFor bid..."
            )
        } else {
            val bothBid = state.playerOneBid != null
            val p2Name = if (passAndPlay) "Player 2" else "Opponent"
            val p1Poss = CardSeat.PLAYER_ONE.possessiveLabel(passAndPlay)
            state.copy(
                playerTwoBid = clamped,
                phase = if (bothBid) SpadesPhase.PLAYING else SpadesPhase.BIDDING,
                turn = CardSeat.PLAYER_ONE,
                hintBid = null,
                statusNote = if (bothBid) "Bids locked (${state.playerOneBid} vs $clamped). Lead a non-Spade to open!" else "$p2Name bid $clamped tricks. $p1Poss bid!"
            )
        }
    }

    fun legalCards(state: SpadesState, seat: CardSeat = state.turn): List<PlayingCard> {
        if (state.phase != SpadesPhase.PLAYING || state.outcome != MatchOutcome.ONGOING) return emptyList()
        val hand = state.handFor(seat)
        if (hand.isEmpty()) return emptyList()

        val lead = state.leadSuit
        if (lead != null) {
            val matching = hand.filter { it.suit == lead }
            return matching.ifEmpty { hand }
        }
        // Leading a trick: cannot lead Spades unless broken or holding only Spades
        if (!state.spadesBroken) {
            val nonSpades = hand.filter { it.suit != Suit.SPADES }
            if (nonSpades.isNotEmpty()) return nonSpades
        }
        return hand
    }

    fun playCard(state: SpadesState, card: PlayingCard, passAndPlay: Boolean = false): SpadesStep {
        if (state.phase != SpadesPhase.PLAYING || state.outcome != MatchOutcome.ONGOING) return SpadesStep(state)
        val legal = legalCards(state)
        if (card !in legal) return SpadesStep(state)

        val seat = state.turn
        val nextHand = state.handFor(seat).filterNot { it.id == card.id }
        val p1Hand = if (seat == CardSeat.PLAYER_ONE) nextHand else state.playerOneHand
        val p2Hand = if (seat == CardSeat.PLAYER_TWO) nextHand else state.playerTwoHand
        val brokeNow = !state.spadesBroken && card.suit == Suit.SPADES
        val nextBroken = state.spadesBroken || card.suit == Suit.SPADES
        val nextTrick = state.currentTrick + TrickPlay(seat, card)

        if (nextTrick.size < 2) {
            return SpadesStep(
                state = state.copy(
                    playerOneHand = p1Hand,
                    playerTwoHand = p2Hand,
                    currentTrick = nextTrick,
                    spadesBroken = nextBroken,
                    turn = seat.other(),
                    hintCardId = null,
                    statusNote = "${seat.subjectLabel(passAndPlay)} led ${card.shortLabel}. Follow ${card.suit.symbol} if able."
                ),
                brokeSpades = brokeNow
            )
        }

        // Both players played -> determine winner, pause briefly in TRICK_COMPLETE so UI shows both cards
        val first = nextTrick[0]
        val second = nextTrick[1]
        val winner = determineTrickWinner(first, second)
        val winName = "${winner.subjectLabel(passAndPlay)} ${winner.verb(passAndPlay, "take", "takes")}"
        val trumpTag = if (second.card.suit == Suit.SPADES && first.card.suit != Suit.SPADES) " with a trump Spade!" else " the trick!"
        return SpadesStep(
            state = state.copy(
                playerOneHand = p1Hand,
                playerTwoHand = p2Hand,
                currentTrick = nextTrick,
                pendingTrickWinner = winner,
                phase = SpadesPhase.TRICK_COMPLETE,
                spadesBroken = nextBroken,
                hintCardId = null,
                statusNote = "$winName ${first.card.shortLabel} / ${second.card.shortLabel}$trumpTag"
            ),
            brokeSpades = brokeNow,
            trickCompleted = true,
            wonTrickBy = winner
        )
    }

    fun sweepCompletedTrick(state: SpadesState, passAndPlay: Boolean = false): SpadesState {
        if (state.phase != SpadesPhase.TRICK_COMPLETE) return state
        val winner = state.pendingTrickWinner ?: return state
        val p1Tricks = state.playerOneTricks + if (winner == CardSeat.PLAYER_ONE) 1 else 0
        val p2Tricks = state.playerTwoTricks + if (winner == CardSeat.PLAYER_TWO) 1 else 0

        if (state.playerOneHand.isEmpty() && state.playerTwoHand.isEmpty()) {
            val bid1 = state.playerOneBid ?: 1
            val bid2 = state.playerTwoBid ?: 1
            val score1 = scoreBid(bid1, p1Tricks)
            val score2 = scoreBid(bid2, p2Tricks)
            val outcome = when {
                score1 > score2 -> MatchOutcome.PLAYER_ONE_WIN
                score2 > score1 -> MatchOutcome.PLAYER_TWO_WIN
                p1Tricks > p2Tricks -> MatchOutcome.PLAYER_ONE_WIN
                p2Tricks > p1Tricks -> MatchOutcome.PLAYER_TWO_WIN
                else -> MatchOutcome.DRAW
            }
            return state.copy(
                playerOneTricks = p1Tricks,
                playerTwoTricks = p2Tricks,
                playerOneScore = score1,
                playerTwoScore = score2,
                currentTrick = emptyList(),
                pendingTrickWinner = null,
                phase = SpadesPhase.PLAYING,
                outcome = outcome,
                statusNote = "Hand complete! Score: $score1 (won $p1Tricks/$bid1) vs $score2 (won $p2Tricks/$bid2)."
            )
        }

        val leadLabel = if (!passAndPlay && winner == CardSeat.PLAYER_ONE) {
            "Your lead!"
        } else {
            "${winner.subjectLabel(passAndPlay)} leads next trick."
        }
        return state.copy(
            playerOneTricks = p1Tricks,
            playerTwoTricks = p2Tricks,
            currentTrick = emptyList(),
            pendingTrickWinner = null,
            phase = SpadesPhase.PLAYING,
            turn = winner,
            statusNote = leadLabel
        )
    }

    fun scoreBid(bid: Int, tricksWon: Int): Int =
        if (tricksWon >= bid) bid * 10 + (tricksWon - bid) else -bid * 10

    fun estimateBid(hand: List<PlayingCard>, difficulty: Difficulty, random: Random = Random.Default): Int {
        var est = 0.0
        val spades = hand.filter { it.suit == Suit.SPADES }
        for (c in spades) {
            when (c.rank) {
                Rank.ACE -> est += 1.0
                Rank.KING -> est += 0.9
                Rank.QUEEN -> est += 0.75
                Rank.JACK -> est += 0.55
                else -> if (spades.size >= 4) est += 0.45 else est += 0.2
            }
        }
        for (suit in Suit.entries.filter { it != Suit.SPADES }) {
            val cards = hand.filter { it.suit == suit }
            if (cards.any { it.rank == Rank.ACE }) est += 0.9
            if (cards.any { it.rank == Rank.KING } && cards.size >= 2) est += 0.55
            if (cards.size == 1 && spades.size >= 2) est += 0.45 // singleton ruffing potential
        }
        val noise = when (difficulty) {
            Difficulty.NOVICE -> random.nextInt(-1, 2)
            Difficulty.CLUB -> 0
            Difficulty.MASTER -> 0
        }
        return (est.toInt() + noise).coerceIn(2, 10)
    }

    fun chooseBestCard(
        state: SpadesState,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): PlayingCard? {
        val legal = legalCards(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()
        if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.35f) {
            return legal.random(random)
        }

        val myBid = if (state.turn == CardSeat.PLAYER_ONE) (state.playerOneBid ?: 5) else (state.playerTwoBid ?: 5)
        val myTricks = if (state.turn == CardSeat.PLAYER_ONE) state.playerOneTricks else state.playerTwoTricks
        val wantToWin = myTricks < myBid

        val lead = state.currentTrick.firstOrNull()?.card
        if (lead != null) {
            // Following!
            val winningCards = legal.filter { beats(it, lead) }
            val losingCards = legal.filterNot { beats(it, lead) }

            return if (wantToWin) {
                if (winningCards.isNotEmpty()) {
                    // Win as cheaply as possible (prefer non-spades over spades if both win)
                    winningCards.minWith(
                        compareBy<PlayingCard> { it.suit == Suit.SPADES }
                            .thenBy { it.rank.spadesOrder }
                    )
                } else {
                    // Can't win -> slough lowest non-spade
                    losingCards.minWith(
                        compareBy<PlayingCard> { it.suit == Suit.SPADES }
                            .thenBy { it.rank.spadesOrder }
                    )
                }
            } else {
                // Already met bid -> try to duck!
                if (losingCards.isNotEmpty()) {
                    losingCards.maxWith(
                        compareBy<PlayingCard> { it.suit != Suit.SPADES }
                            .thenBy { it.rank.spadesOrder }
                    )
                } else {
                    winningCards.minBy { it.rank.spadesOrder }
                }
            }
        } else {
            // Leading!
            return if (wantToWin) {
                // Lead high non-spades winners first, or draw out trumps if strong
                val acesOrKings = legal.filter { it.suit != Suit.SPADES && it.rank.spadesOrder >= 13 }
                if (acesOrKings.isNotEmpty()) acesOrKings.maxBy { it.rank.spadesOrder }
                else legal.maxWith(compareBy<PlayingCard> { it.suit != Suit.SPADES }.thenBy { it.rank.spadesOrder })
            } else {
                // Lead lowest non-spade to stay under bags
                legal.minWith(compareBy<PlayingCard> { it.suit == Suit.SPADES }.thenBy { it.rank.spadesOrder })
            }
        }
    }

    private fun determineTrickWinner(first: TrickPlay, second: TrickPlay): CardSeat =
        if (beats(second.card, first.card)) second.seat else first.seat

    private fun beats(challenger: PlayingCard, lead: PlayingCard): Boolean {
        if (challenger.suit == lead.suit) return challenger.rank.spadesOrder > lead.rank.spadesOrder
        if (challenger.suit == Suit.SPADES && lead.suit != Suit.SPADES) return true
        return false
    }
}
