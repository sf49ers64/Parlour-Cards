package com.parlourcards

import com.parlourcards.data.ParlorSettings
import com.parlourcards.engine.*
import com.parlourcards.model.MatchOutcome
import com.parlourcards.model.PlayMode
import com.parlourcards.viewmodel.ActiveTableState
import com.parlourcards.viewmodel.ParlorUiState
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ReviewFixesTest {

    private fun crazyTable(turn: CardSeat, outcome: MatchOutcome = MatchOutcome.ONGOING) =
        ActiveTableState.CrazyEights(CrazyEightsEngine.initialState(Random(7)).copy(turn = turn, outcome = outcome))

    @Test
    fun undoBlockedOnceMatchIsOver() {
        val state = ParlorUiState(
            activeTable = crazyTable(CardSeat.PLAYER_ONE, MatchOutcome.PLAYER_TWO_WIN),
            undoStack = listOf(crazyTable(CardSeat.PLAYER_ONE))
        )
        assertFalse(state.canUndo)
    }

    @Test
    fun undoBlockedBehindPassAndPlayCover() {
        val state = ParlorUiState(
            settings = ParlorSettings(playMode = PlayMode.PASS_AND_PLAY),
            activeTable = crazyTable(CardSeat.PLAYER_TWO),
            undoStack = listOf(crazyTable(CardSeat.PLAYER_ONE)),
            awaitingPassReveal = true
        )
        assertFalse(state.canUndo)
        // Even after Player 2 reveals their hand, they can't roll back to Player 1's hand.
        assertFalse(state.copy(awaitingPassReveal = false).canUndo)
    }

    @Test
    fun undoStillWorksForYourOwnMove() {
        val vsRival = ParlorUiState(
            activeTable = crazyTable(CardSeat.PLAYER_ONE),
            undoStack = listOf(crazyTable(CardSeat.PLAYER_ONE))
        )
        assertTrue(vsRival.canUndo)
        val passAndPlaySameSeat = vsRival.copy(settings = ParlorSettings(playMode = PlayMode.PASS_AND_PLAY))
        assertTrue(passAndPlaySameSeat.canUndo)
    }

    @Test
    fun goFishOnlySaysGoAgainWhenTurnStays() {
        // P1 takes the last 9 from P2; P1 then holds nothing else to keep the turn and pond is empty.
        val state = GoFishState(
            pond = emptyList(),
            playerOneHand = listOf(PlayingCard(Suit.CLUBS, Rank.NINE)),
            playerTwoHand = listOf(PlayingCard(Suit.HEARTS, Rank.NINE), PlayingCard(Suit.HEARTS, Rank.TWO))
        )
        val step = GoFishEngine.askForRank(state, Rank.NINE)
        assertTrue(step.gotMatch)
        assertEquals(CardSeat.PLAYER_ONE, step.state.turn)
        assertTrue(step.state.statusNote.contains("Go again"))

        val ending = state.copy(
            playerOneHand = listOf(PlayingCard(Suit.CLUBS, Rank.NINE), PlayingCard(Suit.DIAMONDS, Rank.NINE), PlayingCard(Suit.SPADES, Rank.NINE)),
            playerTwoHand = listOf(PlayingCard(Suit.HEARTS, Rank.NINE))
        )
        val endStep = GoFishEngine.askForRank(ending, Rank.NINE)
        assertNotEquals(MatchOutcome.ONGOING, endStep.state.outcome)
        assertFalse(endStep.state.statusNote.contains("Go again"))
    }

    @Test
    fun cribbageAiKeepsLowRunInsteadOfTossingIt() {
        // 2-3-4 run plus a stray 9 and 10, plus a King. Keeping 2-3-4-9 (run of 3) beats breaking the run.
        val hand = listOf(
            PlayingCard(Suit.CLUBS, Rank.TWO),
            PlayingCard(Suit.HEARTS, Rank.THREE),
            PlayingCard(Suit.SPADES, Rank.FOUR),
            PlayingCard(Suit.DIAMONDS, Rank.NINE),
            PlayingCard(Suit.CLUBS, Rank.KING),
            PlayingCard(Suit.HEARTS, Rank.QUEEN)
        )
        val tossed = CribbageEngine.chooseBestCribDiscards(hand, isDealer = true, difficulty = com.parlourcards.model.Difficulty.MASTER)
        val runIds = hand.take(3).map { it.id }.toSet()
        assertTrue("AI broke up the 2-3-4 run: $tossed", tossed.none { it in runIds })
    }

    @Test
    fun cribbageDoubleRunStillScores() {
        val (pts, _) = CribbageEngine.scoreHand(
            listOf(PlayingCard(Suit.CLUBS, Rank.THREE), PlayingCard(Suit.HEARTS, Rank.THREE), PlayingCard(Suit.SPADES, Rank.FOUR), PlayingCard(Suit.DIAMONDS, Rank.FIVE)),
            PlayingCard(Suit.CLUBS, Rank.KING),
            isCrib = false
        )
        // Double run of 3 = 6, pair = 2, fifteens: 5+K and 3+3+4+5 = 4. Total 12.
        assertEquals(12, pts)
    }

    @Test
    fun warTieOutReportsActualPlayerWhoRanOut() {
        // Player 1 has only 1 card, Player 2 has 2 cards, and their top cards tie.
        val p1OutState = WarState(
            playerOneDraw = listOf(PlayingCard(Suit.SPADES, Rank.TEN)),
            playerTwoDraw = listOf(PlayingCard(Suit.HEARTS, Rank.TEN), PlayingCard(Suit.CLUBS, Rank.ACE))
        )
        val p1OutStep = WarEngine.flipBattle(p1OutState, Random(1), passAndPlay = false)
        assertEquals(MatchOutcome.PLAYER_TWO_WIN, p1OutStep.state.outcome)
        assertTrue(p1OutStep.state.statusNote.contains("You ran out of cards"))

        val p1OutPassStep = WarEngine.flipBattle(p1OutState, Random(1), passAndPlay = true)
        assertTrue(p1OutPassStep.state.statusNote.contains("Player 1 ran out of cards"))

        // Player 2 runs out on a tie
        val p2OutState = WarState(
            playerOneDraw = listOf(PlayingCard(Suit.SPADES, Rank.TEN), PlayingCard(Suit.CLUBS, Rank.ACE)),
            playerTwoDraw = listOf(PlayingCard(Suit.HEARTS, Rank.TEN))
        )
        val p2OutStep = WarEngine.flipBattle(p2OutState, Random(1), passAndPlay = false)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, p2OutStep.state.outcome)
        assertTrue(p2OutStep.state.statusNote.contains("Rival ran out of cards"))
    }

    @Test
    fun passAndPlayUsesSeatLabelsAcrossEngines() {
        val goFish = GoFishState(
            pond = listOf(PlayingCard(Suit.HEARTS, Rank.FIVE)),
            playerOneHand = listOf(PlayingCard(Suit.CLUBS, Rank.KING)),
            playerTwoHand = listOf(PlayingCard(Suit.SPADES, Rank.KING), PlayingCard(Suit.SPADES, Rank.TWO))
        )
        val gfStep = GoFishEngine.askForRank(goFish, Rank.KING, passAndPlay = true)
        assertTrue(gfStep.state.statusNote.contains("Player 1 claimed"))
        assertFalse(gfStep.state.statusNote.contains("You"))

        val spades = SpadesEngine.initialState(Random(7))
        val afterBid = SpadesEngine.submitBid(spades, 5, passAndPlay = true)
        assertTrue(afterBid.statusNote.contains("Player 1 bid 5"))
        assertTrue(afterBid.statusNote.contains("Player 2's bid"))

        val cribbage = CribbageEngine.initialState(Random(99), passAndPlay = true)
        assertTrue(cribbage.statusNote.contains("Player 2's Crib"))
    }

    @Test
    fun aiCribbageStarterCutFlagsHiddenCardReveal() {
        val init = CribbageEngine.initialState(Random(99))
        val p1Discards = init.playerOneHand.take(2).map { it.id }.toSet()
        val afterP1 = CribbageEngine.commitCribDiscard(init, p1Discards).state
        val aiResult = com.parlourcards.viewmodel.ParlorViewModel.executeAiStep(
            ActiveTableState.Cribbage(afterP1),
            com.parlourcards.model.Difficulty.CLUB
        )
        assertTrue(aiResult.revealsHiddenCards)
    }
}
