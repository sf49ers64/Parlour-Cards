package com.parlourcards.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parlourcards.engine.*
import com.parlourcards.model.MatchOutcome
import com.parlourcards.model.PlayMode
import com.parlourcards.ui.theme.*

@Composable
fun SpadesTableView(
    state: SpadesState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onSubmitBid: (Int) -> Unit,
    onPlayCard: (PlayingCard) -> Unit
) {
    val viewingSeat = if (playMode == PlayMode.PASS_AND_PLAY) state.turn else CardSeat.PLAYER_ONE
    val myHand = state.handFor(viewingSeat)
    val oppHand = state.handFor(viewingSeat.other())
    val isMyTurn = state.turn == viewingSeat && !isRivalThinking && state.outcome == MatchOutcome.ONGOING

    val myBid = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerOneBid else state.playerTwoBid
    val oppBid = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerTwoBid else state.playerOneBid
    val myTricks = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerOneTricks else state.playerTwoTricks
    val oppTricks = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerTwoTricks else state.playerOneTricks

    FeltTableFrame {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OpponentCardFan(
                cardCount = oppHand.size,
                label = if (playMode == PlayMode.VS_RIVAL) "Rival" else "Opp",
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (state.spadesBroken) BrassGoldContainer else ParlorEspresso.copy(alpha = 0.7f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (state.spadesBroken) BrassGoldBright else BrassOutline)
            ) {
                Text(
                    text = if (state.spadesBroken) "♠ Broken" else "♠ Unbroken",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.spadesBroken) BrassGoldBright else WarmSand,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Bid & Tricks Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpadesContractPill(
                label = "Your Tricks",
                tricks = myTricks,
                bid = myBid,
                modifier = Modifier.weight(1f)
            )
            SpadesContractPill(
                label = if (playMode == PlayMode.VS_RIVAL) "Rival Tricks" else "Opp Tricks",
                tricks = oppTricks,
                bid = oppBid,
                modifier = Modifier.weight(1f)
            )
        }

        // Center Area: Bidding selector OR Active Trick Mat
        if (state.phase == SpadesPhase.BIDDING && isMyTurn) {
            val suggested = SpadesEngine.estimateBid(myHand, com.parlourcards.model.Difficulty.CLUB)
            Surface(
                color = ParlorMahogany.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.4.dp, BrassGoldBright),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Call Your Trick Bid (Suggested: $suggested)",
                        style = MaterialTheme.typography.titleSmall,
                        color = BrassGoldBright
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (b in 1..10) {
                            val isHint = state.hintBid == b || (state.hintBid == null && b == suggested)
                            FilledTonalButton(
                                onClick = { onSubmitBid(b) },
                                modifier = Modifier
                                    .size(width = 48.dp, height = 46.dp)
                                    .testTag("spades_bid_$b"),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isHint) BrassGold else ParlorWalnutHigh,
                                    contentColor = if (isHint) ParlorEspresso else WarmIvory
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("$b", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            // Trick Mat
            Surface(
                color = ParlorEspresso.copy(alpha = 0.42f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(134.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.currentTrick.isEmpty()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("♠", fontSize = 28.sp, color = BrassGold.copy(alpha = 0.45f))
                            Text(
                                text = if (isMyTurn) "Lead a card to start the trick" else "Waiting for lead...",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmSand.copy(alpha = 0.8f)
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.currentTrick.forEach { play ->
                                val isWinner = state.pendingTrickWinner == play.seat
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PlayingCardView(
                                        card = play.card,
                                        fourColorDeck = fourColorDeck,
                                        width = 66.dp,
                                        height = 94.dp,
                                        isHinted = isWinner
                                    )
                                    Text(
                                        text = if (play.seat == viewingSeat) "You" else "Rival",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isWinner) HintGlow else WarmSand
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val legalIds = if (isMyTurn && state.phase == SpadesPhase.PLAYING) {
            SpadesEngine.legalCards(state, viewingSeat).map { it.id }.toSet()
        } else emptySet()

        Text(
            text = when {
                state.phase == SpadesPhase.BIDDING -> "Inspect your 13 cards before bidding"
                isMyTurn -> "Your Hand (${myHand.size}) · Tap a highlighted card to play"
                else -> "Your Hand (${myHand.size})"
            },
            style = MaterialTheme.typography.labelMedium,
            color = BrassGoldBright
        )
        PlayerHandRow(
            cards = myHand,
            fourColorDeck = fourColorDeck,
            playableIds = if (state.phase == SpadesPhase.BIDDING) myHand.map { it.id }.toSet() else legalIds,
            hintedIds = state.hintCardId?.let { setOf(it) } ?: emptySet(),
            cardWidth = 60.dp,
            cardHeight = 88.dp,
            overlapDp = (-18).dp,
            onCardTap = { card ->
                if (state.phase == SpadesPhase.PLAYING) onPlayCard(card)
            }
        )
    }
}

@Composable
private fun SpadesContractPill(
    label: String,
    tricks: Int,
    bid: Int?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ParlorEspresso.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = WarmSand)
            Text(
                text = if (bid != null) "$tricks / $bid" else "Bidding...",
                style = MaterialTheme.typography.labelLarge,
                color = BrassGoldBright,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun GinRummyTableView(
    state: GinRummyState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onDrawStock: () -> Unit,
    onDrawDiscard: () -> Unit,
    onDiscardCard: (PlayingCard) -> Unit,
    onKnockOrGin: () -> Unit
) {
    val viewingSeat = if (playMode == PlayMode.PASS_AND_PLAY) state.turn else CardSeat.PLAYER_ONE
    val myHand = state.handFor(viewingSeat)
    val oppHand = state.handFor(viewingSeat.other())
    val isMyTurn = state.turn == viewingSeat && !isRivalThinking && state.outcome == MatchOutcome.ONGOING

    val meldSol = GinRummyEngine.solveMelds(myHand)
    val meldColors = listOf(EmeraldBaizeLight, BrassGoldBright, Color(0xFF7BB8FF))
    val cardMeldBadge = HashMap<String, Pair<Color, String>>()
    meldSol.melds.forEachIndexed { idx, group ->
        val c = meldColors[idx % meldColors.size]
        val lbl = "M${idx + 1}"
        group.forEach { cardMeldBadge[it.id] = c to lbl }
    }
    // Order hand so Melds group cleanly on the left, Deadwood on the right!
    val orderedHand = meldSol.melds.flatten() + meldSol.deadwood

    FeltTableFrame {
        val showdown = state.showdown
        if (showdown != null) {
            // Showdown Reveal Panel
            Surface(
                color = ParlorMahogany.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, BrassGoldBright),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            showdown.isGin -> "GIN SHOWDOWN! (+${showdown.winnerPoints} pts)"
                            showdown.isUndercut -> "UNDERCUT! (+${showdown.winnerPoints} pts)"
                            else -> "KNOCK SHOWDOWN (+${showdown.winnerPoints} pts)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = BrassGoldBright
                    )
                    Text(
                        text = "Knocker Deadwood: ${showdown.knockerDeadwoodPts} · Defender Net Deadwood: ${showdown.defenderNetDeadwoodPts}" +
                            if (showdown.laidOffCards.isNotEmpty()) " (Laid off: ${showdown.laidOffCards.joinToString { it.shortLabel }})" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmIvory
                    )
                    Text(
                        text = if (playMode == PlayMode.VS_RIVAL) "Rival's Hand:" else "Opponent's Hand:",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmSand
                    )
                    PlayerHandRow(
                        cards = oppHand,
                        fourColorDeck = fourColorDeck,
                        playableIds = oppHand.map { it.id }.toSet(),
                        cardWidth = 48.dp,
                        cardHeight = 68.dp,
                        overlapDp = (-14).dp,
                        onCardTap = {}
                    )
                }
            }
        } else {
            OpponentCardFan(
                cardCount = oppHand.size,
                label = if (playMode == PlayMode.VS_RIVAL) "Rival's Hand" else "Opponent's Hand"
            )

            // Center Stock + Discard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardDeckPile(
                    count = state.stock.size,
                    label = "Draw Stock",
                    isHinted = state.hintDrawStock && isMyTurn,
                    enabled = isMyTurn && state.phase == GinTurnPhase.DRAW,
                    tag = "gin_stock_pile",
                    onClick = onDrawStock
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val top = state.topDiscard
                    val canTakeDiscard = isMyTurn && state.phase == GinTurnPhase.DRAW && top != null
                    if (top != null) {
                        PlayingCardView(
                            card = top,
                            fourColorDeck = fourColorDeck,
                            width = 68.dp,
                            height = 96.dp,
                            isHinted = state.hintDrawDiscard && isMyTurn,
                            onClick = if (canTakeDiscard) onDrawDiscard else null,
                            modifier = Modifier.testTag("gin_discard_pile")
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(width = 68.dp, height = 96.dp),
                            shape = RoundedCornerShape(9.dp),
                            color = ParlorEspresso.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("Empty", style = MaterialTheme.typography.labelSmall, color = WarmSand)
                            }
                        }
                    }
                    Text(
                        text = if (canTakeDiscard) "Take Discard" else "Discard",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.hintDrawDiscard && isMyTurn) HintGlow else WarmSand
                    )
                }
            }
        }

        // Live Meld / Deadwood Strip + Knock / Gin CTA
        val canKnock = isMyTurn && state.phase == GinTurnPhase.DISCARD && GinRummyEngine.canKnockNow(state, viewingSeat)
        val bestAfterDiscard = if (myHand.size == 11) {
            GinRummyEngine.bestDiscardOption(myHand, state.justPickedDiscardId).second.deadwoodPoints
        } else meldSol.deadwoodPoints

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = ParlorEspresso.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "Melds: ${meldSol.melds.size} · Deadwood: ${bestAfterDiscard} pts",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (bestAfterDiscard <= 10) LegalMoveGlow else BrassGoldBright,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (canKnock) {
                Button(
                    onClick = onKnockOrGin,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("gin_knock_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (bestAfterDiscard == 0) LegalMoveGlow else BrassGoldBright,
                        contentColor = ParlorEspresso
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (bestAfterDiscard == 0) "Declare GIN!" else "Knock ($bestAfterDiscard dw)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        val playableIds = if (isMyTurn && state.phase == GinTurnPhase.DISCARD) {
            orderedHand.filter { it.id != state.justPickedDiscardId }.map { it.id }.toSet()
        } else orderedHand.map { it.id }.toSet()

        Text(
            text = when {
                state.outcome != MatchOutcome.ONGOING -> "Your Final Hand"
                isMyTurn && state.phase == GinTurnPhase.DRAW -> "Tap Stock or Discard to draw"
                isMyTurn && state.phase == GinTurnPhase.DISCARD -> "Tap any card to discard (or Knock if ≤10)"
                else -> "Your Hand (Melds grouped on left)"
            },
            style = MaterialTheme.typography.labelMedium,
            color = WarmSand
        )
        PlayerHandRow(
            cards = orderedHand,
            fourColorDeck = fourColorDeck,
            playableIds = playableIds,
            hintedIds = state.hintCardId?.let { setOf(it) } ?: emptySet(),
            badgeProvider = { card -> cardMeldBadge[card.id] },
            cardWidth = 60.dp,
            cardHeight = 88.dp,
            overlapDp = (-16).dp,
            onCardTap = { card ->
                if (isMyTurn && state.phase == GinTurnPhase.DISCARD) onDiscardCard(card)
            }
        )
    }
}

@Composable
fun CribbageTableView(
    state: CribbageState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onToggleCribCard: (String) -> Unit,
    onCommitCrib: () -> Unit,
    onPlayPegCard: (PlayingCard) -> Unit,
    onStartNextHand: () -> Unit
) {
    val viewingSeat = if (playMode == PlayMode.PASS_AND_PLAY) state.turn else CardSeat.PLAYER_ONE
    val isMyTurn = state.turn == viewingSeat && !isRivalThinking && state.outcome == MatchOutcome.ONGOING
    val displayHand = if (state.phase == CribbagePhase.PEGGING) state.pegCardsFor(viewingSeat) else state.handFor(viewingSeat)
    val oppCount = if (state.phase == CribbagePhase.PEGGING) state.pegCardsFor(viewingSeat.other()).size else state.handFor(viewingSeat.other()).size

    FeltTableFrame {
        // Carved Walnut & Brass 61-Point Pegboard
        CribbagePegboardCanvas(
            p1Score = state.playerOneScore,
            p2Score = state.playerTwoScore,
            targetScore = state.targetScore,
            dealer = state.dealer,
            handNumber = state.handNumber
        )

        if (state.phase == CribbagePhase.SHOW_REVIEW) {
            // Show Breakdown Ledger
            Surface(
                color = ParlorMahogany.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.4.dp, BrassGoldBright),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("The Show · Hand #${state.handNumber}", style = MaterialTheme.typography.titleMedium, color = BrassGoldBright)
                        state.starter?.let { st ->
                            Text("Starter: ${st.shortLabel}", style = MaterialTheme.typography.labelLarge, color = WarmIvory)
                        }
                    }
                    state.showBreakdowns.forEach { b ->
                        Surface(
                            color = ParlorEspresso.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(b.title, style = MaterialTheme.typography.labelMedium, color = WarmIvory)
                                    Text("+${b.totalPoints} pts", style = MaterialTheme.typography.labelLarge, color = LegalMoveGlow, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "${b.cards.joinToString(" ") { it.shortLabel }}  ·  ${b.detailText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand
                                )
                            }
                        }
                    }
                    if (state.outcome == MatchOutcome.ONGOING) {
                        Button(
                            onClick = onStartNextHand,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("cribbage_next_hand_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Deal Next Hand", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            OpponentCardFan(
                cardCount = oppCount,
                label = if (state.dealer == viewingSeat.other()) "Dealer" else "Pone"
            )

            // Center: Starter Cut + Pegging Running Count + Crib
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Starter Card
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val starter = state.starter
                    if (starter != null) {
                        PlayingCardView(card = starter, fourColorDeck = fourColorDeck, width = 56.dp, height = 80.dp)
                    } else {
                        CardBackView(width = 56.dp, height = 80.dp)
                    }
                    Text("Starter", style = MaterialTheme.typography.labelSmall, color = WarmSand)
                }

                // Running Count Dial + Pegged Sequence
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = ParlorEspresso.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.4.dp, if (state.runningCount == 15 || state.runningCount == 31) LegalMoveGlow else BrassGoldBright)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("COUNT", style = MaterialTheme.typography.labelSmall, color = WarmSand)
                            Text(
                                text = "${state.runningCount} / 31",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrassGoldBright,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (state.peggingSequence.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((-14).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.peggingSequence.takeLast(5).forEach { play ->
                                PlayingCardView(
                                    card = play.card,
                                    fourColorDeck = fourColorDeck,
                                    width = 44.dp,
                                    height = 62.dp
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (state.phase == CribbagePhase.DISCARD_TO_CRIB) {
                                "Crib (${state.crib.size}/4 cards)"
                            } else "Fresh pegging count",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmSand
                        )
                    }
                }
            }

            // Crib Confirm CTA
            if (state.phase == CribbagePhase.DISCARD_TO_CRIB && isMyTurn) {
                Button(
                    onClick = onCommitCrib,
                    enabled = state.selectedCribIds.size == 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("cribbage_send_crib_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    val owner = if (state.dealer == viewingSeat) "Your" else "Opponent's"
                    Text(
                        text = if (state.selectedCribIds.size == 2) "Send 2 Cards to $owner Crib" else "Select 2 Cards for $owner Crib (${state.selectedCribIds.size}/2)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            val legalIds = when {
                !isMyTurn -> emptySet()
                state.phase == CribbagePhase.DISCARD_TO_CRIB -> displayHand.map { it.id }.toSet()
                state.phase == CribbagePhase.PEGGING -> CribbageEngine.legalPegCards(state, viewingSeat).map { it.id }.toSet()
                else -> emptySet()
            }

            Text(
                text = when {
                    state.phase == CribbagePhase.DISCARD_TO_CRIB -> "Your 6 Cards · Tap 2 to lay into the Crib"
                    isMyTurn -> "Your Pegging Cards · Play without exceeding 31"
                    else -> "Your Cards"
                },
                style = MaterialTheme.typography.labelMedium,
                color = BrassGoldBright
            )
            PlayerHandRow(
                cards = displayHand,
                fourColorDeck = fourColorDeck,
                playableIds = legalIds,
                selectedIds = if (state.phase == CribbagePhase.DISCARD_TO_CRIB) state.selectedCribIds else emptySet(),
                hintedIds = if (isMyTurn) state.hintCardIds else emptySet(),
                cardWidth = 62.dp,
                cardHeight = 90.dp,
                overlapDp = (-10).dp,
                onCardTap = { card ->
                    when (state.phase) {
                        CribbagePhase.DISCARD_TO_CRIB -> onToggleCribCard(card.id)
                        CribbagePhase.PEGGING -> onPlayPegCard(card)
                        CribbagePhase.SHOW_REVIEW -> Unit
                    }
                }
            )
        }
    }
}

@Composable
private fun CribbagePegboardCanvas(
    p1Score: Int,
    p2Score: Int,
    targetScore: Int,
    dealer: CardSeat,
    handNumber: Int
) {
    Surface(
        color = WoodFrameOuter,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hand #$handNumber · Dealer: ${if (dealer == CardSeat.PLAYER_ONE) "You" else "Rival"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmSand
                )
                Text(
                    text = "Race to $targetScore",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrassGoldBright,
                    fontWeight = FontWeight.Bold
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val padX = 14f
                val trackW = size.width - padX * 2
                val y1 = size.height * 0.30f
                val y2 = size.height * 0.72f

                // Carved walnut recess grooves
                drawRoundRect(
                    color = Color(0xFF28160C),
                    topLeft = Offset(4f, 2f),
                    size = Size(size.width - 8f, size.height - 4f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = BrassGold.copy(alpha = 0.35f),
                    topLeft = Offset(4f, 2f),
                    size = Size(size.width - 8f, size.height - 4f),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(1.2f)
                )

                // Draw 5-point hole groups along both lanes (12 groups = 60 holes + finish!)
                val holes = 30
                for (i in 0..holes) {
                    val x = padX + (i.toFloat() / holes) * trackW
                    val major = i % 5 == 0
                    val r = if (major) 2.8f else 1.8f
                    val holeColor = if (major) BrassGold.copy(alpha = 0.55f) else Color(0xFF130A05)
                    drawCircle(holeColor, r, Offset(x, y1))
                    drawCircle(holeColor, r, Offset(x, y2))
                }

                // P1 Brass-Crimson Peg
                val p1Frac = (p1Score.toFloat() / targetScore).coerceIn(0f, 1f)
                val p1X = padX + p1Frac * trackW
                drawLine(PieceCrimson.copy(alpha = 0.7f), Offset(padX, y1), Offset(p1X, y1), strokeWidth = 4f)
                drawCircle(PieceCrimson, 7f, Offset(p1X, y1))
                drawCircle(BrassGoldBright, 3f, Offset(p1X, y1))

                // P2 Brass-Gold Peg
                val p2Frac = (p2Score.toFloat() / targetScore).coerceIn(0f, 1f)
                val p2X = padX + p2Frac * trackW
                drawLine(BrassGold.copy(alpha = 0.7f), Offset(padX, y2), Offset(p2X, y2), strokeWidth = 4f)
                drawCircle(BrassGoldBright, 7f, Offset(p2X, y2))
                drawCircle(ParlorEspresso, 2.5f, Offset(p2X, y2))
            }
        }
    }
}
