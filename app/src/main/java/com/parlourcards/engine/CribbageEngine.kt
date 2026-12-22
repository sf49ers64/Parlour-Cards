package com.parlourcards.engine

import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

enum class CribbagePhase {
    DISCARD_TO_CRIB,
    PEGGING,
    SHOW_REVIEW
}

data class CribbageScoreBreakdown(
    val title: String,
    val cards: List<PlayingCard>,
    val totalPoints: Int,
    val detailText: String
)

data class CribbageState(
    val dealer: CardSeat = CardSeat.PLAYER_TWO,
    val phase: CribbagePhase = CribbagePhase.DISCARD_TO_CRIB,
    val turn: CardSeat = CardSeat.PLAYER_ONE,
    val playerOneHand: List<PlayingCard>,          // Full 6-card (or 4-card) hand kept for Show
    val playerTwoHand: List<PlayingCard>,
    val playerOnePegCards: List<PlayingCard> = emptyList(), // Remaining cards during Pegging
    val playerTwoPegCards: List<PlayingCard> = emptyList(),
    val selectedCribIds: Set<String> = emptySet(), // Human selection while picking 2 crib discards
    val playerOneCribDone: Boolean = false,
    val playerTwoCribDone: Boolean = false,
    val crib: List<PlayingCard> = emptyList(),
    val remainingDeck: List<PlayingCard> = emptyList(),
    val starter: PlayingCard? = null,
    val peggingSequence: List<TrickPlay> = emptyList(), // Current <=31 run
    val runningCount: Int = 0,
    val lastPegger: CardSeat? = null,
    val playerOneSaidGo: Boolean = false,
    val playerTwoSaidGo: Boolean = false,
    val playerOneScore: Int = 0,
    val playerTwoScore: Int = 0,
    val targetScore: Int = 61,
    val handNumber: Int = 1,
    val showBreakdowns: List<CribbageScoreBreakdown> = emptyList(),
    val hintCardIds: Set<String> = emptySet(),
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Select 2 cards to lay away into the Crib."
) {
    fun handFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOneHand else playerTwoHand
    fun pegCardsFor(seat: CardSeat): List<PlayingCard> = if (seat == CardSeat.PLAYER_ONE) playerOnePegCards else playerTwoPegCards
}

data class CribbageStep(
    val state: CribbageState,
    val peggedPoints: Int = 0,
    val starterCut: Boolean = false,
    val dealtNewHand: Boolean = false
)

object CribbageEngine {
    const val TARGET_SCORE = 61

    fun initialState(
        random: Random = Random.Default,
        passAndPlay: Boolean = false
    ): CribbageState =
        dealHand(
            dealer = CardSeat.PLAYER_TWO,
            p1Score = 0,
            p2Score = 0,
            handNumber = 1,
            random = random,
            passAndPlay = passAndPlay
        )

    fun dealHand(
        dealer: CardSeat,
        p1Score: Int,
        p2Score: Int,
        handNumber: Int,
        random: Random = Random.Default,
        passAndPlay: Boolean = false
    ): CribbageState {
        val deck = DeckFactory.standardDeck(random)
        val p1 = DeckFactory.sortByRankThenSuit(deck.subList(0, 6))
        val p2 = DeckFactory.sortByRankThenSuit(deck.subList(6, 12))
        val rest = deck.subList(12, deck.size)
        val cribOwner = when {
            passAndPlay -> dealer.possessiveLabel(true)
            dealer == CardSeat.PLAYER_ONE -> "your"
            else -> "opponent's"
        }

        return CribbageState(
            dealer = dealer,
            phase = CribbagePhase.DISCARD_TO_CRIB,
            turn = CardSeat.PLAYER_ONE,
            playerOneHand = p1,
            playerTwoHand = p2,
            remainingDeck = rest,
            playerOneScore = p1Score,
            playerTwoScore = p2Score,
            handNumber = handNumber,
            statusNote = "Hand #$handNumber — pick 2 cards to send to $cribOwner Crib."
        )
    }

