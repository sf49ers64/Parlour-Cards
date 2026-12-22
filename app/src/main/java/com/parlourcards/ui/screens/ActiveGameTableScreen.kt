package com.parlourcards.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parlourcards.R
import com.parlourcards.engine.*
import com.parlourcards.model.*
import com.parlourcards.ui.cards.*
import com.parlourcards.ui.theme.*
import com.parlourcards.viewmodel.ActiveTableState
import com.parlourcards.viewmodel.ParlorUiState
import com.parlourcards.viewmodel.ParlorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveGameTableScreen(
    uiState: ParlorUiState,
    activeTable: ActiveTableState,
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings

    fun triggerTapHaptic() {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BackHandler {
        viewModel.exitToParlor()
    }

    val canUndo = uiState.canUndo
    val canHint = activeTable.outcome == MatchOutcome.ONGOING &&
        !uiState.isDealing &&
        !uiState.isRivalThinking &&
        !uiState.isComputingHint &&
        !uiState.awaitingPassReveal

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeTable.gameType.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.exitToParlor() },
                        modifier = Modifier.testTag("game_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button),
                            tint = WarmIvory
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.requestHint()
                        },
                        enabled = canHint,
                        modifier = Modifier.testTag("action_hint_button")
                    ) {
                        if (uiState.isComputingHint) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BrassGoldBright
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = stringResource(R.string.cd_hint_button),
                                tint = if (canHint) BrassGoldBright else WarmSand.copy(alpha = 0.35f)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.undoMove()
                        },
                        enabled = canUndo,
                        modifier = Modifier.testTag("action_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(R.string.cd_undo_button),
                            tint = if (canUndo) WarmIvory else WarmSand.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.restartActiveGame()
                        },
                        modifier = Modifier.testTag("action_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_restart_button),
                            tint = WarmIvory
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleQuickSetupSheet(true) },
                        modifier = Modifier.testTag("game_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Table settings",
                            tint = WarmIvory
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleRulebookSheet(true) },
                        modifier = Modifier.testTag("game_rules_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = stringResource(R.string.cd_rules_button),
                            tint = BrassGoldBright
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ParlorEspresso.copy(alpha = 0.88f)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tableFinish.feltTop, tableFinish.feltBottom, ParlorEspresso)
                    )
                )
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.showBanter) {
                    RivalBanterPlaque(
                        rival = settings.selectedRivalId,
                        playMode = settings.playMode,
                        banter = uiState.rivalBanter,
                        isThinking = uiState.isRivalThinking
                    )
                }

                ScoreAndTurnPlaque(
                    activeTable = activeTable,
                    playMode = settings.playMode,
                    rival = settings.selectedRivalId
                )

                // Interactive Card Tabletop (or Pass & Play privacy shield) with animated dealing overlay
                CompositionLocalProvider(
                    LocalDealSequenceId provides uiState.dealSequenceId,
                    LocalIsDealing provides uiState.isDealing
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.awaitingPassReveal && settings.playMode == PlayMode.PASS_AND_PLAY) {
                            PassAndPlayPrivacyOverlay(
                                nextSeat = activeTable.currentTurn,
                                onReveal = {
                                    triggerTapHaptic()
                                    viewModel.revealPassAndPlayHand()
                                }
                            )
                        } else {
                            when (activeTable) {
                                is ActiveTableState.CrazyEights -> CrazyEightsTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    isRivalThinking = uiState.isRivalThinking,
                                    onPlayCard = { card ->
                                        triggerTapHaptic()
                                        viewModel.onCrazyEightsPlayCard(card)
                                    },
                                    onDrawStock = {
                                        triggerTapHaptic()
                                        viewModel.onCrazyEightsDrawStock()
                                    },
                                    onChooseWildSuit = { suit ->
                                        triggerTapHaptic()
                                        viewModel.onCrazyEightsChooseWildSuit(suit)
                                    }
                                )
                                is ActiveTableState.GoFish -> GoFishTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    isRivalThinking = uiState.isRivalThinking,
                                    onAskRank = { rank ->
                                        triggerTapHaptic()
                                        viewModel.onGoFishAskRank(rank)
                                    }
                                )
                                is ActiveTableState.War -> WarTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    onFlipBattle = {
                                        triggerTapHaptic()
                                        viewModel.onWarFlipBattle()
                                    },
                                    onFastSkirmish = {
                                        triggerTapHaptic()
                                        viewModel.onWarFastSkirmish()
                                    }
                                )
                                is ActiveTableState.Spades -> SpadesTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    isRivalThinking = uiState.isRivalThinking,
                                    onSubmitBid = { bid ->
                                        triggerTapHaptic()
                                        viewModel.onSpadesSubmitBid(bid)
                                    },
                                    onPlayCard = { card ->
                                        triggerTapHaptic()
                                        viewModel.onSpadesPlayCard(card)
                                    }
                                )
                                is ActiveTableState.GinRummy -> GinRummyTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    isRivalThinking = uiState.isRivalThinking,
                                    onDrawStock = {
                                        triggerTapHaptic()
                                        viewModel.onGinDrawStock()
                                    },
                                    onDrawDiscard = {
                                        triggerTapHaptic()
                                        viewModel.onGinDrawDiscard()
                                    },
                                    onDiscardCard = { card ->
                                        triggerTapHaptic()
                                        viewModel.onGinDiscardCard(card)
                                    },
                                    onKnockOrGin = {
                                        triggerTapHaptic()
                                        viewModel.onGinKnockOrGin()
                                    }
                                )
                                is ActiveTableState.Cribbage -> CribbageTableView(
                                    state = activeTable.data,
                                    playMode = settings.playMode,
                                    fourColorDeck = settings.fourColorDeck,
                                    isRivalThinking = uiState.isRivalThinking,
                                    onToggleCribCard = { id ->
                                        triggerTapHaptic()
                                        viewModel.onCribbageToggleCribCard(id)
                                    },
                                    onCommitCrib = {
                                        triggerTapHaptic()
                                        viewModel.onCribbageCommitCrib()
                                    },
                                    onPlayPegCard = { card ->
                                        triggerTapHaptic()
                                        viewModel.onCribbagePlayPegCard(card)
                                    },
                                    onStartNextHand = {
                                        triggerTapHaptic()
                                        viewModel.onCribbageNextHand()
                                    }
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = uiState.isDealing,
                            enter = fadeIn(tween(90)),
                            exit = fadeOut(tween(180)),
                            modifier = Modifier.matchParentSize()
                        ) {
                            CardDealingOverlay(
                                gameType = activeTable.gameType,
                                dealSequenceId = uiState.dealSequenceId,
                                playMode = settings.playMode,
                                onSkip = {
                                    triggerTapHaptic()
                                    viewModel.skipDealAnimation()
                                }
                            )
                        }
                    }
                }

                // Status ribbon
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, tableFinish.brassTrim.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = activeTable.statusNote,
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmIvory,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                // Match Outcome Celebratory Card
                AnimatedVisibility(
                    visible = activeTable.outcome != MatchOutcome.ONGOING,
                    enter = fadeIn() + slideInVertically { it / 2 }
                ) {
                    MatchOutcomeCard(
                        outcome = activeTable.outcome,
                        playMode = settings.playMode,
                        rival = settings.selectedRivalId,
                        onRematch = { viewModel.restartActiveGame() },
                        onExit = { viewModel.exitToParlor() }
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (uiState.showRulebookSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleRulebookSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                RulebookContentCard(book = ParlorRulebooks.forGame(activeTable.gameType))
            }
        }
    }

    if (uiState.showQuickSetupSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleQuickSetupSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            QuickMatchSetupSheet(
                uiState = uiState,
                onSelectMode = {
                    viewModel.setPlayMode(it)
                    viewModel.restartActiveGame()
                },
                onSelectDifficulty = { viewModel.setDifficulty(it) },
                onSelectRival = { viewModel.setSelectedRival(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onClose = { viewModel.toggleQuickSetupSheet(false) }
            )
        }
    }
}

