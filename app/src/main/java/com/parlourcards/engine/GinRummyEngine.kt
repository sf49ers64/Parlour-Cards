package com.parlourcards.engine

import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

enum class GinTurnPhase {
    DRAW,
    DISCARD,
    SHOWDOWN
}

data class MeldSolution(
    val melds: List<List<PlayingCard>>,
    val deadwood: List<PlayingCard>,
    val deadwoodPoints: Int
)

data class GinShowdownResult(
    val knocker: CardSeat,
    val isGin: Boolean,
    val isUndercut: Boolean,
    val knockerMelds: List<List<PlayingCard>>,
    val knockerDeadwood: List<PlayingCard>,
    val defenderMelds: List<List<PlayingCard>>,
    val defenderDeadwood: List<PlayingCard>,
    val laidOffCards: List<PlayingCard>,
    val knockerDeadwoodPts: Int,
    val defenderNetDeadwoodPts: Int,
    val winnerPoints: Int
)

data class GinRummyState(
    val stock: List<PlayingCard>,
    val discardPile: List<PlayingCard>,
    val playerOneHand: List<PlayingCard>,
    val playerTwoHand: List<PlayingCard>,
    val turn: CardSeat = CardSeat.PLAYER_ONE,
    val phase: GinTurnPhase = GinTurnPhase.DRAW,
    val justPickedDiscardId: String? = null, // Cannot re-discard exact card taken from discard same turn
    val showdown: GinShowdownResult? = null,
    val hintCardId: String? = null,
    val hintDrawDiscard: Boolean = false,
    val hintDrawStock: Boolean = false,
    val hintKnock: Boolean = false,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Draw from the Stock or top Discard to form sets & runs."
) {
    val topDiscard: PlayingCard? get() = discardPile.lastOrNull()
    fun handFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOneHand else playerTwoHand
}

data class GinRummyStep(
    val state: GinRummyState,
    val drewCard: Boolean = false,
    val knockedOrGin: Boolean = false
)

object GinRummyEngine {
    fun initialState(random: Random = Random.Default): GinRummyState {
        val deck = DeckFactory.standardDeck(random).toMutableList()
        val p1 = DeckFactory.sortBySuitThenRank(deck.take(10))
        repeat(10) { deck.removeAt(0) }
        val p2 = DeckFactory.sortBySuitThenRank(deck.take(10))
        repeat(10) { deck.removeAt(0) }
        val firstDiscard = deck.removeAt(0)

        return GinRummyState(
            stock = deck,
            discardPile = listOf(firstDiscard),
            playerOneHand = p1,
            playerTwoHand = p2,
            turn = CardSeat.PLAYER_ONE,
            phase = GinTurnPhase.DRAW,
            statusNote = "Take ${firstDiscard.shortLabel} from Discard or draw blind from the Stock."
        )
    }