    fun toggleCribSelection(state: CribbageState, cardId: String): CribbageState {
        if (state.phase != CribbagePhase.DISCARD_TO_CRIB || state.outcome != MatchOutcome.ONGOING) return state
        val hand = state.handFor(state.turn)
        if (hand.none { it.id == cardId }) return state
        val next = if (cardId in state.selectedCribIds) {
            state.selectedCribIds - cardId
        } else if (state.selectedCribIds.size < 2) {
            state.selectedCribIds + cardId
        } else {
            state.selectedCribIds
        }
        return state.copy(selectedCribIds = next, hintCardIds = emptySet())
    }

    fun commitCribDiscard(
        state: CribbageState,
        cardIds: Set<String> = state.selectedCribIds,
        passAndPlay: Boolean = false
    ): CribbageStep {
        if (state.phase != CribbagePhase.DISCARD_TO_CRIB || state.outcome != MatchOutcome.ONGOING) {
            return CribbageStep(state)
        }
        if (cardIds.size != 2) return CribbageStep(state)

        val seat = state.turn
        val hand = state.handFor(seat)
        val toCrib = hand.filter { it.id in cardIds }
        if (toCrib.size != 2) return CribbageStep(state)

        val kept = hand.filterNot { it.id in cardIds }
        val newCrib = state.crib + toCrib
        val p1Hand = if (seat == CardSeat.PLAYER_ONE) kept else state.playerOneHand
        val p2Hand = if (seat == CardSeat.PLAYER_TWO) kept else state.playerTwoHand
        val p1Done = state.playerOneCribDone || seat == CardSeat.PLAYER_ONE
        val p2Done = state.playerTwoCribDone || seat == CardSeat.PLAYER_TWO

        if (!p1Done || !p2Done) {
            val nextTurn = if (!p2Done) CardSeat.PLAYER_TWO else CardSeat.PLAYER_ONE
            val waitingFor = if (passAndPlay) nextTurn.possessiveLabel(true) else "opponent's"
            return CribbageStep(
                state = state.copy(
                    playerOneHand = p1Hand,
                    playerTwoHand = p2Hand,
                    crib = newCrib,
                    playerOneCribDone = p1Done,
                    playerTwoCribDone = p2Done,
                    selectedCribIds = emptySet(),
                    hintCardIds = emptySet(),
                    turn = nextTurn,
                    statusNote = "2 cards tucked into the Crib. Waiting for $waitingFor 2 discards..."
                )
            )
        }

        // Both discarded! Cut the Starter card and start Pegging!
        val starter = state.remainingDeck.first()
        var p1Score = state.playerOneScore
        var p2Score = state.playerTwoScore
        var heelsBonus = 0
        var heelsNote = ""
        if (starter.rank == Rank.JACK) {
            heelsBonus = 2
            if (state.dealer == CardSeat.PLAYER_ONE) p1Score += 2 else p2Score += 2
            val who = state.dealer.subjectLabel(passAndPlay)
            val pegVerb = state.dealer.verb(passAndPlay, "peg", "pegs")
            heelsNote = " Jack cut — His Heels! $who $pegVerb +2!"
        }

        val outcome = checkWin(p1Score, p2Score)
        val leader = state.dealer.other()
        val leadName = leader.possessiveLabel(passAndPlay)

        return CribbageStep(
            state = state.copy(
                playerOneHand = p1Hand,
                playerTwoHand = p2Hand,
                playerOnePegCards = p1Hand,
                playerTwoPegCards = p2Hand,
                crib = newCrib,
                remainingDeck = state.remainingDeck.drop(1),
                starter = starter,
                playerOneCribDone = true,
                playerTwoCribDone = true,
                selectedCribIds = emptySet(),
                hintCardIds = emptySet(),
                phase = CribbagePhase.PEGGING,
                turn = leader,
                playerOneScore = p1Score,
                playerTwoScore = p2Score,
                outcome = outcome,
                statusNote = "Starter cut: ${starter.shortLabel}!$heelsNote $leadName lead to peg."
            ),
            peggedPoints = heelsBonus,
            starterCut = true
        )
    }

