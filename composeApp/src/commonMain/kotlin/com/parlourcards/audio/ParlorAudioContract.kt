package com.parlourcards.audio

enum class ParlorSfx {
    CARD_SHUFFLE,
    CARD_DEAL,
    CARD_SNAP,
    CARD_FLIP,
    BOOK_OR_TRICK,
    WILD_OR_BONUS,
    HINT_CHIME,
    UNDO_TAP,
    VICTORY_FANFARE,
    DEFEAT_CADENCE,
    DRAW_CADENCE
}

enum class ParlorMusicTrack(val id: String, val displayName: String, val subtitle: String) {
    EVENING_WALTZ(
        id = "waltz",
        displayName = "Evening Waltz",
        subtitle = "Warm felt-piano chamber 3/4"
    ),
    FIRESIDE_PARLOR(
        id = "parlor",
        displayName = "Fireside Ragtime",
        subtitle = "Breezy vintage Parlour swing"
    );

    companion object {
        fun fromId(id: String): ParlorMusicTrack = entries.find { it.id == id } ?: EVENING_WALTZ
    }
}

interface ParlorAudioEngine {
    fun updateSettings(
        sfxEnabled: Boolean,
        musicEnabled: Boolean,
        track: ParlorMusicTrack,
        volume: Float
    )

    fun onForegroundChanged(inForeground: Boolean)

    fun playSfx(sfx: ParlorSfx)

    fun release()
}