    /**
     * Exact optimal meld solver for a 10-card (or smaller) Gin Rummy hand.
     * Finds non-overlapping Sets (3-4 of a kind) and Runs (3+ same-suit consecutive)
     * that minimize deadwood points.
     */
    fun solveMelds(hand: List<PlayingCard>): MeldSolution {
        val n = hand.size
        if (n == 0) return MeldSolution(emptyList(), emptyList(), 0)

        val candidates = ArrayList<Pair<Int, List<PlayingCard>>>()

        // 1. Sets of 3 or 4 same rank
        val byRank = hand.withIndex().groupBy { it.value.rank }
        for ((_, group) in byRank) {
            if (group.size == 3) {
                var mask = 0
                group.forEach { mask = mask or (1 shl it.index) }
                candidates.add(mask to group.map { it.value })
            } else if (group.size == 4) {
                var fullMask = 0
                group.forEach { fullMask = fullMask or (1 shl it.index) }
                candidates.add(fullMask to group.map { it.value })
                // Also all four 3-card subsets (in case 1 card is needed for a run!)
                for (skip in 0 until 4) {
                    val sub = group.filterIndexed { idx, _ -> idx != skip }
                    var m = 0
                    sub.forEach { m = m or (1 shl it.index) }
                    candidates.add(m to sub.map { it.value })
                }
            }
        }

        // 2. Runs of length >= 3 in same suit
        val bySuit = hand.withIndex().groupBy { it.value.suit }
        for ((_, suitGroup) in bySuit) {
            val sorted = suitGroup.sortedBy { it.value.rank.pipValue }
            var i = 0
            while (i < sorted.size) {
                var j = i
                while (j + 1 < sorted.size && sorted[j + 1].value.rank.pipValue == sorted[j].value.rank.pipValue + 1) {
                    j++
                }
                val runLen = j - i + 1
                if (runLen >= 3) {
                    for (start in i..j) {
                        for (end in (start + 2)..j) {
                            var mask = 0
                            val cards = ArrayList<PlayingCard>(end - start + 1)
                            for (k in start..end) {
                                mask = mask or (1 shl sorted[k].index)
                                cards.add(sorted[k].value)
                            }
                            candidates.add(mask to cards)
                        }
                    }
                }
                i = j + 1
            }
        }

        val totalPts = hand.sumOf { it.rank.ginValue }
        var bestSaved = 0
        var bestMeldIndices = emptyList<Int>()
        val chosen = ArrayList<Int>(4)

        fun dfs(idx: Int, usedMask: Int, savedPts: Int) {
            if (savedPts > bestSaved) {
                bestSaved = savedPts
                bestMeldIndices = chosen.toList()
            }
            for (k in idx until candidates.size) {
                val (mask, cards) = candidates[k]
                if ((usedMask and mask) == 0) {
                    chosen.add(k)
                    dfs(k + 1, usedMask or mask, savedPts + cards.sumOf { it.rank.ginValue })
                    chosen.removeAt(chosen.lastIndex)
                }
            }
        }

        dfs(0, 0, 0)

        var usedMask = 0
        val melds = bestMeldIndices.map { i ->
            usedMask = usedMask or candidates[i].first
            candidates[i].second
        }
        val deadwood = hand.filterIndexed { index, _ -> (usedMask and (1 shl index)) == 0 }
        return MeldSolution(melds, deadwood, totalPts - bestSaved)
    }

    /**
     * Given an 11-card hand during DISCARD phase, returns the best discard card (respecting forbidden re-discard)
     * and the resulting 10-card MeldSolution.
     */
    fun bestDiscardOption(hand11: List<PlayingCard>, forbiddenCardId: String?): Pair<PlayingCard, MeldSolution> {
        val candidates = hand11.filter { it.id != forbiddenCardId }.ifEmpty { hand11 }
        var bestCard = candidates.first()
        var bestSol = solveMelds(hand11.filterNot { it.id == bestCard.id })

        for (card in candidates.drop(1)) {
            val sol = solveMelds(hand11.filterNot { it.id == card.id })
            if (sol.deadwoodPoints < bestSol.deadwoodPoints ||
                (sol.deadwoodPoints == bestSol.deadwoodPoints && card.rank.ginValue > bestCard.rank.ginValue)
            ) {
                bestCard = card
                bestSol = sol
            }
        }
        return bestCard to bestSol
    }

    fun canKnockNow(state: GinRummyState, seat: CardSeat = state.turn): Boolean {
        if (state.phase != GinTurnPhase.DISCARD || state.outcome != MatchOutcome.ONGOING) return false
        val hand = state.handFor(seat)
        if (hand.size != 11) return false
        val (_, sol) = bestDiscardOption(hand, state.justPickedDiscardId)
        return sol.deadwoodPoints <= 10
    }

