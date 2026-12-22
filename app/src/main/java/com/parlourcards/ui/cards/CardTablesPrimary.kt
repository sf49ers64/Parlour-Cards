package com.parlourcards.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
fun CrazyEightsTableView(
    state: CrazyEightsState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onPlayCard: (PlayingCard) -> Unit,
    onDrawStock: () -> Unit,
    onChooseWildSuit: (Suit) -> Unit
) {
    val viewingSeat = if (playMode == PlayMode.PASS_AND_PLAY) state.turn else CardSeat.PLAYER_ONE
    val myHand = state.handFor(viewingSeat)
    val oppHand = state.handFor(viewingSeat.other())
    val isMyTurn = state.turn == viewingSeat && !isRivalThinking && state.outcome == MatchOutcome.ONGOING
    val legalIds = if (isMyTurn && !state.pendingWildChoice) {
        CrazyEightsEngine.legalCards(state, viewingSeat).map { it.id }.toSet()
    } else emptySet()

    FeltTableFrame {
        OpponentCardFan(
            cardCount = oppHand.size,
            label = if (playMode == PlayMode.VS_RIVAL) "Rival's Hand" else "Opponent's Hand"
        )

        // Center Stock + Discard + Active Suit Medallion
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardDeckPile(
                count = state.stock.size,
                label = if (state.drawsThisTurn > 0) "Draw (${state.drawsThisTurn}/3)" else "Draw Stock",
                isHinted = state.hintDraw && isMyTurn,
                enabled = isMyTurn && !state.pendingWildChoice,
                tag = "crazy_eights_stock",
                onClick = onDrawStock
            )

            // Active Suit Brass Emblem
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.85f),
                    shape = CircleShape,
                    border = BorderStroke(1.6.dp, BrassGoldBright),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = state.activeSuit.symbol,
                            fontSize = 26.sp,
                            color = if (state.activeSuit.isRed && !fourColorDeck) CrimsonVelvet
                            else if (fourColorDeck) suitInkColor(state.activeSuit, true).let {
                                if (state.activeSuit == Suit.SPADES) WarmIvory else it.copy(alpha = 1f)
                            }
                            else WarmIvory
                        )
                    }
                }
                Text(
                    text = state.activeSuit.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrassGoldBright
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlayingCardView(
                    card = state.topDiscard,
                    fourColorDeck = fourColorDeck,
                    width = 68.dp,
                    height = 98.dp
                )
                Text(
                    text = "Discard (${state.discardPile.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmSand
                )
            }
        }

        // Wild 8 Suit Selector Panel
        if (state.pendingWildChoice && isMyTurn) {
            Surface(
                color = ParlorMahogany.copy(alpha = 0.96f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, BrassGoldBright),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Wild 8! Declare the Next Suit",
                        style = MaterialTheme.typography.titleSmall,
                        color = BrassGoldBright
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Suit.entries.forEach { suit ->
                            FilledTonalButton(
                                onClick = { onChooseWildSuit(suit) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wild_suit_${suit.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = suit.symbol,
                                    fontSize = 22.sp,
                                    color = if (suit.isRed) Color(0xFFFF7A7A) else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Player's Hand
        Text(
            text = if (isMyTurn) "Your Hand (${myHand.size}) · Tap a matching card" else "Your Hand (${myHand.size})",
            style = MaterialTheme.typography.labelMedium,
            color = BrassGoldBright
        )
        PlayerHandRow(
            cards = myHand,
            fourColorDeck = fourColorDeck,
            playableIds = legalIds,
            hintedIds = state.hintCardId?.let { setOf(it) } ?: emptySet(),
            onCardTap = onPlayCard
        )
    }
}

@Composable
fun GoFishTableView(
    state: GoFishState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    isRivalThinking: Boolean,
    onAskRank: (Rank) -> Unit
) {
    val viewingSeat = if (playMode == PlayMode.PASS_AND_PLAY) state.turn else CardSeat.PLAYER_ONE
    val myHand = state.handFor(viewingSeat)
    val oppHand = state.handFor(viewingSeat.other())
    val myBooks = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerOneBooks else state.playerTwoBooks
    val oppBooks = if (viewingSeat == CardSeat.PLAYER_ONE) state.playerTwoBooks else state.playerOneBooks
    val isMyTurn = state.turn == viewingSeat && !isRivalThinking && state.outcome == MatchOutcome.ONGOING

    FeltTableFrame {
        OpponentCardFan(
            cardCount = oppHand.size,
            label = if (playMode == PlayMode.VS_RIVAL) "Rival's Hand" else "Opponent's Hand"
        )

        // Opponent Books shelf
        BooksShelfRow(
            label = if (playMode == PlayMode.VS_RIVAL) "Rival Books" else "Opponent Books",
            books = oppBooks
        )

        // Center Pond + Last Ask Callout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardDeckPile(
                count = state.pond.size,
                label = "The Pond",
                enabled = false,
                tag = "go_fish_pond"
            )

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                color = ParlorEspresso.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.2.dp,
                    when (state.lastAskSucceeded) {
                        true -> LegalMoveGlow.copy(alpha = 0.7f)
                        false -> BrassGold.copy(alpha = 0.5f)
                        null -> BrassGold.copy(alpha = 0.3f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            state.lastAskedRank == null -> "READY TO FISH"
                            state.lastAskSucceeded == true -> "CATCH! +${state.lastAskCount} × ${state.lastAskedRank.label}"
                            else -> "GO FISH! (Asked ${state.lastAskedRank.label}s)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.lastAskSucceeded == true) LegalMoveGlow else BrassGoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isMyTurn) "Tap any card in your hand to ask your opponent for all cards of that rank."
                        else "Opponent is fishing...",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmIvory
                    )
                }
            }
        }

        BooksShelfRow(
            label = "Your Books",
            books = myBooks
        )

        val hintedIds = if (state.hintRank != null && isMyTurn) {
            myHand.filter { it.rank == state.hintRank }.map { it.id }.toSet()
        } else emptySet()

        Text(
            text = if (isMyTurn) "Your Hand (${myHand.size}) · Tap a rank to ask" else "Your Hand (${myHand.size})",
            style = MaterialTheme.typography.labelMedium,
            color = BrassGoldBright
        )
        PlayerHandRow(
            cards = myHand,
            fourColorDeck = fourColorDeck,
            playableIds = if (isMyTurn) myHand.map { it.id }.toSet() else emptySet(),
            hintedIds = hintedIds,
            onCardTap = { card -> onAskRank(card.rank) }
        )
    }
}

@Composable
private fun BooksShelfRow(
    label: String,
    books: List<Rank>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label (${books.size}):",
            style = MaterialTheme.typography.labelSmall,
            color = WarmSand
        )
        if (books.isEmpty()) {
            Text(
                text = "None yet",
                style = MaterialTheme.typography.labelSmall,
                color = WarmSand.copy(alpha = 0.55f)
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                books.take(7).forEach { rank ->
                    Surface(
                        color = BrassGoldContainer,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, BrassGoldBright)
                    ) {
                        Text(
                            text = "${rank.label}×4",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (books.size > 7) {
                    Text("+${books.size - 7}", style = MaterialTheme.typography.labelSmall, color = BrassGoldBright)
                }
            }
        }
    }
}

@Composable
fun WarTableView(
    state: WarState,
    playMode: PlayMode,
    fourColorDeck: Boolean,
    onFlipBattle: () -> Unit,
    onFastSkirmish: () -> Unit
) {
    val oppLabel = if (playMode == PlayMode.VS_RIVAL) "Rival" else "Player 2"
    val myLabel = if (playMode == PlayMode.VS_RIVAL) "You" else "Player 1"
    val isWarStakes = state.phase == WarPhase.WAR_STAKES
    val canAct = state.outcome == MatchOutcome.ONGOING

    FeltTableFrame {
        // Territory Tug-of-War Bar (out of 52 cards)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$myLabel: ${state.playerOneTotal} cards",
                    style = MaterialTheme.typography.labelMedium,
                    color = LegalMoveGlow,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Battles: ${state.battlesFought}" + if (state.warsFought > 0) " · Wars: ${state.warsFought}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmSand
                )
                Text(
                    text = "$oppLabel: ${state.playerTwoTotal} cards",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonVelvet,
                    fontWeight = FontWeight.Bold
                )
            }
            val p1Fraction = (state.playerOneTotal / 52f).coerceIn(0.04f, 0.96f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ParlorEspresso.copy(alpha = 0.85f))
                    .border(1.dp, BrassGold.copy(alpha = 0.45f), RoundedCornerShape(50))
            ) {
                Box(
                    modifier = Modifier
                        .weight(p1Fraction)
                        .fillMaxHeight()
                        .background(EmeraldBaizeLight)
                )
                Box(
                    modifier = Modifier
                        .weight(1f - p1Fraction)
                        .fillMaxHeight()
                        .background(CrimsonVelvet)
                )
            }
        }

        // Opponent Stack Info Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardBackView(width = 44.dp, height = 62.dp)
                Column {
                    Text(
                        text = "$oppLabel's Deck",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmIvory
                    )
                    Text(
                        text = "Draw: ${state.playerTwoDraw.size} · Won: ${state.playerTwoWon.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmSand
                    )
                }
            }

            if (isWarStakes) {
                Surface(
                    color = CrimsonContainer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.4.dp, BrassGoldBright)
                ) {
                    Text(
                        text = "WAR! ${state.stakesPile.size} AT STAKE",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else if (state.lastSpoilsWon > 2) {
                Surface(
                    color = BrassGoldContainer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, BrassGoldBright)
                ) {
                    Text(
                        text = "WAR SPOILS: +${state.lastSpoilsWon}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Center Baize Duel Arena
        Surface(
            color = if (isWarStakes) CrimsonContainer.copy(alpha = 0.42f) else ParlorEspresso.copy(alpha = 0.45f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                width = if (isWarStakes) 1.8.dp else 1.2.dp,
                color = if (isWarStakes) CrimsonVelvet else BrassGold.copy(alpha = 0.42f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Player 1 Battle Card
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val c1 = state.p1BattleCard
                        if (c1 != null) {
                            PlayingCardView(
                                card = c1,
                                fourColorDeck = fourColorDeck,
                                width = 76.dp,
                                height = 108.dp,
                                isHinted = state.lastWinner == CardSeat.PLAYER_ONE || isWarStakes
                            )
                        } else {
                            CardBackView(
                                width = 76.dp,
                                height = 108.dp,
                                isHinted = state.hintAction,
                                onClick = if (canAct) onFlipBattle else null
                            )
                        }
                        Text(
                            text = myLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.lastWinner == CardSeat.PLAYER_ONE) LegalMoveGlow else WarmIvory,
                            fontWeight = if (state.lastWinner == CardSeat.PLAYER_ONE) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    // Center Clash Crest
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isWarStakes) PieceCrimson else BrassGoldContainer,
                            shape = CircleShape,
                            border = BorderStroke(1.6.dp, BrassGoldBright),
                            modifier = Modifier.size(50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isWarStakes) "WAR" else "VS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isWarStakes) WarmIvory else BrassGoldBright,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        if (state.p1FaceDownCount > 0 || state.p2FaceDownCount > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                                repeat(minOf(4, state.p1FaceDownCount + state.p2FaceDownCount)) {
                                    CardBackView(width = 24.dp, height = 34.dp)
                                }
                            }
                        }
                    }

                    // Player 2 Battle Card
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val c2 = state.p2BattleCard
                        if (c2 != null) {
                            PlayingCardView(
                                card = c2,
                                fourColorDeck = fourColorDeck,
                                width = 76.dp,
                                height = 108.dp,
                                isHinted = state.lastWinner == CardSeat.PLAYER_TWO || isWarStakes
                            )
                        } else {
                            CardBackView(width = 76.dp, height = 108.dp)
                        }
                        Text(
                            text = oppLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.lastWinner == CardSeat.PLAYER_TWO) BrassGoldBright else WarmSand,
                            fontWeight = if (state.lastWinner == CardSeat.PLAYER_TWO) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Player Deck + Action Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardDeckPile(
                    count = state.playerOneDraw.size,
                    label = "Won: ${state.playerOneWon.size}",
                    isHinted = state.hintAction && canAct,
                    enabled = canAct,
                    tag = "war_player_deck",
                    onClick = onFlipBattle
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onFlipBattle,
                    enabled = canAct,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("war_flip_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWarStakes) PieceCrimson else BrassGold,
                        contentColor = if (isWarStakes) WarmIvory else ParlorEspresso
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isWarStakes) "Wage War! (3 Down + 1)" else "Flip Card",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (!isWarStakes && canAct) {
                    FilledTonalButton(
                        onClick = onFastSkirmish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("war_skirmish_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Skirmish ×5 (Stops on War)",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