@Composable
private fun RivalBanterPlaque(
    rival: RivalId,
    playMode: PlayMode,
    banter: String,
    isThinking: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        color = ParlorMahogany.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (playMode == PlayMode.VS_RIVAL) {
                    Image(
                        painter = painterResource(rival.portraitRes),
                        contentDescription = rival.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (isThinking) LegalMoveGlow else BrassGold, CircleShape)
                    )
                } else {
                    Surface(
                        color = BrassGoldContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = BrassGoldBright)
                        }
                    }
                }
                if (isThinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(52.dp),
                        strokeWidth = 2.dp,
                        color = BrassGoldBright
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (playMode == PlayMode.VS_RIVAL) rival.displayName else "Card Table Pass & Play",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGoldBright
                )
                Text(
                    text = if (banter.isNotBlank()) "“$banter”" else "Your play across the baize.",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = WarmIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScoreAndTurnPlaque(
    activeTable: ActiveTableState,
    playMode: PlayMode,
    rival: RivalId
) {
    val p1Name = if (playMode == PlayMode.VS_RIVAL) "You" else "Player 1"
    val p2Name = if (playMode == PlayMode.VS_RIVAL) rival.displayName.substringBefore(" ") else "Player 2"

    val (p1Label, p1Color, p1Active, p2Label, p2Color, p2Active) = when (activeTable) {
        is ActiveTableState.CrazyEights -> {
            val d = activeTable.data
            SixTuple(
                "$p1Name · ${d.playerOneHand.size} cards", EmeraldBaizeLight, d.turn == CardSeat.PLAYER_ONE,
                "$p2Name · ${d.playerTwoHand.size} cards", PieceCrimson, d.turn == CardSeat.PLAYER_TWO
            )
        }
        is ActiveTableState.GoFish -> {
            val d = activeTable.data
            SixTuple(
                "$p1Name · ${d.playerOneBooks.size} Books", BrassGoldBright, d.turn == CardSeat.PLAYER_ONE,
                "$p2Name · ${d.playerTwoBooks.size} Books", PieceCrimson, d.turn == CardSeat.PLAYER_TWO
            )
        }
        is ActiveTableState.War -> {
            val d = activeTable.data
            SixTuple(
                "$p1Name · ${d.playerOneTotal}/52", EmeraldBaizeLight, d.phase == WarPhase.WAR_STAKES || d.lastWinner == CardSeat.PLAYER_ONE,
                "$p2Name · ${d.playerTwoTotal}/52", PieceCrimson, d.phase == WarPhase.WAR_STAKES || d.lastWinner == CardSeat.PLAYER_TWO
            )
        }
        is ActiveTableState.Spades -> {
            val d = activeTable.data
            val p1Tag = if (d.outcome != MatchOutcome.ONGOING) "$p1Name · ${d.playerOneScore} pts" else "$p1Name · ${d.playerOneTricks}/${d.playerOneBid ?: "-"}"
            val p2Tag = if (d.outcome != MatchOutcome.ONGOING) "$p2Name · ${d.playerTwoScore} pts" else "$p2Name · ${d.playerTwoTricks}/${d.playerTwoBid ?: "-"}"
            SixTuple(
                p1Tag, PieceIvory, d.turn == CardSeat.PLAYER_ONE,
                p2Tag, BrassGoldBright, d.turn == CardSeat.PLAYER_TWO
            )
        }
        is ActiveTableState.GinRummy -> {
            val d = activeTable.data
            val p1Dw = GinRummyEngine.solveMelds(d.playerOneHand).deadwoodPoints
            SixTuple(
                "$p1Name · ${p1Dw} dw", EmeraldBaizeLight, d.turn == CardSeat.PLAYER_ONE,
                "$p2Name · ${d.playerTwoHand.size} cards", PieceCrimson, d.turn == CardSeat.PLAYER_TWO
            )
        }
        is ActiveTableState.Cribbage -> {
            val d = activeTable.data
            SixTuple(
                "$p1Name · ${d.playerOneScore}/${d.targetScore}", PieceCrimson, d.turn == CardSeat.PLAYER_ONE,
                "$p2Name · ${d.playerTwoScore}/${d.targetScore}", BrassGoldBright, d.turn == CardSeat.PLAYER_TWO
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TurnChip(p1Label, p1Color, p1Active && activeTable.outcome == MatchOutcome.ONGOING, Modifier.weight(1f))
        TurnChip(p2Label, p2Color, p2Active && activeTable.outcome == MatchOutcome.ONGOING, Modifier.weight(1f))
    }
}

private data class SixTuple<A, B, C, D, E, F>(
    val a: A, val b: B, val c: C, val d: D, val e: E, val f: F
)

@Composable
private fun TurnChip(
    label: String,
    dotColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (isActive) BrassGoldContainer.copy(alpha = 0.92f) else ParlorEspresso.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isActive) 1.8.dp else 1.dp,
            color = if (isActive) BrassGoldBright else WarmIvory.copy(alpha = 0.18f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.dp, WarmIvory.copy(alpha = 0.7f), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) BrassGoldBright else WarmSand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MatchOutcomeCard(
    outcome: MatchOutcome,
    playMode: PlayMode,
    rival: RivalId,
    onRematch: () -> Unit,
    onExit: () -> Unit
) {
    val (headline, sub) = when (outcome) {
        MatchOutcome.PLAYER_ONE_WIN -> {
            if (playMode == PlayMode.VS_RIVAL) "Parlour Victory!" to "You outplayed ${rival.displayName} at the card table!"
            else "Player 1 Wins!" to "A splendid hand across the baize."
        }
        MatchOutcome.PLAYER_TWO_WIN -> {
            if (playMode == PlayMode.VS_RIVAL) "${rival.displayName} Wins" to "Ready to cut the deck for a swift rematch?"
            else "Player 2 Wins!" to "Well played to the final card."
        }
        MatchOutcome.DRAW -> "Drawn Hand" to "Perfectly balanced skill on both sides."
        MatchOutcome.ONGOING -> "" to ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .testTag("match_outcome_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ParlorMahogany),
        border = BorderStroke(2.dp, BrassGoldBright)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BrassGoldBright)
                Text(headline, style = MaterialTheme.typography.headlineSmall, color = WarmIvory)
            }
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = WarmSand)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("outcome_parlor_button")
                ) {
                    Text("Parlour Hall", color = WarmIvory)
                }
                Button(
                    onClick = onRematch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("outcome_rematch_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Deal Again")
                }
            }
        }
    }
}