    fun drawFromStock(state: GinRummyState): GinRummyStep {
        if (state.phase != GinTurnPhase.DRAW || state.outcome != MatchOutcome.ONGOING) return GinRummyStep(state)
        if (state.stock.isEmpty()) return GinRummyStep(state)
        val drawn = state.stock.first()
        val updatedHand = DeckFactory.sortBySuitThenRank(state.handFor(state.turn) + drawn)
        val p1 = if (state.turn == CardSeat.PLAYER_ONE) updatedHand else state.playerOneHand
        val p2 = if (state.turn == CardSeat.PLAYER_TWO) updatedHand else state.playerTwoHand
        val (_, bestSol) = bestDiscardOption(updatedHand, null)
        val knockHint = if (bestSol.deadwoodPoints == 0) " GIN ready!" else if (bestSol.deadwoodPoints <= 10) " Knock available (${bestSol.deadwoodPoints} dw)!" else ""

        return GinRummyStep(
            state = state.copy(
                stock = state.stock.drop(1),
                playerOneHand = p1,
                playerTwoHand = p2,
                phase = GinTurnPhase.DISCARD,
                justPickedDiscardId = null,
                hintCardId = null,
                hintDrawDiscard = false,
                hintDrawStock = false,
                hintKnock = false,
                statusNote = "Drew ${drawn.shortLabel} from Stock. Tap a card to discard.$knockHint"
            ),
            drewCard = true
        )
    }

    fun drawFromDiscard(state: GinRummyState): GinRummyStep {
        if (state.phase != GinTurnPhase.DRAW || state.outcome != MatchOutcome.ONGOING) return GinRummyStep(state)
        val top = state.topDiscard ?: return GinRummyStep(state)
        val updatedHand = DeckFactory.sortBySuitThenRank(state.handFor(state.turn) + top)
        val p1 = if (state.turn == CardSeat.PLAYER_ONE) updatedHand else state.playerOneHand
        val p2 = if (state.turn == CardSeat.PLAYER_TWO) updatedHand else state.playerTwoHand
        val (_, bestSol) = bestDiscardOption(updatedHand, top.id)
        val knockHint = if (bestSol.deadwoodPoints == 0) " GIN ready!" else if (bestSol.deadwoodPoints <= 10) " Knock available (${bestSol.deadwoodPoints} dw)!" else ""

        return GinRummyStep(
            state = state.copy(
                discardPile = state.discardPile.dropLast(1),
                playerOneHand = p1,
                playerTwoHand = p2,
                phase = GinTurnPhase.DISCARD,
                justPickedDiscardId = top.id,
                hintCardId = null,
                hintDrawDiscard = false,
                hintDrawStock = false,
                hintKnock = false,
                statusNote = "Took ${top.shortLabel} from Discard. Tap a different card to discard.$knockHint"
            ),
            drewCard = true
        )
    }

    fun discardCard(
        state: GinRummyState,
        card: PlayingCard,
        passAndPlay: Boolean = false
    ): GinRummyStep {
        if (state.phase != GinTurnPhase.DISCARD || state.outcome != MatchOutcome.ONGOING) return GinRummyStep(state)
        val hand = state.handFor(state.turn)
        if (card !in hand) return GinRummyStep(state)
        if (card.id == state.justPickedDiscardId) {
            return GinRummyStep(state.copy(statusNote = "Cannot discard the exact card you just drew from Discard!"))
        }

        val nextHand = hand.filterNot { it.id == card.id }
        val p1 = if (state.turn == CardSeat.PLAYER_ONE) nextHand else state.playerOneHand
        val p2 = if (state.turn == CardSeat.PLAYER_TWO) nextHand else state.playerTwoHand
        val nextDiscard = state.discardPile + card

        // Wall rule: if only 2 cards left in stock and nobody knocked -> draw
        if (state.stock.size <= 2) {
            return GinRummyStep(
                state = state.copy(
                    discardPile = nextDiscard,
                    playerOneHand = p1,
                    playerTwoHand = p2,
                    phase = GinTurnPhase.SHOWDOWN,
                    justPickedDiscardId = null,
                    hintCardId = null,
                    hintKnock = false,
                    outcome = MatchOutcome.DRAW,
                    statusNote = "Stock reached the 2-card wall — hand ends in a draw!"
                )
            )
        }

        val nextSeat = state.turn.other()
        return GinRummyStep(
            state = state.copy(
                discardPile = nextDiscard,
                playerOneHand = p1,
                playerTwoHand = p2,
                turn = nextSeat,
                phase = GinTurnPhase.DRAW,
                justPickedDiscardId = null,
                hintCardId = null,
                hintDrawDiscard = false,
                hintDrawStock = false,
                hintKnock = false,
                statusNote = "Discarded ${card.shortLabel}. ${nextSeat.possessiveLabel(passAndPlay)} turn to draw."
            )
        )
    }