    fun legalPegCards(state: CribbageState, seat: CardSeat = state.turn): List<PlayingCard> {
        if (state.phase != CribbagePhase.PEGGING || state.outcome != MatchOutcome.ONGOING) return emptyList()
        val remaining = 31 - state.runningCount
        return state.pegCardsFor(seat).filter { it.rank.cribbageValue <= remaining }
    }

    fun playPegCard(
        state: CribbageState,
        card: PlayingCard,
        passAndPlay: Boolean = false
    ): CribbageStep {
        if (state.phase != CribbagePhase.PEGGING || state.outcome != MatchOutcome.ONGOING) return CribbageStep(state)
        val seat = state.turn
        val legal = legalPegCards(state, seat)
        if (card !in legal) return CribbageStep(state)

        val newCount = state.runningCount + card.rank.cribbageValue
        val newSeq = state.peggingSequence + TrickPlay(seat, card)
        val (pts, reason) = scorePegPlay(newSeq, newCount)

        val nextSeatCards = state.pegCardsFor(seat).filterNot { it.id == card.id }
        val p1Peg = if (seat == CardSeat.PLAYER_ONE) nextSeatCards else state.playerOnePegCards
        val p2Peg = if (seat == CardSeat.PLAYER_TWO) nextSeatCards else state.playerTwoPegCards

        var p1Score = state.playerOneScore + if (seat == CardSeat.PLAYER_ONE) pts else 0
        var p2Score = state.playerTwoScore + if (seat == CardSeat.PLAYER_TWO) pts else 0
        var totalPts = pts
        var noteParts = mutableListOf("${seat.subjectLabel(passAndPlay)} played ${card.shortLabel} (Count $newCount)")
        if (reason.isNotEmpty()) noteParts.add(reason)

        // Check immediate peg win!
        val earlyWin = checkWin(p1Score, p2Score)
        if (earlyWin != MatchOutcome.ONGOING) {
            return CribbageStep(
                state = state.copy(
                    playerOnePegCards = p1Peg,
                    playerTwoPegCards = p2Peg,
                    peggingSequence = newSeq,
                    runningCount = newCount,
                    lastPegger = seat,
                    playerOneScore = p1Score,
                    playerTwoScore = p2Score,
                    hintCardIds = emptySet(),
                    outcome = earlyWin,
                    statusNote = "${noteParts.joinToString(" · ")} — Pegged out to $TARGET_SCORE!"
                ),
                peggedPoints = totalPts
            )
        }

        // Check if all cards in both hands are now pegged!
        val allDone = p1Peg.isEmpty() && p2Peg.isEmpty()
        if (allDone) {
            // Last card gets +1 if it didn't already score 31!
            if (newCount != 31) {
                totalPts += 1
                if (seat == CardSeat.PLAYER_ONE) p1Score += 1 else p2Score += 1
                noteParts.add("Last card +1")
            }
            val midWin = checkWin(p1Score, p2Score)
            if (midWin != MatchOutcome.ONGOING) {
                return CribbageStep(
                    state = state.copy(
                        playerOnePegCards = emptyList(),
                        playerTwoPegCards = emptyList(),
                        peggingSequence = newSeq,
                        runningCount = newCount,
                        playerOneScore = p1Score,
                        playerTwoScore = p2Score,
                        hintCardIds = emptySet(),
                        outcome = midWin,
                        statusNote = "${noteParts.joinToString(" · ")} — Pegged out!"
                    ),
                    peggedPoints = totalPts
                )
            }
            return enterShowPhase(
                state.copy(
                    playerOnePegCards = emptyList(),
                    playerTwoPegCards = emptyList(),
                    peggingSequence = emptyList(),
                    runningCount = 0,
                    lastPegger = null,
                    playerOneSaidGo = false,
                    playerTwoSaidGo = false,
                    playerOneScore = p1Score,
                    playerTwoScore = p2Score,
                    hintCardIds = emptySet()
                ),
                pegLeadNote = noteParts.joinToString(" · "),
                passAndPlay = passAndPlay
            )
        }

        // If count hit 31 -> reset count to 0, other player leads (if they have cards)
        if (newCount == 31) {
            val nextTurn = if ((if (seat.other() == CardSeat.PLAYER_ONE) p1Peg else p2Peg).isNotEmpty()) seat.other() else seat
            return CribbageStep(
                state = state.copy(
                    playerOnePegCards = p1Peg,
                    playerTwoPegCards = p2Peg,
                    peggingSequence = emptyList(),
                    runningCount = 0,
                    lastPegger = null,
                    playerOneSaidGo = false,
                    playerTwoSaidGo = false,
                    turn = nextTurn,
                    playerOneScore = p1Score,
                    playerTwoScore = p2Score,
                    hintCardIds = emptySet(),
                    statusNote = "${noteParts.joinToString(" · ")} — Count resets to 0!"
                ),
                peggedPoints = totalPts
            )
        }

        // Check whether opponent or current player can play under 31
        val opp = seat.other()
        val oppCanPlay = (if (opp == CardSeat.PLAYER_ONE) p1Peg else p2Peg).any { it.rank.cribbageValue <= 31 - newCount }
        val selfCanPlay = nextSeatCards.any { it.rank.cribbageValue <= 31 - newCount }

        if (oppCanPlay) {
            return CribbageStep(
                state = state.copy(
                    playerOnePegCards = p1Peg,
                    playerTwoPegCards = p2Peg,
                    peggingSequence = newSeq,
                    runningCount = newCount,
                    lastPegger = seat,
                    turn = opp,
                    playerOneScore = p1Score,
                    playerTwoScore = p2Score,
                    hintCardIds = emptySet(),
                    statusNote = noteParts.joinToString(" · ")
                ),
                peggedPoints = totalPts
            )
        }

        if (selfCanPlay) {
            // Opponent cannot play ("Go!"), current seat keeps playing until <=31 exhausted
            noteParts.add("${opp.subjectLabel(passAndPlay)} ${opp.verb(passAndPlay, "say", "says")} 'Go!'")
            return CribbageStep(
                state = state.copy(
                    playerOnePegCards = p1Peg,
                    playerTwoPegCards = p2Peg,
                    peggingSequence = newSeq,
                    runningCount = newCount,
                    lastPegger = seat,
                    playerOneSaidGo = state.playerOneSaidGo || opp == CardSeat.PLAYER_ONE,
                    playerTwoSaidGo = state.playerTwoSaidGo || opp == CardSeat.PLAYER_TWO,
                    turn = seat,
                    playerOneScore = p1Score,
                    playerTwoScore = p2Score,
                    hintCardIds = emptySet(),
                    statusNote = noteParts.joinToString(" · ")
                ),
                peggedPoints = totalPts
            )
        }

        // Neither can play -> lastPegger (seat) gets +1 for Go, count resets to 0!
        totalPts += 1
        if (seat == CardSeat.PLAYER_ONE) p1Score += 1 else p2Score += 1
        noteParts.add("Go +1 — count resets!")
        val goWin = checkWin(p1Score, p2Score)
        val nextLeader = if ((if (opp == CardSeat.PLAYER_ONE) p1Peg else p2Peg).isNotEmpty()) opp else seat

        return CribbageStep(
            state = state.copy(
                playerOnePegCards = p1Peg,
                playerTwoPegCards = p2Peg,
                peggingSequence = emptyList(),
                runningCount = 0,
                lastPegger = null,
                playerOneSaidGo = false,
                playerTwoSaidGo = false,
                turn = nextLeader,
                playerOneScore = p1Score,
                playerTwoScore = p2Score,
                hintCardIds = emptySet(),
                outcome = goWin,
                statusNote = noteParts.joinToString(" · ")
            ),
            peggedPoints = totalPts
        )
    }

