package com.parlourcards.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.parlourcards.audio.ParlorMusicTrack
import com.parlourcards.audio.ParlorSfx
import com.parlourcards.audio.ParlorSoundEngine
import com.parlourcards.data.ParlorPreferencesRepository
import com.parlourcards.data.ParlorSettings
import com.parlourcards.engine.*
import com.parlourcards.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ParlorTab { PARLOR, RIVALS, RULEBOOK, TABLE }

sealed interface ActiveTableState {
    val gameType: CardGameType
    val outcome: MatchOutcome
    val statusNote: String
    val currentTurn: CardSeat

    data class CrazyEights(val data: CrazyEightsState) : ActiveTableState {
        override val gameType = CardGameType.CRAZY_EIGHTS
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = data.turn
    }

    data class GoFish(val data: GoFishState) : ActiveTableState {
        override val gameType = CardGameType.GO_FISH
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = data.turn
    }

    data class War(val data: WarState) : ActiveTableState {
        override val gameType = CardGameType.WAR
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = CardSeat.PLAYER_ONE
    }

    data class Spades(val data: SpadesState) : ActiveTableState {
        override val gameType = CardGameType.SPADES
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = data.turn
    }

    data class GinRummy(val data: GinRummyState) : ActiveTableState {
        override val gameType = CardGameType.GIN_RUMMY
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = data.turn
    }

    data class Cribbage(val data: CribbageState) : ActiveTableState {
        override val gameType = CardGameType.CRIBBAGE
        override val outcome = data.outcome
        override val statusNote = data.statusNote
        override val currentTurn = data.turn
    }
}

data class ParlorUiState(
    val settings: ParlorSettings = ParlorSettings(),
    val selectedTab: ParlorTab = ParlorTab.PARLOR,
    val selectedRulebookGame: CardGameType = CardGameType.CRAZY_EIGHTS,
    val activeTable: ActiveTableState? = null,
    val undoStack: List<ActiveTableState> = emptyList(),
    val isRivalThinking: Boolean = false,
    val isComputingHint: Boolean = false,
    val isDealing: Boolean = false,
    val dealSequenceId: Int = 0,
    val awaitingPassReveal: Boolean = false,
    val rivalBanter: String = "",
    val showRulebookSheet: Boolean = false,
    val showQuickSetupSheet: Boolean = false,
    val sessionTallies: Map<CardGameType, SessionTally> = emptyMap(),
    val matchRecorded: Boolean = false
) {
    val totalTally: SessionTally
        get() = sessionTallies.values.fold(SessionTally()) { acc, t ->
            SessionTally(acc.wins + t.wins, acc.draws + t.draws, acc.losses + t.losses)
        }

    /**
     * Undo is only offered while the match is still being played, never while the
     * pass-the-device cover is up, and in Pass & Play only for the seat that made the
     * last move — so undo can never flip the table back to the other player's hand.
     */
    val canUndo: Boolean
        get() {
            val table = activeTable ?: return false
            val snapshot = undoStack.lastOrNull() ?: return false
            if (table.outcome != MatchOutcome.ONGOING) return false
            if (isRivalThinking || isDealing || awaitingPassReveal) return false
            if (settings.playMode == PlayMode.PASS_AND_PLAY && snapshot.currentTurn != table.currentTurn) return false
            return true
        }
}

class ParlorViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencesRepository = ParlorPreferencesRepository(application.applicationContext)
    private val soundEngine = ParlorSoundEngine()

    private val _uiState = MutableStateFlow(ParlorUiState())
    val uiState: StateFlow<ParlorUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null
    private var hintJob: Job? = null
    private var sweepJob: Job? = null
    private var dealJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
                soundEngine.updateSettings(
                    sfxEnabled = settings.sfxEnabled,
                    musicEnabled = settings.musicEnabled,
                    track = settings.musicTrack,
                    volume = settings.musicVolume
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        soundEngine.onForegroundChanged(inForeground)
    }

    fun selectTab(tab: ParlorTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRulebookGame(game: CardGameType) {
        _uiState.update { it.copy(selectedRulebookGame = game) }
    }

    fun setDarkParlorMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkParlorMode(enabled) }
    }

    fun setTableFinish(finishId: String) {
        viewModelScope.launch { preferencesRepository.setTableFinish(finishId) }
    }

    fun setSelectedRival(rival: RivalId) {
        viewModelScope.launch { preferencesRepository.setSelectedRival(rival) }
    }

    fun setDifficulty(difficulty: Difficulty) {
        viewModelScope.launch { preferencesRepository.setDifficulty(difficulty) }
    }

    fun setPlayMode(mode: PlayMode) {
        viewModelScope.launch { preferencesRepository.setPlayMode(mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSfxEnabled(enabled)
            if (enabled) soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMusicEnabled(enabled) }
    }

    fun setMusicTrack(track: ParlorMusicTrack) {
        viewModelScope.launch { preferencesRepository.setMusicTrack(track) }
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch { preferencesRepository.setMusicVolume(volume) }
    }

    fun toggleAllAudioQuick() {
        val current = _uiState.value.settings
        val anyOn = current.musicEnabled || current.sfxEnabled
        viewModelScope.launch {
            preferencesRepository.setMusicEnabled(!anyOn)
            preferencesRepository.setSfxEnabled(!anyOn)
        }
    }

    fun setFourColorDeck(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFourColorDeck(enabled) }
    }

    fun setShowBanter(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowBanter(enabled) }
    }

    fun toggleRulebookSheet(show: Boolean) {
        _uiState.update { it.copy(showRulebookSheet = show) }
    }

    fun toggleQuickSetupSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickSetupSheet = show) }
    }

    fun revealPassAndPlayHand() {
        soundEngine.playSfx(ParlorSfx.CARD_FLIP)
        _uiState.update { it.copy(awaitingPassReveal = false) }
    }

    fun startGame(game: CardGameType) {
        cancelPendingJobs()
        val initial = createInitialTable(game)
        val rival = _uiState.value.settings.selectedRivalId
        val banter = if (_uiState.value.settings.playMode == PlayMode.VS_RIVAL) {
            rival.greetings.random()
        } else {
            "Pass the table between Player 1 and Player 2 — hands stay private!"
        }
        _uiState.update {
            it.copy(
                activeTable = initial,
                undoStack = emptyList(),
                isRivalThinking = false,
                isComputingHint = false,
                isDealing = true,
                dealSequenceId = it.dealSequenceId + 1,
                awaitingPassReveal = false,
                rivalBanter = banter,
                showRulebookSheet = false,
                showQuickSetupSheet = false,
                matchRecorded = false
            )
        }
        launchDealSequence(scheduleRivalAfter = true)
    }

    fun skipDealAnimation() {
        if (!_uiState.value.isDealing) return
        dealJob?.cancel()
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        _uiState.update { it.copy(isDealing = false) }
        maybeScheduleRivalTurn()
    }

    private fun launchDealSequence(scheduleRivalAfter: Boolean) {
        dealJob?.cancel()
        dealJob = viewModelScope.launch {
            soundEngine.playSfx(ParlorSfx.CARD_SHUFFLE)
            delay(185L)
            repeat(5) {
                soundEngine.playSfx(ParlorSfx.CARD_DEAL)
                delay(115L)
            }
            delay(130L)
            soundEngine.playSfx(ParlorSfx.CARD_SNAP)
            _uiState.update { it.copy(isDealing = false) }
            if (scheduleRivalAfter) {
                maybeScheduleRivalTurn()
            }
        }
    }

    fun restartActiveGame() {
        val current = _uiState.value.activeTable ?: return
        startGame(current.gameType)
    }

    fun exitToParlor() {
        cancelPendingJobs()
        _uiState.update {
            it.copy(
                activeTable = null,
                undoStack = emptyList(),
                isRivalThinking = false,
                isComputingHint = false,
                isDealing = false,
                awaitingPassReveal = false,
                showRulebookSheet = false,
                showQuickSetupSheet = false
            )
        }
    }

    fun undoMove() {
        val state = _uiState.value
        if (!state.canUndo) return
        cancelPendingJobs()

        val previous = state.undoStack.last()
        val remaining = state.undoStack.dropLast(1)
        soundEngine.playSfx(ParlorSfx.UNDO_TAP)
        _uiState.update {
            it.copy(
                activeTable = clearHint(previous),
                undoStack = remaining,
                isRivalThinking = false,
                isComputingHint = false,
                awaitingPassReveal = false,
                rivalBanter = if (it.settings.playMode == PlayMode.VS_RIVAL) {
                    "Taking that card back? Very well—let's see your new play!"
                } else {
                    "Last play undone."
                }
            )
        }
    }

    fun requestHint() {
        val state = _uiState.value
        val active = state.activeTable ?: return
        if (active.outcome != MatchOutcome.ONGOING || state.isRivalThinking || state.isComputingHint || state.awaitingPassReveal) return

        hintJob?.cancel()
        _uiState.update { it.copy(isComputingHint = true) }

        hintJob = viewModelScope.launch {
            val hinted: ActiveTableState = withContext(Dispatchers.Default) {
                when (active) {
                    is ActiveTableState.CrazyEights -> {
                        val (card, _) = CrazyEightsEngine.chooseAiAction(active.data, Difficulty.MASTER)
                        ActiveTableState.CrazyEights(
                            active.data.copy(hintCardId = card?.id, hintDraw = card == null)
                        )
                    }
                    is ActiveTableState.GoFish -> {
                        val rank = GoFishEngine.chooseBestRank(active.data, Difficulty.MASTER)
                        ActiveTableState.GoFish(active.data.copy(hintRank = rank))
                    }
                    is ActiveTableState.War -> {
                        ActiveTableState.War(active.data.copy(hintAction = true))
                    }
                    is ActiveTableState.Spades -> {
                        if (active.data.phase == SpadesPhase.BIDDING) {
                            val bid = SpadesEngine.estimateBid(active.data.handFor(active.data.turn), Difficulty.MASTER)
                            ActiveTableState.Spades(active.data.copy(hintBid = bid))
                        } else {
                            val card = SpadesEngine.chooseBestCard(active.data, Difficulty.MASTER)
                            ActiveTableState.Spades(active.data.copy(hintCardId = card?.id))
                        }
                    }
                    is ActiveTableState.GinRummy -> {
                        ActiveTableState.GinRummy(GinRummyEngine.computeHint(active.data))
                    }
                    is ActiveTableState.Cribbage -> {
                        ActiveTableState.Cribbage(CribbageEngine.computeHint(active.data))
                    }
                }
            }
            val rival = _uiState.value.settings.selectedRivalId
            // The table may have moved on while the hint was being worked out (a quick tap,
            // an undo). Never paste a hint built from an older table over the current one.
            if (_uiState.value.activeTable != active) {
                _uiState.update { it.copy(isComputingHint = false) }
                return@launch
            }
            soundEngine.playSfx(ParlorSfx.HINT_CHIME)
            _uiState.update {
                if (it.activeTable != active) return@update it.copy(isComputingHint = false)
                it.copy(
                    activeTable = hinted,
                    isComputingHint = false,
                    rivalBanter = if (it.settings.playMode == PlayMode.VS_RIVAL) {
                        rival.hintQuips.random()
                    } else {
                        "Suggested card play highlighted in brass gold."
                    }
                )
            }
        }
    }

    // --- CRAZY EIGHTS INTERACTIONS ---
    fun onCrazyEightsPlayCard(card: PlayingCard) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.CrazyEights ?: return
        if (!canHumanAct(ui, active)) return

        val step = CrazyEightsEngine.playCard(active.data, card)
        if (step.state == active.data) return
        val sfx = if (step.playedWild) ParlorSfx.WILD_OR_BONUS else ParlorSfx.CARD_SNAP
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        val banter = buildPlayerBanter(step.playedWild, step.state.outcome)
        commitHumanState(active, ActiveTableState.CrazyEights(step.state), active, banter)
        maybeScheduleRivalTurn()
    }

    fun onCrazyEightsDrawStock() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.CrazyEights ?: return
        if (!canHumanAct(ui, active)) return

        val step = CrazyEightsEngine.drawFromStock(active.data)
        if (step.state == active.data) return
        val sfx = if (step.reshuffled) ParlorSfx.CARD_SHUFFLE else ParlorSfx.CARD_DEAL
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        commitHumanState(active, ActiveTableState.CrazyEights(step.state), active, null, revealsHiddenCards = true)
        maybeScheduleRivalTurn()
    }

    fun onCrazyEightsChooseWildSuit(suit: Suit) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.CrazyEights ?: return
        if (!active.data.pendingWildChoice) return

        val next = CrazyEightsEngine.chooseWildSuit(active.data, suit)
        soundEngine.playSfx(ParlorSfx.WILD_OR_BONUS)
        val banter = buildPlayerBanter(true, next.outcome)
        commitHumanState(active, ActiveTableState.CrazyEights(next), null, banter)
        maybeScheduleRivalTurn()
    }

    // --- GO FISH INTERACTIONS ---
    fun onGoFishAskRank(rank: Rank) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.GoFish ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY

        val step = GoFishEngine.askForRank(active.data, rank, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = when {
            step.completedBooks.isNotEmpty() -> ParlorSfx.WILD_OR_BONUS
            step.gotMatch -> ParlorSfx.BOOK_OR_TRICK
            else -> ParlorSfx.CARD_DEAL
        }
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        val banter = buildPlayerBanter(step.gotMatch || step.completedBooks.isNotEmpty() || step.drewWish, step.state.outcome)
        commitHumanState(active, ActiveTableState.GoFish(step.state), active, banter, revealsHiddenCards = true)
        maybeScheduleRivalTurn()
    }

    // --- WAR INTERACTIONS ---
    fun onWarFlipBattle() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.War ?: return
        if (ui.isDealing || ui.isRivalThinking || active.outcome != MatchOutcome.ONGOING) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY

        val step = WarEngine.flipBattle(active.data, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = when {
            step.triggeredWar || step.resolvedWar -> ParlorSfx.WILD_OR_BONUS
            step.reshuffledDeck -> ParlorSfx.CARD_SHUFFLE
            else -> ParlorSfx.CARD_FLIP
        }
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        val banter = buildPlayerBanter(step.triggeredWar || step.resolvedWar, step.state.outcome)
        commitHumanState(active, ActiveTableState.War(step.state), active, banter, suppressPassShield = true)
    }

    fun onWarFastSkirmish() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.War ?: return
        if (ui.isDealing || ui.isRivalThinking || active.outcome != MatchOutcome.ONGOING) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY

        val step = WarEngine.skirmishFast(active.data, maxBattles = 5, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = when {
            step.triggeredWar || step.resolvedWar -> ParlorSfx.WILD_OR_BONUS
            step.reshuffledDeck -> ParlorSfx.CARD_SHUFFLE
            else -> ParlorSfx.BOOK_OR_TRICK
        }
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        val banter = buildPlayerBanter(step.triggeredWar || step.resolvedWar, step.state.outcome)
        commitHumanState(active, ActiveTableState.War(step.state), active, banter, suppressPassShield = true)
    }

    // --- SPADES INTERACTIONS ---
    fun onSpadesSubmitBid(bid: Int) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Spades ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY

        val next = SpadesEngine.submitBid(active.data, bid, passAndPlay = passAndPlay)
        soundEngine.playSfx(ParlorSfx.CARD_SNAP)
        commitHumanState(active, ActiveTableState.Spades(next), active, null)
        maybeScheduleRivalTurn()
    }

    fun onSpadesPlayCard(card: PlayingCard) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Spades ?: return
        if (!canHumanAct(ui, active) || active.data.phase != SpadesPhase.PLAYING) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY

        val step = SpadesEngine.playCard(active.data, card, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = if (step.brokeSpades) ParlorSfx.WILD_OR_BONUS else ParlorSfx.CARD_SNAP
        soundEngine.playSfx(sfx)
        val banter = buildPlayerBanter(step.brokeSpades, step.state.outcome)
        commitHumanState(active, ActiveTableState.Spades(step.state), active, banter, suppressPassShield = step.trickCompleted)

        if (step.trickCompleted) {
            scheduleSpadesTrickSweep()
        } else {
            maybeScheduleRivalTurn()
        }
    }

    private fun scheduleSpadesTrickSweep() {
        sweepJob?.cancel()
        sweepJob = viewModelScope.launch {
            delay(720L)
            val snapshot = _uiState.value
            val current = snapshot.activeTable as? ActiveTableState.Spades ?: return@launch
            if (current.data.phase != SpadesPhase.TRICK_COMPLETE) return@launch
            val passAndPlay = snapshot.settings.playMode == PlayMode.PASS_AND_PLAY
            val swept = SpadesEngine.sweepCompletedTrick(current.data, passAndPlay = passAndPlay)
            playMoveOrOutcomeSfx(ParlorSfx.BOOK_OR_TRICK, swept.outcome)
            val nextTable = ActiveTableState.Spades(swept)
            _uiState.update { s ->
                val (tallies, recorded) = maybeRecordOutcome(s, nextTable)
                val shouldShield = s.settings.playMode == PlayMode.PASS_AND_PLAY &&
                    swept.outcome == MatchOutcome.ONGOING &&
                    swept.turn != current.data.turn
                s.copy(
                    activeTable = nextTable,
                    undoStack = emptyList(),
                    awaitingPassReveal = shouldShield,
                    sessionTallies = tallies,
                    matchRecorded = recorded,
                    rivalBanter = buildOutcomeBanterOrKeep(s, swept.outcome)
                )
            }
            maybeScheduleRivalTurn()
        }
    }

    // --- GIN RUMMY INTERACTIONS ---
    fun onGinDrawStock() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.GinRummy ?: return
        if (!canHumanAct(ui, active)) return
        val step = GinRummyEngine.drawFromStock(active.data)
        if (step.state == active.data) return
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        commitHumanState(active, ActiveTableState.GinRummy(step.state), active, null, revealsHiddenCards = true)
    }

    fun onGinDrawDiscard() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.GinRummy ?: return
        if (!canHumanAct(ui, active)) return
        val step = GinRummyEngine.drawFromDiscard(active.data)
        if (step.state == active.data) return
        soundEngine.playSfx(ParlorSfx.CARD_DEAL)
        commitHumanState(active, ActiveTableState.GinRummy(step.state), active, null)
    }

    fun onGinDiscardCard(card: PlayingCard) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.GinRummy ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY
        val step = GinRummyEngine.discardCard(active.data, card, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        playMoveOrOutcomeSfx(ParlorSfx.CARD_SNAP, step.state.outcome)
        commitHumanState(active, ActiveTableState.GinRummy(step.state), null, buildPlayerBanter(false, step.state.outcome))
        maybeScheduleRivalTurn()
    }

    fun onGinKnockOrGin() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.GinRummy ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY
        val step = GinRummyEngine.knockWithBestDiscard(active.data, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        playMoveOrOutcomeSfx(ParlorSfx.WILD_OR_BONUS, step.state.outcome)
        commitHumanState(active, ActiveTableState.GinRummy(step.state), null, buildPlayerBanter(true, step.state.outcome))
    }

    // --- CRIBBAGE INTERACTIONS ---
    fun onCribbageToggleCribCard(cardId: String) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Cribbage ?: return
        if (!canHumanAct(ui, active)) return
        val next = CribbageEngine.toggleCribSelection(active.data, cardId)
        if (next != active.data) {
            soundEngine.playSfx(ParlorSfx.CARD_FLIP)
            _uiState.update { it.copy(activeTable = ActiveTableState.Cribbage(next)) }
        }
    }

    fun onCribbageCommitCrib() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Cribbage ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY
        val step = CribbageEngine.commitCribDiscard(active.data, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = when {
            step.peggedPoints > 0 -> ParlorSfx.WILD_OR_BONUS
            step.starterCut -> ParlorSfx.CARD_FLIP
            else -> ParlorSfx.CARD_SNAP
        }
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        commitHumanState(
            active,
            ActiveTableState.Cribbage(step.state),
            active,
            buildPlayerBanter(step.peggedPoints > 0, step.state.outcome),
            revealsHiddenCards = step.starterCut
        )
        maybeScheduleRivalTurn()
    }

    fun onCribbagePlayPegCard(card: PlayingCard) {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Cribbage ?: return
        if (!canHumanAct(ui, active)) return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY
        val step = CribbageEngine.playPegCard(active.data, card, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        val sfx = when {
            step.peggedPoints >= 2 -> ParlorSfx.WILD_OR_BONUS
            step.peggedPoints == 1 -> ParlorSfx.BOOK_OR_TRICK
            else -> ParlorSfx.CARD_SNAP
        }
        playMoveOrOutcomeSfx(sfx, step.state.outcome)
        val enteredShow = step.state.phase == CribbagePhase.SHOW_REVIEW
        commitHumanState(
            previous = active,
            nextTable = ActiveTableState.Cribbage(step.state),
            undoSnapshot = active,
            banter = buildPlayerBanter(step.peggedPoints >= 2, step.state.outcome),
            suppressPassShield = enteredShow,
            revealsHiddenCards = enteredShow
        )
        maybeScheduleRivalTurn()
    }

    fun onCribbageNextHand() {
        val ui = _uiState.value
        val active = ui.activeTable as? ActiveTableState.Cribbage ?: return
        val passAndPlay = ui.settings.playMode == PlayMode.PASS_AND_PLAY
        val step = CribbageEngine.startNextHand(active.data, passAndPlay = passAndPlay)
        if (step.state == active.data) return
        cancelPendingJobs()
        _uiState.update {
            it.copy(
                activeTable = ActiveTableState.Cribbage(step.state),
                undoStack = emptyList(),
                isDealing = true,
                dealSequenceId = it.dealSequenceId + 1,
                awaitingPassReveal = false
            )
        }
        launchDealSequence(scheduleRivalAfter = true)
    }

    // --- CORE TURN COMMIT & AI SCHEDULER ---

    private fun canHumanAct(ui: ParlorUiState, active: ActiveTableState): Boolean {
        if (ui.isDealing || ui.isRivalThinking || ui.awaitingPassReveal || active.outcome != MatchOutcome.ONGOING) return false
        if (ui.settings.playMode == PlayMode.VS_RIVAL && active.currentTurn == CardSeat.PLAYER_TWO) return false
        return true
    }

    private fun commitHumanState(
        previous: ActiveTableState,
        nextTable: ActiveTableState,
        undoSnapshot: ActiveTableState?,
        banter: String?,
        suppressPassShield: Boolean = false,
        revealsHiddenCards: Boolean = false
    ) {
        _uiState.update { state ->
            // A move that turns up a hidden card (a draw from the stock, a Go Fish ask, the
            // Cribbage starter cut) can't be taken back — otherwise undo becomes a free peek.
            val updatedUndo = when {
                revealsHiddenCards -> emptyList()
                undoSnapshot != null -> (state.undoStack + clearHint(undoSnapshot)).takeLast(24)
                else -> state.undoStack
            }

            val turnSwitched = nextTable.currentTurn != previous.currentTurn
            val shouldShield = !suppressPassShield &&
                state.settings.playMode == PlayMode.PASS_AND_PLAY &&
                nextTable.outcome == MatchOutcome.ONGOING &&
                turnSwitched

            val (tallies, recorded) = maybeRecordOutcome(state, nextTable)
            state.copy(
                activeTable = nextTable,
                undoStack = updatedUndo,
                awaitingPassReveal = shouldShield,
                rivalBanter = banter ?: state.rivalBanter,
                sessionTallies = tallies,
                matchRecorded = recorded
            )
        }
    }

    private fun maybeScheduleRivalTurn() {
        val state = _uiState.value
        if (state.settings.playMode != PlayMode.VS_RIVAL) return
        val active = state.activeTable ?: return
        if (active.outcome != MatchOutcome.ONGOING) return
        if (!isRivalTurn(active)) return

        aiJob?.cancel()
        val rival = state.settings.selectedRivalId
        val difficulty = state.settings.difficulty

        _uiState.update {
            it.copy(
                isRivalThinking = true,
                rivalBanter = rival.thinkingQuips.random()
            )
        }

        aiJob = viewModelScope.launch {
            delay(520L)
            val currentActive = _uiState.value.activeTable ?: return@launch
            if (currentActive.outcome != MatchOutcome.ONGOING || !isRivalTurn(currentActive)) {
                _uiState.update { it.copy(isRivalThinking = false) }
                return@launch
            }

            val result = withContext(Dispatchers.Default) {
                executeAiStep(currentActive, difficulty)
            }

            // Safety net: if the rival has no move that changes the table, stop here instead
            // of rescheduling forever with "thinking…" stuck on screen.
            if (result.nextTable == currentActive) {
                _uiState.update { it.copy(isRivalThinking = false) }
                return@launch
            }

            playMoveOrOutcomeSfx(result.sfx, result.nextTable.outcome)

            val banter = when (result.nextTable.outcome) {
                MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
                MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
                MatchOutcome.DRAW -> rival.drawQuips.random()
                MatchOutcome.ONGOING -> if (result.notable) rival.rivalGoodMoveQuips.random() else _uiState.value.rivalBanter
            }

            _uiState.update { s ->
                val (tallies, recorded) = maybeRecordOutcome(s, result.nextTable)
                s.copy(
                    activeTable = result.nextTable,
                    undoStack = if (result.revealsHiddenCards) emptyList() else s.undoStack,
                    isRivalThinking = false,
                    rivalBanter = banter,
                    sessionTallies = tallies,
                    matchRecorded = recorded
                )
            }

            if (result.triggerSpadesSweep) {
                scheduleSpadesTrickSweep()
            } else if (result.nextTable.outcome == MatchOutcome.ONGOING && isRivalTurn(result.nextTable)) {
                maybeScheduleRivalTurn()
            }
        }
    }

    companion object {
        internal data class AiStepResult(
            val nextTable: ActiveTableState,
            val notable: Boolean,
            val sfx: ParlorSfx,
            val triggerSpadesSweep: Boolean = false,
            val revealsHiddenCards: Boolean = false
        )

        internal fun executeAiStep(
            active: ActiveTableState,
            difficulty: Difficulty
        ): AiStepResult = when (active) {
            is ActiveTableState.CrazyEights -> {
                val (card, suit) = CrazyEightsEngine.chooseAiAction(active.data, difficulty)
                if (card != null) {
                    val step = CrazyEightsEngine.playCard(active.data, card, suit)
                    val sfx = if (step.playedWild) ParlorSfx.WILD_OR_BONUS else ParlorSfx.CARD_SNAP
                    AiStepResult(
                        nextTable = ActiveTableState.CrazyEights(step.state),
                        notable = step.playedWild,
                        sfx = sfx,
                        revealsHiddenCards = true
                    )
                } else {
                    val step = CrazyEightsEngine.drawFromStock(active.data)
                    val sfx = if (step.reshuffled) ParlorSfx.CARD_SHUFFLE else ParlorSfx.CARD_DEAL
                    AiStepResult(
                        nextTable = ActiveTableState.CrazyEights(step.state),
                        notable = false,
                        sfx = sfx,
                        revealsHiddenCards = step.drewCard
                    )
                }
            }
            is ActiveTableState.GoFish -> {
                val rank = GoFishEngine.chooseBestRank(active.data, difficulty)
                if (rank == null) {
                    AiStepResult(active, false, ParlorSfx.CARD_DEAL)
                } else {
                    val step = GoFishEngine.askForRank(active.data, rank)
                    val sfx = when {
                        step.completedBooks.isNotEmpty() -> ParlorSfx.WILD_OR_BONUS
                        step.gotMatch -> ParlorSfx.BOOK_OR_TRICK
                        else -> ParlorSfx.CARD_DEAL
                    }
                    AiStepResult(
                        nextTable = ActiveTableState.GoFish(step.state),
                        notable = step.gotMatch || step.completedBooks.isNotEmpty(),
                        sfx = sfx,
                        revealsHiddenCards = true
                    )
                }
            }
            is ActiveTableState.War -> {
                AiStepResult(active, false, ParlorSfx.CARD_FLIP)
            }
            is ActiveTableState.Spades -> {
                if (active.data.phase == SpadesPhase.BIDDING) {
                    val bid = SpadesEngine.estimateBid(active.data.playerTwoHand, difficulty)
                    val next = SpadesEngine.submitBid(active.data, bid)
                    AiStepResult(ActiveTableState.Spades(next), true, ParlorSfx.CARD_SNAP)
                } else {
                    val card = SpadesEngine.chooseBestCard(active.data, difficulty)
                    if (card == null) {
                        AiStepResult(active, false, ParlorSfx.CARD_SNAP)
                    } else {
                        val step = SpadesEngine.playCard(active.data, card)
                        val sfx = if (step.brokeSpades) ParlorSfx.WILD_OR_BONUS else ParlorSfx.CARD_SNAP
                        AiStepResult(
                            nextTable = ActiveTableState.Spades(step.state),
                            notable = step.brokeSpades || step.wonTrickBy == CardSeat.PLAYER_TWO,
                            sfx = sfx,
                            triggerSpadesSweep = step.trickCompleted,
                            revealsHiddenCards = true
                        )
                    }
                }
            }
            is ActiveTableState.GinRummy -> {
                val step = GinRummyEngine.executeAiStep(active.data, difficulty)
                val sfx = when {
                    step.knockedOrGin -> ParlorSfx.WILD_OR_BONUS
                    step.drewCard -> ParlorSfx.CARD_DEAL
                    else -> ParlorSfx.CARD_SNAP
                }
                AiStepResult(
                    nextTable = ActiveTableState.GinRummy(step.state),
                    notable = step.knockedOrGin,
                    sfx = sfx,
                    revealsHiddenCards = true
                )
            }
            is ActiveTableState.Cribbage -> {
                when (active.data.phase) {
                    CribbagePhase.DISCARD_TO_CRIB -> {
                        val picks = CribbageEngine.chooseBestCribDiscards(
                            active.data.playerTwoHand,
                            isDealer = active.data.dealer == CardSeat.PLAYER_TWO,
                            difficulty = difficulty
                        )
                        val step = CribbageEngine.commitCribDiscard(active.data, picks)
                        val sfx = when {
                            step.peggedPoints > 0 -> ParlorSfx.WILD_OR_BONUS
                            step.starterCut -> ParlorSfx.CARD_FLIP
                            else -> ParlorSfx.CARD_SNAP
                        }
                        AiStepResult(
                            nextTable = ActiveTableState.Cribbage(step.state),
                            notable = step.peggedPoints > 0,
                            sfx = sfx,
                            revealsHiddenCards = step.starterCut
                        )
                    }
                    CribbagePhase.PEGGING -> {
                        val card = CribbageEngine.chooseBestPegCard(active.data, difficulty)
                        if (card == null) {
                            AiStepResult(active, false, ParlorSfx.CARD_SNAP)
                        } else {
                            val step = CribbageEngine.playPegCard(active.data, card)
                            val sfx = when {
                                step.peggedPoints >= 2 -> ParlorSfx.WILD_OR_BONUS
                                step.peggedPoints == 1 -> ParlorSfx.BOOK_OR_TRICK
                                else -> ParlorSfx.CARD_SNAP
                            }
                            AiStepResult(
                                nextTable = ActiveTableState.Cribbage(step.state),
                                notable = step.peggedPoints >= 2,
                                sfx = sfx,
                                revealsHiddenCards = true
                            )
                        }
                    }
                    CribbagePhase.SHOW_REVIEW -> AiStepResult(active, false, ParlorSfx.CARD_FLIP)
                }
            }
        }
    }

    private fun isRivalTurn(active: ActiveTableState): Boolean = when (active) {
        is ActiveTableState.Spades -> active.data.phase != SpadesPhase.TRICK_COMPLETE && active.data.turn == CardSeat.PLAYER_TWO
        is ActiveTableState.Cribbage -> active.data.phase != CribbagePhase.SHOW_REVIEW && active.data.turn == CardSeat.PLAYER_TWO
        else -> active.currentTurn == CardSeat.PLAYER_TWO
    }

    private fun playMoveOrOutcomeSfx(moveSfx: ParlorSfx, outcome: MatchOutcome) {
        when (outcome) {
            MatchOutcome.ONGOING -> soundEngine.playSfx(moveSfx)
            MatchOutcome.PLAYER_ONE_WIN -> soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
            MatchOutcome.PLAYER_TWO_WIN -> {
                if (_uiState.value.settings.playMode == PlayMode.PASS_AND_PLAY) {
                    soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
                } else {
                    soundEngine.playSfx(ParlorSfx.DEFEAT_CADENCE)
                }
            }
            MatchOutcome.DRAW -> soundEngine.playSfx(ParlorSfx.DRAW_CADENCE)
        }
    }

    private fun buildPlayerBanter(notable: Boolean, outcome: MatchOutcome): String? {
        val state = _uiState.value
        if (state.settings.playMode != PlayMode.VS_RIVAL) {
            return when (outcome) {
                MatchOutcome.PLAYER_ONE_WIN -> "Player 1 wins the deal!"
                MatchOutcome.PLAYER_TWO_WIN -> "Player 2 wins the deal!"
                MatchOutcome.DRAW -> "Honors even — it's a draw!"
                MatchOutcome.ONGOING -> null
            }
        }
        val rival = state.settings.selectedRivalId
        return when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
            MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
            MatchOutcome.DRAW -> rival.drawQuips.random()
            MatchOutcome.ONGOING -> if (notable) rival.playerGoodMoveQuips.random() else null
        }
    }

    private fun buildOutcomeBanterOrKeep(state: ParlorUiState, outcome: MatchOutcome): String {
        if (outcome == MatchOutcome.ONGOING) return state.rivalBanter
        return buildPlayerBanter(false, outcome) ?: state.rivalBanter
    }

    private fun maybeRecordOutcome(
        state: ParlorUiState,
        nextTable: ActiveTableState
    ): Pair<Map<CardGameType, SessionTally>, Boolean> {
        if (state.matchRecorded || nextTable.outcome == MatchOutcome.ONGOING) {
            return state.sessionTallies to state.matchRecorded
        }
        val prev = state.sessionTallies[nextTable.gameType] ?: SessionTally()
        val updated = when (nextTable.outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> prev.copy(wins = prev.wins + 1)
            MatchOutcome.PLAYER_TWO_WIN -> prev.copy(losses = prev.losses + 1)
            MatchOutcome.DRAW -> prev.copy(draws = prev.draws + 1)
            MatchOutcome.ONGOING -> prev
        }
        return (state.sessionTallies + (nextTable.gameType to updated)) to true
    }

    private fun clearHint(table: ActiveTableState): ActiveTableState = when (table) {
        is ActiveTableState.CrazyEights -> ActiveTableState.CrazyEights(table.data.copy(hintCardId = null, hintDraw = false))
        is ActiveTableState.GoFish -> ActiveTableState.GoFish(table.data.copy(hintRank = null))
        is ActiveTableState.War -> ActiveTableState.War(table.data.copy(hintAction = false))
        is ActiveTableState.Spades -> ActiveTableState.Spades(table.data.copy(hintCardId = null, hintBid = null))
        is ActiveTableState.GinRummy -> ActiveTableState.GinRummy(
            table.data.copy(hintCardId = null, hintDrawDiscard = false, hintDrawStock = false, hintKnock = false)
        )
        is ActiveTableState.Cribbage -> ActiveTableState.Cribbage(table.data.copy(hintCardIds = emptySet()))
    }

    private fun createInitialTable(game: CardGameType): ActiveTableState {
        val passAndPlay = _uiState.value.settings.playMode == PlayMode.PASS_AND_PLAY
        return when (game) {
            CardGameType.CRAZY_EIGHTS -> ActiveTableState.CrazyEights(CrazyEightsEngine.initialState())
            CardGameType.GO_FISH -> ActiveTableState.GoFish(GoFishEngine.initialState())
            CardGameType.WAR -> ActiveTableState.War(WarEngine.initialState())
            CardGameType.SPADES -> ActiveTableState.Spades(SpadesEngine.initialState())
            CardGameType.GIN_RUMMY -> ActiveTableState.GinRummy(GinRummyEngine.initialState())
            CardGameType.CRIBBAGE -> ActiveTableState.Cribbage(CribbageEngine.initialState(passAndPlay = passAndPlay))
        }
    }

    private fun cancelPendingJobs() {
        aiJob?.cancel()
        hintJob?.cancel()
        sweepJob?.cancel()
        dealJob?.cancel()
    }
}