    fun knockWithBestDiscard(
        state: GinRummyState,
        passAndPlay: Boolean = false
    ): GinRummyStep {
        if (state.phase != GinTurnPhase.DISCARD || state.outcome != MatchOutcome.ONGOING) return GinRummyStep(state)
        val knocker = state.turn
        val defender = knocker.other()
        val hand11 = state.handFor(knocker)
        if (hand11.size != 11) return GinRummyStep(state)

        val (discard, knockerSol) = bestDiscardOption(hand11, state.justPickedDiscardId)
        if (knockerSol.deadwoodPoints > 10) return GinRummyStep(state)

        val knockerHand10 = hand11.filterNot { it.id == discard.id }
        val defenderHand10 = state.handFor(defender)
        val defenderSol = solveMelds(defenderHand10)

        val isGin = knockerSol.deadwoodPoints == 0

        // Lay-offs: only allowed when knocker did NOT go Gin
        val laidOff = ArrayList<PlayingCard>()
        var remainingDefDeadwood = defenderSol.deadwood
        if (!isGin) {
            val workingMelds = knockerSol.melds.map { it.toMutableList() }.toMutableList()
            var progress = true
            while (progress) {
                progress = false
                val iter = remainingDefDeadwood.toList()
                for (c in iter) {
                    val targetMeld = workingMelds.firstOrNull { canLayOffOnMeld(c, it) }
                    if (targetMeld != null) {
                        targetMeld.add(c)
                        laidOff.add(c)
                        remainingDefDeadwood = remainingDefDeadwood.filterNot { it.id == c.id }
                        progress = true
                    }
                }
            }
        }

        val defNetPts = remainingDefDeadwood.sumOf { it.rank.ginValue }
        val knockerPts = knockerSol.deadwoodPoints
        val isUndercut = !isGin && defNetPts <= knockerPts

        val winnerSeat = if (isUndercut) defender else knocker
        val scorePts = when {
            isGin -> 25 + defNetPts
            isUndercut -> 25 + (knockerPts - defNetPts)
            else -> defNetPts - knockerPts
        }

        val outcome = if (winnerSeat == CardSeat.PLAYER_ONE) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.PLAYER_TWO_WIN
        val knockerName = knocker.subjectLabel(passAndPlay)
        val note = when {
            isGin -> "GIN! $knockerName went out with 0 deadwood (+$scorePts pts)!"
            isUndercut -> "UNDERCUT! Defender held $defNetPts vs $knockerPts (+$scorePts pts)!"
            else -> "$knockerName knocked with $knockerPts vs $defNetPts (+$scorePts pts)!"
        }

        val p1 = if (knocker == CardSeat.PLAYER_ONE) knockerHand10 else defenderHand10
        val p2 = if (knocker == CardSeat.PLAYER_TWO) knockerHand10 else defenderHand10

        return GinRummyStep(
            state = state.copy(
                discardPile = state.discardPile + discard,
                playerOneHand = p1,
                playerTwoHand = p2,
                phase = GinTurnPhase.SHOWDOWN,
                justPickedDiscardId = null,
                showdown = GinShowdownResult(
                    knocker = knocker,
                    isGin = isGin,
                    isUndercut = isUndercut,
                    knockerMelds = knockerSol.melds,
                    knockerDeadwood = knockerSol.deadwood,
                    defenderMelds = defenderSol.melds,
                    defenderDeadwood = remainingDefDeadwood,
                    laidOffCards = laidOff,
                    knockerDeadwoodPts = knockerPts,
                    defenderNetDeadwoodPts = defNetPts,
                    winnerPoints = scorePts
                ),
                hintCardId = null,
                hintKnock = false,
                outcome = outcome,
                statusNote = note
            ),
            knockedOrGin = true
        )
    }