    private fun enterShowPhase(
        state: CribbageState,
        pegLeadNote: String,
        passAndPlay: Boolean
    ): CribbageStep {
        val starter = state.starter ?: return CribbageStep(state)
        val nonDealer = state.dealer.other()
        val dealer = state.dealer

        var p1Score = state.playerOneScore
        var p2Score = state.playerTwoScore
        val breakdowns = mutableListOf<CribbageScoreBreakdown>()

        // 1. Non-Dealer counts first!
        val ndHand = state.handFor(nonDealer)
        val ndEval = scoreHand(ndHand, starter, isCrib = false)
        val ndLabel = "${nonDealer.possessiveLabel(passAndPlay)} Hand (First Count)"
        breakdowns.add(CribbageScoreBreakdown(ndLabel, ndHand, ndEval.first, ndEval.second))
        if (nonDealer == CardSeat.PLAYER_ONE) p1Score += ndEval.first else p2Score += ndEval.first

        var outcome = checkWin(p1Score, p2Score)
        if (outcome == MatchOutcome.ONGOING) {
            // 2. Dealer Hand
            val dHand = state.handFor(dealer)
            val dEval = scoreHand(dHand, starter, isCrib = false)
            val dLabel = "${dealer.possessiveLabel(passAndPlay)} Hand (Dealer)"
            breakdowns.add(CribbageScoreBreakdown(dLabel, dHand, dEval.first, dEval.second))
            if (dealer == CardSeat.PLAYER_ONE) p1Score += dEval.first else p2Score += dEval.first
            outcome = checkWin(p1Score, p2Score)
        }
        if (outcome == MatchOutcome.ONGOING) {
            // 3. Dealer's Crib
            val cribEval = scoreHand(state.crib, starter, isCrib = true)
            val cLabel = "${dealer.possessiveLabel(passAndPlay)} Crib"
            breakdowns.add(CribbageScoreBreakdown(cLabel, state.crib, cribEval.first, cribEval.second))
            if (dealer == CardSeat.PLAYER_ONE) p1Score += cribEval.first else p2Score += cribEval.first
            outcome = checkWin(p1Score, p2Score)
        }

        val showNote = if (outcome != MatchOutcome.ONGOING) {
            val winnerSeat = if (outcome == MatchOutcome.PLAYER_ONE_WIN) CardSeat.PLAYER_ONE else CardSeat.PLAYER_TWO
            "Show counted — ${winnerSeat.subjectLabel(passAndPlay)} reached $TARGET_SCORE points!"
        } else {
            "$pegLeadNote · Show counted! Score: $p1Score – $p2Score."
        }

        return CribbageStep(
            state = state.copy(
                phase = CribbagePhase.SHOW_REVIEW,
                playerOneScore = p1Score,
                playerTwoScore = p2Score,
                showBreakdowns = breakdowns,
                outcome = outcome,
                statusNote = showNote
            ),
            peggedPoints = breakdowns.sumOf { it.totalPoints }
        )
    }

