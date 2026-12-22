package com.example

import com.example.data.ParlorSettings
import com.example.engine.*
import com.example.model.MatchOutcome
import com.example.model.PlayMode
import com.example.viewmodel.ActiveTableState
import com.example.viewmodel.ParlorUiState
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
        val tossed = CribbageEngine.chooseBestCribDiscards(hand, isDealer = true, difficulty = com.example.model.Difficulty.MASTER)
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
}
