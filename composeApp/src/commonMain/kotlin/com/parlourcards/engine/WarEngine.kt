package com.parlourcards.engine

import com.parlourcards.model.MatchOutcome
import kotlin.random.Random

enum class WarPhase {
    READY,
    WAR_STAKES
}

data class WarState(
    val playerOneDraw: List<PlayingCard>,
    val playerOneWon: List<PlayingCard> = emptyList(),
    val playerTwoDraw: List<PlayingCard>,
    val playerTwoWon: List<PlayingCard> = emptyList(),
    val phase: WarPhase = WarPhase.READY,
    val p1BattleCard: PlayingCard? = null,
    val p2BattleCard: PlayingCard? = null,
    val stakesPile: List<PlayingCard> = emptyList(),
    val p1FaceDownCount: Int = 0,
    val p2FaceDownCount: Int = 0,
    val lastWinner: CardSeat? = null,
    val lastSpoilsWon: Int = 0,
    val battlesFought: Int = 0,
    val warsFought: Int = 0,
    val hintAction: Boolean = false,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "26 cards each, Aces high! Tap Flip Card to clash."
) {
    val playerOneTotal: Int get() = playerOneDraw.size + playerOneWon.size
    val playerTwoTotal: Int get() = playerTwoDraw.size + playerTwoWon.size
}

data class WarStep(
    val state: WarState,
    val triggeredWar: Boolean = false,
    val resolvedWar: Boolean = false,
    val reshuffledDeck: Boolean = false,
    val winner: CardSeat? = null
)

object WarEngine {
    fun initialState(random: Random = Random.Default): WarState {
        val deck = DeckFactory.standardDeck(random)
        return WarState(
            playerOneDraw = deck.subList(0, 26),
            playerTwoDraw = deck.subList(26, 52),
            statusNote = "26 cards each, Aces high! Tap Flip Card to open battle."
        )
    }

    fun flipBattle(
        state: WarState,
        random: Random = Random.Default,
        passAndPlay: Boolean = false
    ): WarStep {
        if (state.outcome != MatchOutcome.ONGOING) return WarStep(state)

        return if (state.phase == WarPhase.READY) {
            resolveStandardClash(state, random, passAndPlay)
        } else {
            resolveWarClash(state, random, passAndPlay)
        }
    }

    /**
     * Plays up to [maxBattles] rapid clashes, halting immediately if a WAR tie occurs
     * or if either side captures all 52 cards.
     */
    fun skirmishFast(
        state: WarState,
        maxBattles: Int = 5,
        random: Random = Random.Default,
        passAndPlay: Boolean = false
    ): WarStep {
        if (state.outcome != MatchOutcome.ONGOING) return WarStep(state)
        var current = state
        var lastStep = WarStep(state)
        var anyReshuffle = false
        for (i in 0 until maxBattles) {
            if (current.outcome != MatchOutcome.ONGOING) break
            val step = flipBattle(current, random, passAndPlay)
            lastStep = step
            current = step.state
            if (step.reshuffledDeck) anyReshuffle = true
            if (step.triggeredWar) break
        }
        return lastStep.copy(reshuffledDeck = anyReshuffle)
    }