    private fun canLayOffOnMeld(card: PlayingCard, meld: List<PlayingCard>): Boolean {
        if (meld.size < 3) return false
        val isSet = meld.all { it.rank == meld.first().rank }
        if (isSet) {
            return meld.size < 4 && card.rank == meld.first().rank && meld.none { it.suit == card.suit }
        }
        // Run
        val suit = meld.first().suit
        if (card.suit != suit) return false
        val vals = meld.map { it.rank.pipValue }
        val minV = vals.min()
        val maxV = vals.max()
        return card.rank.pipValue == minV - 1 || card.rank.pipValue == maxV + 1
    }

    fun executeAiStep(
        state: GinRummyState,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): GinRummyStep {
        val hand = state.handFor(state.turn)
        return when (state.phase) {
            GinTurnPhase.DRAW -> {
                val top = state.topDiscard
                val wantDiscard = top != null && shouldTakeDiscard(hand, top, difficulty, random)
                if (wantDiscard) drawFromDiscard(state) else drawFromStock(state)
            }
            GinTurnPhase.DISCARD -> {
                val (bestDiscard, bestSol) = bestDiscardOption(hand, state.justPickedDiscardId)
                val knockThreshold = when (difficulty) {
                    Difficulty.NOVICE -> 10
                    Difficulty.CLUB -> 8
                    Difficulty.MASTER -> if (state.stock.size > 18) 6 else 10
                }
                if (bestSol.deadwoodPoints == 0 || bestSol.deadwoodPoints <= knockThreshold) {
                    knockWithBestDiscard(state)
                } else {
                    val chosen = if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.25f) {
                        hand.filter { it.id != state.justPickedDiscardId }.randomOrNull(random) ?: bestDiscard
                    } else bestDiscard
                    discardCard(state, chosen)
                }
            }
            GinTurnPhase.SHOWDOWN -> GinRummyStep(state)
        }
    }

    fun computeHint(state: GinRummyState): GinRummyState {
        val hand = state.handFor(state.turn)
        return when (state.phase) {
            GinTurnPhase.DRAW -> {
                val top = state.topDiscard
                val takeDiscard = top != null && shouldTakeDiscard(hand, top, Difficulty.MASTER, Random(1))
                state.copy(hintDrawDiscard = takeDiscard, hintDrawStock = !takeDiscard, hintCardId = null, hintKnock = false)
            }
            GinTurnPhase.DISCARD -> {
                val (bestDiscard, bestSol) = bestDiscardOption(hand, state.justPickedDiscardId)
                state.copy(
                    hintCardId = bestDiscard.id,
                    hintKnock = bestSol.deadwoodPoints <= 10,
                    hintDrawDiscard = false,
                    hintDrawStock = false
                )
            }
            GinTurnPhase.SHOWDOWN -> state
        }
    }

    private fun shouldTakeDiscard(
        hand10: List<PlayingCard>,
        top: PlayingCard,
        difficulty: Difficulty,
        random: Random
    ): Boolean {
        val currentSol = solveMelds(hand10)
        val (_, withTopSol) = bestDiscardOption(hand10 + top, top.id)
        val improvement = currentSol.deadwoodPoints - withTopSol.deadwoodPoints
        if (withTopSol.melds.size > currentSol.melds.size) return true
        return when (difficulty) {
            Difficulty.NOVICE -> improvement >= 4 || (top.rank.ginValue <= 3 && random.nextFloat() < 0.4f)
            Difficulty.CLUB -> improvement >= 4
            Difficulty.MASTER -> improvement >= 5 || withTopSol.deadwoodPoints <= 7
        }
    }
}
