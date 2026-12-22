package com.parlourcards.engine

import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

data class CrazyEightsState(
    val stock: List<PlayingCard>,
    val discardPile: List<PlayingCard>,
    val activeSuit: Suit,
    val playerOneHand: List<PlayingCard>,
    val playerTwoHand: List<PlayingCard>,
    val turn: CardSeat = CardSeat.PLAYER_ONE,
    val pendingWildChoice: Boolean = false,
    val drawsThisTurn: Int = 0,
    val consecutivePasses: Int = 0,
    val hintCardId: String? = null,
    val hintDraw: Boolean = false,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Match the suit or rank — 8s are wild!"
) {
    val topDiscard: PlayingCard get() = discardPile.last()
    fun handFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOneHand else playerTwoHand
}

data class CrazyEightsStep(
    val state: CrazyEightsState,
    val playedWild: Boolean = false,
    val drewCard: Boolean = false,
    val reshuffled: Boolean = false
)

object CrazyEightsEngine {
    private const val MAX_DRAWS_PER_TURN = 3

    fun initialState(random: Random = Random.Default): CrazyEightsState {
        val deck = DeckFactory.standardDeck(random).toMutableList()
        val p1 = DeckFactory.sortBySuitThenRank(deck.take(7))
        repeat(7) { deck.removeAt(0) }
        val p2 = DeckFactory.sortBySuitThenRank(deck.take(7))
        repeat(7) { deck.removeAt(0) }

        // Flip a non-8 card to start the discard pile cleanly
        val startIdx = deck.indexOfFirst { it.rank != Rank.EIGHT }.coerceAtLeast(0)
        val starter = deck.removeAt(startIdx)

        return CrazyEightsState(
            stock = deck,
            discardPile = listOf(starter),
            activeSuit = starter.suit,
            playerOneHand = p1,
            playerTwoHand = p2,
            turn = CardSeat.PLAYER_ONE,
            statusNote = "Play ${starter.suit.symbol} ${starter.suit.displayName}, any ${starter.rank.label}, or a wild 8."
        )
    }

    fun canPlay(state: CrazyEightsState, card: PlayingCard): Boolean {
        if (state.outcome != MatchOutcome.ONGOING || state.pendingWildChoice) return false
        return card.rank == Rank.EIGHT || card.suit == state.activeSuit || card.rank == state.topDiscard.rank
    }

    fun legalCards(state: CrazyEightsState, seat: CardSeat = state.turn): List<PlayingCard> =
        state.handFor(seat).filter { canPlay(state, it) }

    fun playCard(
        state: CrazyEightsState,
        card: PlayingCard,
        declaredSuit: Suit? = null
    ): CrazyEightsStep {
        if (!canPlay(state, card)) return CrazyEightsStep(state)
        val currentHand = state.handFor(state.turn)
        if (card !in currentHand) return CrazyEightsStep(state)

        val nextHand = currentHand.filterNot { it.id == card.id }
        val newP1 = if (state.turn == CardSeat.PLAYER_ONE) nextHand else state.playerOneHand
        val newP2 = if (state.turn == CardSeat.PLAYER_TWO) nextHand else state.playerTwoHand
        val nextDiscard = state.discardPile + card

        // Check immediate win by shedding last card
        if (nextHand.isEmpty()) {
            val outcome = if (state.turn == CardSeat.PLAYER_ONE) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.PLAYER_TWO_WIN
            return CrazyEightsStep(
                state = state.copy(
                    discardPile = nextDiscard,
                    activeSuit = declaredSuit ?: card.suit,
                    playerOneHand = newP1,
                    playerTwoHand = newP2,
                    pendingWildChoice = false,
                    drawsThisTurn = 0,
                    consecutivePasses = 0,
                    hintCardId = null,
                    hintDraw = false,
                    outcome = outcome,
                    statusNote = "Final card ${card.shortLabel} snapped — hand cleared!"
                ),
                playedWild = card.rank == Rank.EIGHT
            )
        }

        // Wild 8 with no suit chosen yet -> open suit selector for human
        if (card.rank == Rank.EIGHT && declaredSuit == null) {
            return CrazyEightsStep(
                state = state.copy(
                    discardPile = nextDiscard,
                    playerOneHand = newP1,
                    playerTwoHand = newP2,
                    pendingWildChoice = true,
                    drawsThisTurn = 0,
                    consecutivePasses = 0,
                    hintCardId = null,
                    hintDraw = false,
                    statusNote = "Wild 8 played! Choose the next active suit."
                ),
                playedWild = true
            )
        }

        val nextSuit = if (card.rank == Rank.EIGHT) (declaredSuit ?: card.suit) else card.suit
        val nextTurn = state.turn.other()
        val note = if (card.rank == Rank.EIGHT) {
            "Wild 8! Suit called to ${nextSuit.symbol} ${nextSuit.displayName}."
        } else {
            "Played ${card.shortLabel}. Active suit: ${nextSuit.symbol} ${nextSuit.displayName}."
        }

        return CrazyEightsStep(
            state = state.copy(
                discardPile = nextDiscard,
                activeSuit = nextSuit,
                playerOneHand = newP1,
                playerTwoHand = newP2,
                turn = nextTurn,
                pendingWildChoice = false,
                drawsThisTurn = 0,
                consecutivePasses = 0,
                hintCardId = null,
                hintDraw = false,
                statusNote = note
            ),
            playedWild = card.rank == Rank.EIGHT
        )
    }