@Composable
private fun QuickMatchSetupSheet(
    uiState: ParlorUiState,
    onSelectMode: (PlayMode) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectRival: (RivalId) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val settings = uiState.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Card Table Setup", style = MaterialTheme.typography.headlineSmall)

        Text("Parlour Audio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.musicEnabled,
                onClick = { onToggleMusic(!settings.musicEnabled) },
                modifier = Modifier.weight(1f),
                label = { Text("Music") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FilterChip(
                selected = settings.sfxEnabled,
                onClick = { onToggleSfx(!settings.sfxEnabled) },
                modifier = Modifier.weight(1f),
                label = { Text("Card SFX") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.sfxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        Text("Play Mode (deals fresh hand)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.playMode == mode,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier.weight(1f),
                    label = { Text(mode.label) }
                )
            }
        }

        if (settings.playMode == PlayMode.VS_RIVAL) {
            Text("Rival Skill", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = settings.difficulty == diff,
                        onClick = { onSelectDifficulty(diff) },
                        modifier = Modifier.weight(1f),
                        label = { Text(diff.label) }
                    )
                }
            }

            Text("Opponent Across the Table", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RivalId.entries.forEach { rival ->
                    FilterChip(
                        selected = settings.selectedRivalId == rival,
                        onClick = { onSelectRival(rival) },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                text = rival.displayName.substringAfter(" "),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Back to Table")
        }
        Spacer(Modifier.height(6.dp))
    }
}