    private fun resolveStandardClash(
        state: WarState,
        random: Random,
        passAndPlay: Boolean
    ): WarStep {
        var reshuffled = false
        val pull1 = drawCard(state.playerOneDraw, state.playerOneWon, random)
        val pull2 = drawCard(state.playerTwoDraw, state.playerTwoWon, random)
        if (pull1.reshuffled || pull2.reshuffled) reshuffled = true

        if (pull1.card == null || pull2.card == null) {
            val outcome = when {
                pull1.card == null && pull2.card == null -> MatchOutcome.DRAW
                pull1.card == null -> MatchOutcome.PLAYER_TWO_WIN
                else -> MatchOutcome.PLAYER_ONE_WIN
            }
            return WarStep(
                state = state.copy(
                    outcome = outcome,
                    hintAction = false,
                    statusNote = "All 52 cards captured!"
                )
            )
        }

        val c1 = pull1.card
        val c2 = pull2.card
        val pot = listOf(c1, c2)
        val cmp = c1.rank.spadesOrder.compareTo(c2.rank.spadesOrder)
        val p1Name = CardSeat.PLAYER_ONE.subjectLabel(passAndPlay)
        val p2Name = CardSeat.PLAYER_TWO.subjectLabel(passAndPlay)

        return when {
            cmp > 0 -> {
                val p1Won = pull1.remainingWon + pot
                val p2Total = pull2.remainingDraw.size + pull2.remainingWon.size
                val outcome = if (p2Total == 0) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.ONGOING
                val claimVerb = CardSeat.PLAYER_ONE.verb(passAndPlay, "claim", "claims")
                WarStep(
                    state = state.copy(
                        playerOneDraw = pull1.remainingDraw,
                        playerOneWon = p1Won,
                        playerTwoDraw = pull2.remainingDraw,
                        playerTwoWon = pull2.remainingWon,
                        phase = WarPhase.READY,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = emptyList(),
                        p1FaceDownCount = 0,
                        p2FaceDownCount = 0,
                        lastWinner = CardSeat.PLAYER_ONE,
                        lastSpoilsWon = 2,
                        battlesFought = state.battlesFought + 1,
                        hintAction = false,
                        outcome = outcome,
                        statusNote = if (outcome == MatchOutcome.PLAYER_ONE_WIN) {
                            "${c1.shortLabel} beats ${c2.shortLabel} — $p1Name captured the entire deck!"
                        } else {
                            "${c1.shortLabel} beats ${c2.shortLabel} — $p1Name $claimVerb 2 cards!"
                        }
                    ),
                    reshuffledDeck = reshuffled,
                    winner = CardSeat.PLAYER_ONE
                )
            }
            cmp < 0 -> {
                val p2Won = pull2.remainingWon + pot
                val p1Total = pull1.remainingDraw.size + pull1.remainingWon.size
                val outcome = if (p1Total == 0) MatchOutcome.PLAYER_TWO_WIN else MatchOutcome.ONGOING
                WarStep(
                    state = state.copy(
                        playerOneDraw = pull1.remainingDraw,
                        playerOneWon = pull1.remainingWon,
                        playerTwoDraw = pull2.remainingDraw,
                        playerTwoWon = p2Won,
                        phase = WarPhase.READY,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = emptyList(),
                        p1FaceDownCount = 0,
                        p2FaceDownCount = 0,
                        lastWinner = CardSeat.PLAYER_TWO,
                        lastSpoilsWon = 2,
                        battlesFought = state.battlesFought + 1,
                        hintAction = false,
                        outcome = outcome,
                        statusNote = if (outcome == MatchOutcome.PLAYER_TWO_WIN) {
                            "${c2.shortLabel} beats ${c1.shortLabel} — $p2Name captured all 52 cards!"
                        } else {
                            "${c2.shortLabel} beats ${c1.shortLabel} — $p2Name claims 2 cards."
                        }
                    ),
                    reshuffledDeck = reshuffled,
                    winner = CardSeat.PLAYER_TWO
                )
            }
            else -> {
                // TIE -> WAR!
                val p1Rem = pull1.remainingDraw.size + pull1.remainingWon.size
                val p2Rem = pull2.remainingDraw.size + pull2.remainingWon.size
                if (p1Rem == 0 || p2Rem == 0) {
                    val outcome = when {
                        p1Rem == 0 && p2Rem == 0 -> MatchOutcome.DRAW
                        p1Rem == 0 -> MatchOutcome.PLAYER_TWO_WIN
                        else -> MatchOutcome.PLAYER_ONE_WIN
                    }
                    val exhaustedNote = when {
                        p1Rem == 0 && p2Rem == 0 -> "both players ran out of cards to fight!"
                        p1Rem == 0 -> "$p1Name ran out of cards to fight!"
                        else -> "$p2Name ran out of cards to fight!"
                    }
                    return WarStep(
                        state = state.copy(
                            playerOneDraw = pull1.remainingDraw,
                            playerOneWon = pull1.remainingWon,
                            playerTwoDraw = pull2.remainingDraw,
                            playerTwoWon = pull2.remainingWon,
                            p1BattleCard = c1,
                            p2BattleCard = c2,
                            stakesPile = pot,
                            battlesFought = state.battlesFought + 1,
                            warsFought = state.warsFought + 1,
                            hintAction = false,
                            outcome = outcome,
                            statusNote = "WAR tied on ${c1.rank.label}s — $exhaustedNote"
                        ),
                        triggeredWar = true,
                        reshuffledDeck = reshuffled
                    )
                }

                WarStep(
                    state = state.copy(
                        playerOneDraw = pull1.remainingDraw,
                        playerOneWon = pull1.remainingWon,
                        playerTwoDraw = pull2.remainingDraw,
                        playerTwoWon = pull2.remainingWon,
                        phase = WarPhase.WAR_STAKES,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = pot,
                        p1FaceDownCount = 0,
                        p2FaceDownCount = 0,
                        lastWinner = null,
                        lastSpoilsWon = 0,
                        battlesFought = state.battlesFought + 1,
                        warsFought = state.warsFought + 1,
                        hintAction = false,
                        statusNote = "WAR! Tied ${c1.rank.label}s — tap Wage War to stake 3 face-down & flip!"
                    ),
                    triggeredWar = true,
                    reshuffledDeck = reshuffled
                )
            }
        }
    }

