package com.parlourcards.data

import com.parlourcards.audio.ParlorMusicTrack
import com.parlourcards.model.Difficulty
import com.parlourcards.model.PlayMode
import com.parlourcards.model.RivalId
import kotlinx.browser.window
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BrowserSettingsStore : ParlorSettingsStore {
    private object Keys {
        const val DARK_PARLOR = "parlour_cards_dark_parlor_mode"
        const val TABLE_FINISH = "parlour_cards_table_finish_id"
        const val SELECTED_RIVAL = "parlour_cards_selected_rival_id"
        const val DIFFICULTY = "parlour_cards_difficulty"
        const val PLAY_MODE = "parlour_cards_play_mode"
        const val HAPTICS = "parlour_cards_haptics_enabled"
        const val SFX_ENABLED = "parlour_cards_sfx_enabled"
        const val MUSIC_ENABLED = "parlour_cards_music_enabled"
        const val MUSIC_TRACK = "parlour_cards_music_track"
        const val MUSIC_VOLUME = "parlour_cards_music_volume"
        const val FOUR_COLOR_DECK = "parlour_cards_four_color_deck"
        const val SHOW_BANTER = "parlour_cards_show_banter"
    }

    private val _settings = MutableStateFlow(loadInitial())
    override val settingsFlow: Flow<ParlorSettings> = _settings.asStateFlow()

    private fun readString(key: String): String? =
        runCatching { window.localStorage.getItem(key) }.getOrNull()

    private fun writeString(key: String, value: String) {
        runCatching { window.localStorage.setItem(key, value) }
    }

    private fun loadInitial(): ParlorSettings {
        val rival = RivalId.fromId(readString(Keys.SELECTED_RIVAL) ?: RivalId.DUCHESS.id)
        return ParlorSettings(
            darkParlorMode = readString(Keys.DARK_PARLOR)?.toBooleanStrictOrNull() ?: true,
            tableFinishId = readString(Keys.TABLE_FINISH) ?: "emerald",
            selectedRivalId = rival,
            difficulty = runCatching {
                Difficulty.valueOf(readString(Keys.DIFFICULTY) ?: rival.defaultDifficulty.name)
            }.getOrDefault(rival.defaultDifficulty),
            playMode = runCatching {
                PlayMode.valueOf(readString(Keys.PLAY_MODE) ?: PlayMode.VS_RIVAL.name)
            }.getOrDefault(PlayMode.VS_RIVAL),
            hapticsEnabled = readString(Keys.HAPTICS)?.toBooleanStrictOrNull() ?: true,
            sfxEnabled = readString(Keys.SFX_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicEnabled = readString(Keys.MUSIC_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicTrack = ParlorMusicTrack.fromId(readString(Keys.MUSIC_TRACK) ?: ParlorMusicTrack.EVENING_WALTZ.id),
            musicVolume = readString(Keys.MUSIC_VOLUME)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.45f,
            fourColorDeck = readString(Keys.FOUR_COLOR_DECK)?.toBooleanStrictOrNull() ?: false,
            showBanter = readString(Keys.SHOW_BANTER)?.toBooleanStrictOrNull() ?: true
        )
    }

    override suspend fun setDarkParlorMode(enabled: Boolean) {
        writeString(Keys.DARK_PARLOR, enabled.toString())
        _settings.update { it.copy(darkParlorMode = enabled) }
    }

    override suspend fun setTableFinish(finishId: String) {
        writeString(Keys.TABLE_FINISH, finishId)
        _settings.update { it.copy(tableFinishId = finishId) }
    }

    override suspend fun setSelectedRival(rival: RivalId) {
        writeString(Keys.SELECTED_RIVAL, rival.id)
        writeString(Keys.DIFFICULTY, rival.defaultDifficulty.name)
        _settings.update {
            it.copy(
                selectedRivalId = rival,
                difficulty = rival.defaultDifficulty
            )
        }
    }

    override suspend fun setDifficulty(difficulty: Difficulty) {
        writeString(Keys.DIFFICULTY, difficulty.name)
        _settings.update { it.copy(difficulty = difficulty) }
    }

    override suspend fun setPlayMode(mode: PlayMode) {
        writeString(Keys.PLAY_MODE, mode.name)
        _settings.update { it.copy(playMode = mode) }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        writeString(Keys.HAPTICS, enabled.toString())
        _settings.update { it.copy(hapticsEnabled = enabled) }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        writeString(Keys.SFX_ENABLED, enabled.toString())
        _settings.update { it.copy(sfxEnabled = enabled) }
    }

    override suspend fun setMusicEnabled(enabled: Boolean) {
        writeString(Keys.MUSIC_ENABLED, enabled.toString())
        _settings.update { it.copy(musicEnabled = enabled) }
    }

    override suspend fun setMusicTrack(track: ParlorMusicTrack) {
        writeString(Keys.MUSIC_TRACK, track.id)
        _settings.update { it.copy(musicTrack = track) }
    }

    override suspend fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        writeString(Keys.MUSIC_VOLUME, clamped.toString())
        _settings.update { it.copy(musicVolume = clamped) }
    }

    override suspend fun setFourColorDeck(enabled: Boolean) {
        writeString(Keys.FOUR_COLOR_DECK, enabled.toString())
        _settings.update { it.copy(fourColorDeck = enabled) }
    }

    override suspend fun setShowBanter(enabled: Boolean) {
        writeString(Keys.SHOW_BANTER, enabled.toString())
        _settings.update { it.copy(showBanter = enabled) }
    }
}
