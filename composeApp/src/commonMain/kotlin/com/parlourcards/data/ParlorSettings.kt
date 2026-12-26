package com.parlourcards.data

import com.parlourcards.audio.ParlorMusicTrack
import com.parlourcards.model.Difficulty
import com.parlourcards.model.PlayMode
import com.parlourcards.model.RivalId
import kotlinx.coroutines.flow.Flow

data class ParlorSettings(
    val darkParlorMode: Boolean = true,
    val tableFinishId: String = "emerald",
    val selectedRivalId: RivalId = RivalId.DUCHESS,
    val difficulty: Difficulty = Difficulty.CLUB,
    val playMode: PlayMode = PlayMode.VS_RIVAL,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ,
    val musicVolume: Float = 0.45f,
    val fourColorDeck: Boolean = false,
    val showBanter: Boolean = true
)

interface ParlorSettingsStore {
    val settingsFlow: Flow<ParlorSettings>

    suspend fun setDarkParlorMode(enabled: Boolean)
    suspend fun setTableFinish(finishId: String)
    suspend fun setSelectedRival(rival: RivalId)
    suspend fun setDifficulty(difficulty: Difficulty)
    suspend fun setPlayMode(mode: PlayMode)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setSfxEnabled(enabled: Boolean)
    suspend fun setMusicEnabled(enabled: Boolean)
    suspend fun setMusicTrack(track: ParlorMusicTrack)
    suspend fun setMusicVolume(volume: Float)
    suspend fun setFourColorDeck(enabled: Boolean)
    suspend fun setShowBanter(enabled: Boolean)
}