    private fun resolveWarClash(
        state: WarState,
        random: Random,
        passAndPlay: Boolean
    ): WarStep {
        var reshuffled = false
        var p1Draw = state.playerOneDraw
        var p1Won = state.playerOneWon
        var p2Draw = state.playerTwoDraw
        var p2Won = state.playerTwoWon

        val newStakes = state.stakesPile.toMutableList()

        // Each player puts up to 3 face-down cards while keeping at least 1 card as their champion
        val p1Avail = p1Draw.size + p1Won.size
        val p2Avail = p2Draw.size + p2Won.size
        if (p1Avail == 0 || p2Avail == 0) {
            val outcome = when {
                p1Avail == 0 && p2Avail == 0 -> MatchOutcome.DRAW
                p1Avail == 0 -> MatchOutcome.PLAYER_TWO_WIN
                else -> MatchOutcome.PLAYER_ONE_WIN
            }
            return WarStep(state = state.copy(outcome = outcome, phase = WarPhase.READY, hintAction = false))
        }

        val p1DownCount = minOf(3, (p1Avail - 1).coerceAtLeast(0))
        val p2DownCount = minOf(3, (p2Avail - 1).coerceAtLeast(0))

        repeat(p1DownCount) {
            val pull = drawCard(p1Draw, p1Won, random)
            if (pull.reshuffled) reshuffled = true
            p1Draw = pull.remainingDraw
            p1Won = pull.remainingWon
            pull.card?.let { newStakes.add(it) }
        }
        repeat(p2DownCount) {
            val pull = drawCard(p2Draw, p2Won, random)
            if (pull.reshuffled) reshuffled = true
            p2Draw = pull.remainingDraw
            p2Won = pull.remainingWon
            pull.card?.let { newStakes.add(it) }
        }

        // Now draw each player's face-up War champion card
        val champ1 = drawCard(p1Draw, p1Won, random)
        if (champ1.reshuffled) reshuffled = true
        p1Draw = champ1.remainingDraw
        p1Won = champ1.remainingWon

        val champ2 = drawCard(p2Draw, p2Won, random)
        if (champ2.reshuffled) reshuffled = true
        p2Draw = champ2.remainingDraw
        p2Won = champ2.remainingWon

        val c1 = champ1.card ?: return WarStep(state.copy(outcome = MatchOutcome.PLAYER_TWO_WIN))
        val c2 = champ2.card ?: return WarStep(state.copy(outcome = MatchOutcome.PLAYER_ONE_WIN))
        newStakes.add(c1)
        newStakes.add(c2)

        val cmp = c1.rank.spadesOrder.compareTo(c2.rank.spadesOrder)
        val p1Name = CardSeat.PLAYER_ONE.subjectLabel(passAndPlay)
        val p2Name = CardSeat.PLAYER_TWO.subjectLabel(passAndPlay)

        return when {
            cmp > 0 -> {
                val updatedP1Won = p1Won + newStakes
                val p2Total = p2Draw.size + p2Won.size
                val outcome = if (p2Total == 0) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.ONGOING
                val sweepVerb = CardSeat.PLAYER_ONE.verb(passAndPlay, "sweep", "sweeps")
                WarStep(
                    state = state.copy(
                        playerOneDraw = p1Draw,
                        playerOneWon = updatedP1Won,
                        playerTwoDraw = p2Draw,
                        playerTwoWon = p2Won,
                        phase = WarPhase.READY,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = emptyList(),
                        p1FaceDownCount = state.p1FaceDownCount + p1DownCount,
                        p2FaceDownCount = state.p2FaceDownCount + p2DownCount,
                        lastWinner = CardSeat.PLAYER_ONE,
                        lastSpoilsWon = newStakes.size,
                        hintAction = false,
                        outcome = outcome,
                        statusNote = "WAR WON! ${c1.shortLabel} conquers ${c2.shortLabel} — $p1Name $sweepVerb ${newStakes.size} cards!"
                    ),
                    resolvedWar = true,
                    reshuffledDeck = reshuffled,
                    winner = CardSeat.PLAYER_ONE
                )
            }
            cmp < 0 -> {
                val updatedP2Won = p2Won + newStakes
                val p1Total = p1Draw.size + p1Won.size
                val outcome = if (p1Total == 0) MatchOutcome.PLAYER_TWO_WIN else MatchOutcome.ONGOING
                val warPrefix = if (passAndPlay) "WAR WON!" else "WAR LOST!"
                WarStep(
                    state = state.copy(
                        playerOneDraw = p1Draw,
                        playerOneWon = p1Won,
                        playerTwoDraw = p2Draw,
                        playerTwoWon = updatedP2Won,
                        phase = WarPhase.READY,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = emptyList(),
                        p1FaceDownCount = state.p1FaceDownCount + p1DownCount,
                        p2FaceDownCount = state.p2FaceDownCount + p2DownCount,
                        lastWinner = CardSeat.PLAYER_TWO,
                        lastSpoilsWon = newStakes.size,
                        hintAction = false,
                        outcome = outcome,
                        statusNote = "$warPrefix ${c2.shortLabel} tops ${c1.shortLabel} — $p2Name sweeps ${newStakes.size} cards."
                    ),
                    resolvedWar = true,
                    reshuffledDeck = reshuffled,
                    winner = CardSeat.PLAYER_TWO
                )
            }
            else -> {
                // DOUBLE WAR!!
                val p1Total = p1Draw.size + p1Won.size
                val p2Total = p2Draw.size + p2Won.size
                if (p1Total == 0 || p2Total == 0) {
                    val outcome = when {
                        p1Total == 0 && p2Total == 0 -> MatchOutcome.DRAW
                        p1Total == 0 -> MatchOutcome.PLAYER_TWO_WIN
                        else -> MatchOutcome.PLAYER_ONE_WIN
                    }
                    val exhaustedNote = when {
                        p1Total == 0 && p2Total == 0 -> "both players have no cards left!"
                        p1Total == 0 -> "$p1Name ${CardSeat.PLAYER_ONE.verb(passAndPlay, "have", "has")} no cards left!"
                        else -> "$p2Name has no cards left!"
                    }
                    return WarStep(
                        state = state.copy(
                            playerOneDraw = p1Draw,
                            playerOneWon = p1Won,
                            playerTwoDraw = p2Draw,
                            playerTwoWon = p2Won,
                            phase = WarPhase.READY,
                            p1BattleCard = c1,
                            p2BattleCard = c2,
                            stakesPile = newStakes,
                            outcome = outcome,
                            statusNote = "DOUBLE WAR on ${c1.rank.label}s — $exhaustedNote"
                        ),
                        triggeredWar = true,
                        reshuffledDeck = reshuffled
                    )
                }
                WarStep(
                    state = state.copy(
                        playerOneDraw = p1Draw,
                        playerOneWon = p1Won,
                        playerTwoDraw = p2Draw,
                        playerTwoWon = p2Won,
                        phase = WarPhase.WAR_STAKES,
                        p1BattleCard = c1,
                        p2BattleCard = c2,
                        stakesPile = newStakes,
                        p1FaceDownCount = state.p1FaceDownCount + p1DownCount,
                        p2FaceDownCount = state.p2FaceDownCount + p2DownCount,
                        warsFought = state.warsFought + 1,
                        hintAction = false,
                        statusNote = "DOUBLE WAR! Another ${c1.rank.label} tie — ${newStakes.size} cards on the felt!"
                    ),
                    triggeredWar = true,
                    reshuffledDeck = reshuffled
                )
            }
        }
    }

    private data class DrawPull(
        val card: PlayingCard?,
        val remainingDraw: List<PlayingCard>,
        val remainingWon: List<PlayingCard>,
        val reshuffled: Boolean
    )

    private fun drawCard(
        draw: List<PlayingCard>,
        won: List<PlayingCard>,
        random: Random
    ): DrawPull {
        if (draw.isNotEmpty()) {
            return DrawPull(draw.first(), draw.drop(1), won, reshuffled = false)
        }
        if (won.isNotEmpty()) {
            val fresh = won.shuffled(random)
            return DrawPull(fresh.first(), fresh.drop(1), emptyList(), reshuffled = true)
        }
        return DrawPull(null, emptyList(), emptyList(), reshuffled = false)
    }
}