    fun startNextHand(
        state: CribbageState,
        random: Random = Random.Default,
        passAndPlay: Boolean = false
    ): CribbageStep {
        if (state.phase != CribbagePhase.SHOW_REVIEW || state.outcome != MatchOutcome.ONGOING) return CribbageStep(state)
        val next = dealHand(
            dealer = state.dealer.other(),
            p1Score = state.playerOneScore,
            p2Score = state.playerTwoScore,
            handNumber = state.handNumber + 1,
            random = random,
            passAndPlay = passAndPlay
        )
        return CribbageStep(state = next, dealtNewHand = true)
    }

    /**
     * Scores a 4-card Cribbage hand (or crib) with the Starter card.
     * Returns (totalPoints, readableBreakdown).
     */
    fun scoreHand(fourCards: List<PlayingCard>, starter: PlayingCard, isCrib: Boolean): Pair<Int, String> {
        val all5 = fourCards + starter
        var fifteens = 0
        // Check all non-empty subsets of size 2..5
        val n = all5.size
        for (mask in 1 until (1 shl n)) {
            var sum = 0
            for (i in 0 until n) {
                if ((mask and (1 shl i)) != 0) sum += all5[i].rank.cribbageValue
            }
            if (sum == 15) fifteens += 2
        }

        // Pairs
        var pairs = 0
        for (i in 0 until n) {
            for (j in (i + 1) until n) {
                if (all5[i].rank == all5[j].rank) pairs += 2
            }
        }

        // Runs (longest consecutive rank chain of length >= 3, multiplied by rank multiplicities)
        val runs = runPoints(all5)

        // Flush
        val handSuit = fourCards.firstOrNull()?.suit
        val allFourSameSuit = handSuit != null && fourCards.all { it.suit == handSuit }
        val flush = when {
            allFourSameSuit && starter.suit == handSuit -> 5
            allFourSameSuit && !isCrib -> 4
            else -> 0
        }

        // Right Jack (Nobs)
        val nobs = if (fourCards.any { it.rank == Rank.JACK && it.suit == starter.suit }) 1 else 0

        val total = fifteens + pairs + runs + flush + nobs
        val parts = mutableListOf<String>()
        if (fifteens > 0) parts.add("15s: $fifteens")
        if (pairs > 0) parts.add("Pairs: $pairs")
        if (runs > 0) parts.add("Runs: $runs")
        if (flush > 0) parts.add("Flush: $flush")
        if (nobs > 0) parts.add("Nobs: 1")
        val summary = if (parts.isEmpty()) "Zero (Nineteen!)" else parts.joinToString(" · ")
        return total to summary
    }

