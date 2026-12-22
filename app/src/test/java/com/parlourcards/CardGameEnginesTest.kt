package com.parlourcards

import com.parlourcards.engine.*
import com.parlourcards.model.Difficulty
import com.parlourcards.model.MatchOutcome
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CardGameEnginesTest {

    @Test
    fun crazyEightsWildAndPlayFlow() {
        val state = CrazyEightsEngine.initialState(Random(42))
        assertEquals(7, state.playerOneHand.size)
        assertEquals(7, state.playerTwoHand.size)
        assertNotEquals(Rank.EIGHT, state.topDiscard.rank)

        // Inject a wild 8 into P1 hand and play it with a declared suit
        val wildEight = PlayingCard(Suit.SPADES, Rank.EIGHT)
        val seeded = state.copy(playerOneHand = listOf(wildEight, PlayingCard(Suit.HEARTS, Rank.KING)))
        val step = CrazyEightsEngine.playCard(seeded, wildEight)
        assertTrue(step.playedWild)
        assertTrue(step.state.pendingWildChoice)

        val chosen = CrazyEightsEngine.chooseWildSuit(step.state, Suit.HEARTS)
        assertFalse(chosen.pendingWildChoice)
        assertEquals(Suit.HEARTS, chosen.activeSuit)
        assertEquals(CardSeat.PLAYER_TWO, chosen.turn)
    }

    @Test
    fun goFishTransfersMatchingCardsAndCompletesBooks() {
        val threeKings = listOf(
            PlayingCard(Suit.CLUBS, Rank.KING),
            PlayingCard(Suit.DIAMONDS, Rank.KING),
            PlayingCard(Suit.HEARTS, Rank.KING),
            PlayingCard(Suit.CLUBS, Rank.TWO)
        )
        val oppKing = listOf(
            PlayingCard(Suit.SPADES, Rank.KING),
            PlayingCard(Suit.SPADES, Rank.NINE)
        )
        val state = GoFishState(
            pond = listOf(PlayingCard(Suit.HEARTS, Rank.FIVE)),
            playerOneHand = threeKings,
            playerTwoHand = oppKing
        )
        val step = GoFishEngine.askForRank(state, Rank.KING)
        assertTrue(step.gotMatch)
        assertEquals(listOf(Rank.KING), step.completedBooks)
        assertEquals(listOf(Rank.KING), step.state.playerOneBooks)
        assertEquals(CardSeat.PLAYER_ONE, step.state.turn) // Earned bonus turn!
    }

    @Test
    fun warResolvesClashesAndHighStakesWars() {
        val init = WarEngine.initialState(Random(12))
        assertEquals(26, init.playerOneTotal)
        assertEquals(26, init.playerTwoTotal)

        // Seed a guaranteed tie followed by a clear War win for Player 1
        val seeded = WarState(
            playerOneDraw = listOf(
                PlayingCard(Suit.SPADES, Rank.QUEEN), // ties Q♥ -> WAR!
                PlayingCard(Suit.CLUBS, Rank.TWO),
                PlayingCard(Suit.CLUBS, Rank.THREE),
                PlayingCard(Suit.CLUBS, Rank.FOUR),
                PlayingCard(Suit.SPADES, Rank.ACE)    // champion Ace beats King!
            ),
            playerTwoDraw = listOf(
                PlayingCard(Suit.HEARTS, Rank.QUEEN),
                PlayingCard(Suit.DIAMONDS, Rank.FIVE),
                PlayingCard(Suit.DIAMONDS, Rank.SIX),
                PlayingCard(Suit.DIAMONDS, Rank.SEVEN),
                PlayingCard(Suit.HEARTS, Rank.KING)
            )
        )
        val tieStep = WarEngine.flipBattle(seeded, Random(1))
        assertTrue(tieStep.triggeredWar)
        assertEquals(WarPhase.WAR_STAKES, tieStep.state.phase)
        assertEquals(2, tieStep.state.stakesPile.size)

        val warStep = WarEngine.flipBattle(tieStep.state, Random(1))
        assertTrue(warStep.resolvedWar)
        assertEquals(CardSeat.PLAYER_ONE, warStep.winner)
        assertEquals(10, warStep.state.lastSpoilsWon)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, warStep.state.outcome)
    }

    @Test
    fun spadesBiddingTrickTakingAndScoring() {
        val initial = SpadesEngine.initialState(Random(7))
        assertEquals(13, initial.playerOneHand.size)
        assertEquals(13, initial.playerTwoHand.size)

        val afterP1Bid = SpadesEngine.submitBid(initial, 6)
        val aiBid = SpadesEngine.estimateBid(afterP1Bid.playerTwoHand, Difficulty.CLUB, Random(7))
        val ready = SpadesEngine.submitBid(afterP1Bid, aiBid)
        assertEquals(SpadesPhase.PLAYING, ready.phase)

        val legalLead = SpadesEngine.legalCards(ready)
        assertTrue(legalLead.isNotEmpty())
        assertTrue(legalLead.all { it.suit != Suit.SPADES }) // Spades not yet broken!

        val step1 = SpadesEngine.playCard(ready, legalLead.first())
        val aiCard = SpadesEngine.chooseBestCard(step1.state, Difficulty.CLUB, Random(7))
        assertNotNull(aiCard)
        val step2 = SpadesEngine.playCard(step1.state, aiCard!!)
        assertTrue(step2.trickCompleted)
        val swept = SpadesEngine.sweepCompletedTrick(step2.state)
        assertEquals(1, swept.playerOneTricks + swept.playerTwoTricks)

        assertEquals(62, SpadesEngine.scoreBid(6, 8))
        assertEquals(-60, SpadesEngine.scoreBid(6, 5))
    }

    @Test
    fun ginRummyOptimalMeldsAndGinDetection() {
        // Pure Gin hand: 3-card run (4-5-6 Hearts), 3-card set (9s), 4-card run (J-Q-K-10 Spades)
        val ginHand = listOf(
            PlayingCard(Suit.HEARTS, Rank.FOUR),
            PlayingCard(Suit.HEARTS, Rank.FIVE),
            PlayingCard(Suit.HEARTS, Rank.SIX),
            PlayingCard(Suit.CLUBS, Rank.NINE),
            PlayingCard(Suit.DIAMONDS, Rank.NINE),
            PlayingCard(Suit.SPADES, Rank.NINE),
            PlayingCard(Suit.SPADES, Rank.TEN),
            PlayingCard(Suit.SPADES, Rank.JACK),
            PlayingCard(Suit.SPADES, Rank.QUEEN),
            PlayingCard(Suit.SPADES, Rank.KING)
        )
        val sol = GinRummyEngine.solveMelds(ginHand)
        assertEquals(0, sol.deadwoodPoints)
        assertEquals(3, sol.melds.size)
        assertTrue(sol.deadwood.isEmpty())
    }

    @Test
    fun cribbageScoresFamousTwentyNineHandAndPegging() {
        // Famous maximum 29-point Cribbage hand: 5♣, 5♦, 5♥, J♠ with Starter 5♠
        val hand = listOf(
            PlayingCard(Suit.CLUBS, Rank.FIVE),
            PlayingCard(Suit.DIAMONDS, Rank.FIVE),
            PlayingCard(Suit.HEARTS, Rank.FIVE),
            PlayingCard(Suit.SPADES, Rank.JACK)
        )
        val starter = PlayingCard(Suit.SPADES, Rank.FIVE)
        val (pts, _) = CribbageEngine.scoreHand(hand, starter, isCrib = false)
        assertEquals(29, pts)

        // Verify initial deal and AI crib discard + pegging play
        val init = CribbageEngine.initialState(Random(99))
        assertEquals(6, init.playerOneHand.size)
        val p1Discards = CribbageEngine.chooseBestCribDiscards(init.playerOneHand, isDealer = false, Difficulty.CLUB, Random(99))
        val afterP1 = CribbageEngine.commitCribDiscard(init, p1Discards).state
        val p2Discards = CribbageEngine.chooseBestCribDiscards(afterP1.playerTwoHand, isDealer = true, Difficulty.CLUB, Random(99))
        val pegReady = CribbageEngine.commitCribDiscard(afterP1, p2Discards).state
        assertEquals(CribbagePhase.PEGGING, pegReady.phase)
        assertNotNull(pegReady.starter)
        assertEquals(4, pegReady.crib.size)
    }
}