    fun chooseWildSuit(state: CrazyEightsState, suit: Suit): CrazyEightsState {
        if (!state.pendingWildChoice) return state
        return state.copy(
            activeSuit = suit,
            pendingWildChoice = false,
            turn = state.turn.other(),
            hintCardId = null,
            hintDraw = false,
            statusNote = "Wild suit declared: ${suit.symbol} ${suit.displayName}!"
        )
    }

    fun drawFromStock(state: CrazyEightsState, random: Random = Random.Default): CrazyEightsStep {
        if (state.outcome != MatchOutcome.ONGOING || state.pendingWildChoice) return CrazyEightsStep(state)

        var stock = state.stock
        var discard = state.discardPile
        var reshuffled = false

        if (stock.isEmpty() && discard.size > 1) {
            val top = discard.last()
            stock = discard.dropLast(1).shuffled(random)
            discard = listOf(top)
            reshuffled = true
        }

        // If deck is truly empty (all cards in players' hands), pass turn
        if (stock.isEmpty()) {
            val nextPasses = state.consecutivePasses + 1
            if (nextPasses >= 2) {
                val p1Count = state.playerOneHand.size
                val p2Count = state.playerTwoHand.size
                val outcome = when {
                    p1Count < p2Count -> MatchOutcome.PLAYER_ONE_WIN
                    p2Count < p1Count -> MatchOutcome.PLAYER_TWO_WIN
                    else -> MatchOutcome.DRAW
                }
                return CrazyEightsStep(
                    state = state.copy(
                        outcome = outcome,
                        hintCardId = null,
                        hintDraw = false,
                        statusNote = "Stock exhausted — fewest cards wins ($p1Count vs $p2Count)!"
                    )
                )
            }
            return CrazyEightsStep(
                state = state.copy(
                    turn = state.turn.other(),
                    drawsThisTurn = 0,
                    consecutivePasses = nextPasses,
                    hintCardId = null,
                    hintDraw = false,
                    statusNote = "No cards left to draw — turn passes."
                )
            )
        }

        val drawn = stock.first()
        val remainingStock = stock.drop(1)
        val updatedHand = DeckFactory.sortBySuitThenRank(state.handFor(state.turn) + drawn)
        val newP1 = if (state.turn == CardSeat.PLAYER_ONE) updatedHand else state.playerOneHand
        val newP2 = if (state.turn == CardSeat.PLAYER_TWO) updatedHand else state.playerTwoHand
        val newDraws = state.drawsThisTurn + 1

        val playableNow = canPlay(state, drawn)
        val hitDrawLimit = !playableNow && newDraws >= MAX_DRAWS_PER_TURN

        val nextTurn = if (hitDrawLimit) state.turn.other() else state.turn
        val nextDrawCount = if (hitDrawLimit) 0 else newDraws
        val note = when {
            playableNow -> "Drew ${drawn.shortLabel} — playable right away!"
            hitDrawLimit -> "Drew 3 cards with no match — turn passes."
            reshuffled -> "Discard reshuffled into stock! Drew 1 card ($newDraws/$MAX_DRAWS_PER_TURN)."
            else -> "Drew 1 card ($newDraws/$MAX_DRAWS_PER_TURN). Match ${state.activeSuit.symbol} or ${state.topDiscard.rank.label}."
        }

        return CrazyEightsStep(
            state = state.copy(
                stock = remainingStock,
                discardPile = discard,
                playerOneHand = newP1,
                playerTwoHand = newP2,
                turn = nextTurn,
                drawsThisTurn = nextDrawCount,
                consecutivePasses = 0,
                hintCardId = null,
                hintDraw = false,
                statusNote = note
            ),
            drewCard = true,
            reshuffled = reshuffled
        )
    }

    fun chooseAiAction(
        state: CrazyEightsState,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): Pair<PlayingCard?, Suit?> {
        val legal = legalCards(state)
        if (legal.isEmpty()) return null to null

        val nonWilds = legal.filter { it.rank != Rank.EIGHT }
        val wilds = legal.filter { it.rank == Rank.EIGHT }
        val hand = state.handFor(state.turn)

        if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.35f) {
            val pick = legal.random(random)
            val suit = if (pick.rank == Rank.EIGHT) bestSuitForHand(hand.filterNot { it.id == pick.id }) else null
            return pick to suit
        }

        // Save wild 8s unless only option or down to 1-2 cards
        if (nonWilds.isNotEmpty()) {
            val suitCounts = hand.filter { it.rank != Rank.EIGHT }.groupingBy { it.suit }.eachCount()
            val best = if (difficulty == Difficulty.MASTER) {
                nonWilds.maxByOrNull { card ->
                    val sameSuitCount = suitCounts[card.suit] ?: 0
                    val rankFlexibility = hand.count { it.rank == card.rank } * 3
                    val highRankBonus = card.rank.ginValue // shed high cards first
                    sameSuitCount * 6 + rankFlexibility + highRankBonus
                }
            } else {
                nonWilds.maxByOrNull { suitCounts[it.suit] ?: 0 }
            } ?: nonWilds.first()
            return best to null
        }

        val wild = wilds.first()
        val chosenSuit = bestSuitForHand(hand.filterNot { it.id == wild.id })
        return wild to chosenSuit
    }

    private fun bestSuitForHand(remaining: List<PlayingCard>): Suit {
        val counts = remaining.filter { it.rank != Rank.EIGHT }.groupingBy { it.suit }.eachCount()
        return counts.maxByOrNull { it.value }?.key ?: Suit.SPADES
    }
}