    private fun scorePegPlay(seq: List<TrickPlay>, newCount: Int): Pair<Int, String> {
        var pts = 0
        val parts = mutableListOf<String>()
        if (newCount == 15) {
            pts += 2; parts.add("Fifteen +2")
        }
        if (newCount == 31) {
            pts += 2; parts.add("Thirty-one +2")
        }

        // Consecutive identical ranks from the end
        val lastRank = seq.last().card.rank
        var same = 1
        for (i in seq.lastIndex - 1 downTo 0) {
            if (seq[i].card.rank == lastRank) same++ else break
        }
        when (same) {
            2 -> { pts += 2; parts.add("Pair +2") }
            3 -> { pts += 6; parts.add("Pair Royal +6") }
            4 -> { pts += 12; parts.add("Double Pair Royal +12") }
        }

        // Trailing run of longest length >= 3 (cards in any order!)
        var bestRun = 0
        for (len in minOf(7, seq.size) downTo 3) {
            val tail = seq.takeLast(len).map { it.card.rank.pipValue }.sorted()
            var isRun = true
            for (k in 1 until tail.size) {
                if (tail[k] != tail[k - 1] + 1) {
                    isRun = false
                    break
                }
            }
            if (isRun) {
                bestRun = len
                break
            }
        }
        if (bestRun >= 3) {
            pts += bestRun
            parts.add("Run of $bestRun +$bestRun")
        }
        return pts to parts.joinToString(", ")
    }

    fun chooseBestCribDiscards(
        hand6: List<PlayingCard>,
        isDealer: Boolean,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): Set<String> {
        if (hand6.size < 2) return emptySet()
        if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.35f) {
            return hand6.shuffled(random).take(2).map { it.id }.toSet()
        }

        var bestScore = Double.NEGATIVE_INFINITY
        var bestPair = setOf(hand6[0].id, hand6[1].id)

        // Evaluate all 15 2-card discard combinations
        for (i in 0 until hand6.size) {
            for (j in (i + 1) until hand6.size) {
                val kept = hand6.filterIndexed { idx, _ -> idx != i && idx != j }
                val tossed = listOf(hand6[i], hand6[j])
                // Estimate kept hand score using 4-card self score + potential
                val baseVal = scoreFourCardBaseline(kept)
                val cribVal = estimateTwoCardCribValue(tossed)
                val total = baseVal + if (isDealer) cribVal * 0.7 else -cribVal * 0.55
                if (total > bestScore) {
                    bestScore = total
                    bestPair = setOf(hand6[i].id, hand6[j].id)
                }
            }
        }
        return bestPair
    }

    fun chooseBestPegCard(
        state: CribbageState,
        difficulty: Difficulty,
        random: Random = Random.Default
    ): PlayingCard? {
        val legal = legalPegCards(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()
        if (difficulty == Difficulty.NOVICE && random.nextFloat() < 0.35f) {
            return legal.random(random)
        }

        return legal.maxByOrNull { card ->
            val nextCount = state.runningCount + card.rank.cribbageValue
            val (immediatePts, _) = scorePegPlay(state.peggingSequence + TrickPlay(state.turn, card), nextCount)
            var score = immediatePts * 10
            // Avoid leading 5 or leaving count at 5 or 21!
            if (nextCount == 5) score -= 9
            if (nextCount == 21) score -= 7
            if (state.runningCount == 0 && card.rank.cribbageValue <= 4) score += 3
            if (difficulty == Difficulty.MASTER && nextCount >= 22 && nextCount <= 29) score += 2
            score
        }
    }

    fun computeHint(state: CribbageState): CribbageState = when (state.phase) {
        CribbagePhase.DISCARD_TO_CRIB -> {
            val best = chooseBestCribDiscards(state.handFor(state.turn), state.dealer == state.turn, Difficulty.MASTER, Random(1))
            state.copy(hintCardIds = best)
        }
        CribbagePhase.PEGGING -> {
            val best = chooseBestPegCard(state, Difficulty.MASTER, Random(1))
            state.copy(hintCardIds = best?.let { setOf(it.id) } ?: emptySet())
        }
        CribbagePhase.SHOW_REVIEW -> state
    }

    /** Run points for a group of cards, counting double/triple runs (e.g. 3-4-4-5 = 8). */
    private fun runPoints(cards: List<PlayingCard>): Int {
        val rankCounts = IntArray(14)
        cards.forEach { rankCounts[it.rank.pipValue]++ }
        var runs = 0
        var r = 1
        while (r <= 13) {
            if (rankCounts[r] > 0) {
                var end = r
                var mult = 1
                while (end <= 13 && rankCounts[end] > 0) {
                    mult *= rankCounts[end]
                    end++
                }
                val len = end - r
                if (len >= 3) runs += len * mult
                r = end
            } else {
                r++
            }
        }
        return runs
    }

    private fun scoreFourCardBaseline(cards: List<PlayingCard>): Double {
        var pts = 0.0
        for (mask in 1 until (1 shl cards.size)) {
            var sum = 0
            for (i in cards.indices) if ((mask and (1 shl i)) != 0) sum += cards[i].rank.cribbageValue
            if (sum == 15) pts += 2.0
        }
        for (i in cards.indices) {
            for (j in (i + 1) until cards.size) {
                if (cards[i].rank == cards[j].rank) pts += 2.0
            }
        }
        pts += runPoints(cards).toDouble()
        if (cards.all { it.suit == cards.first().suit }) pts += 4.0
        // Slight bonus for holding 5s and connectors
        pts += cards.count { it.rank == Rank.FIVE } * 1.1
        return pts
    }

    private fun estimateTwoCardCribValue(tossed: List<PlayingCard>): Double {
        var v = 0.0
        if (tossed[0].rank.cribbageValue + tossed[1].rank.cribbageValue == 15) v += 2.5
        if (tossed[0].rank == tossed[1].rank) v += 2.0
        val diff = kotlin.math.abs(tossed[0].rank.pipValue - tossed[1].rank.pipValue)
        if (diff == 1) v += 1.2
        if (tossed.any { it.rank == Rank.FIVE }) v += 1.8
        if (tossed[0].suit == tossed[1].suit) v += 0.4
        return v
    }

    private fun checkWin(p1: Int, p2: Int): MatchOutcome = when {
        p1 >= TARGET_SCORE && p2 >= TARGET_SCORE -> if (p1 >= p2) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.PLAYER_TWO_WIN
        p1 >= TARGET_SCORE -> MatchOutcome.PLAYER_ONE_WIN
        p2 >= TARGET_SCORE -> MatchOutcome.PLAYER_TWO_WIN
        else -> MatchOutcome.ONGOING
    }
}
