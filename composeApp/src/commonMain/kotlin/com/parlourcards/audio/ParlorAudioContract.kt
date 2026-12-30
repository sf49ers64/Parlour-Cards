package com.parlourcards.audio

import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

enum class ParlorMusicScene {
    MAIN_MENU,
    GAMEPLAY
}

enum class ParlorMusicTrack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val fileBaseName: String,
    val isMenuOnly: Boolean = false
) {
    GRAND_OVERTURE(
        id = "overture",
        displayName = "Grand Parlour Overture",
        subtitle = "Welcoming chamber theme for the Parlour Hall",
        fileBaseName = "music_menu_grand_overture",
        isMenuOnly = true
    ),
    BACH_GOLDBERG_ARIA(
        id = "bach_goldberg_aria",
        displayName = "Goldberg Variations: Aria",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_01_goldberg_aria"
    ),
    BACH_GOLDBERG_VAR13(
        id = "bach_goldberg_var13",
        displayName = "Goldberg Variations: Variation 13",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_02_goldberg_var13"
    ),
    BACH_PRELUDE_C(
        id = "bach_prelude_c",
        displayName = "Prelude in C Major, BWV 846",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_03_bach_prelude_c"
    ),
    BACH_PRELUDE_E_FLAT_MINOR(
        id = "bach_prelude_eflat_minor",
        displayName = "Prelude in E-flat Minor, BWV 853",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_04_bach_prelude_eflat_minor"
    ),
    BACH_PRELUDE_B_FLAT_MINOR(
        id = "bach_prelude_bflat_minor",
        displayName = "Prelude in B-flat Minor, BWV 867",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_05_bach_prelude_bflat_minor"
    ),
    BACH_PRELUDE_B_MINOR(
        id = "bach_prelude_b_minor",
        displayName = "Prelude in B Minor, BWV 869",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_06_bach_prelude_b_minor"
    ),
    BACH_PRELUDE_C_SHARP_MINOR(
        id = "bach_prelude_csharp_minor",
        displayName = "Prelude in C-sharp Minor, BWV 849",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_07_bach_prelude_csharp_minor"
    ),
    SCHUBERT_SONATA_D664_ANDANTE(
        id = "schubert_d664_andante",
        displayName = "Sonata in A Major, D. 664: Andante",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_08_schubert_d664"
    ),
    SCHUBERT_SONATA_D568_ANDANTE(
        id = "schubert_d568_andante",
        displayName = "Sonata in E-flat, D. 568: Andante molto",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_09_schubert_d568"
    ),
    LISZT_CONSOLATION_3(
        id = "liszt_consolation_3",
        displayName = "Consolation No. 3",
        subtitle = "Franz Liszt — solo piano",
        fileBaseName = "music_piano_10_liszt_consolation3"
    ),
    CHOPIN_NOCTURNE_C_MINOR(
        id = "chopin_nocturne_c_minor",
        displayName = "Nocturne in C Minor, B. 108",
        subtitle = "Frédéric Chopin — solo piano",
        fileBaseName = "music_piano_11_chopin_nocturne_c_minor"
    ),
    CHOPIN_NOCTURNE_G_MAJOR(
        id = "chopin_nocturne_g_major",
        displayName = "Nocturne in G Major, Op. 37 No. 2",
        subtitle = "Frédéric Chopin — Olga Gurevich, piano",
        fileBaseName = "music_piano_12_chopin_nocturne_g"
    );

    companion object {
        val gameplayTracks: List<ParlorMusicTrack> = entries.filterNot { it.isMenuOnly }
    }
}

/**
 * Equal-power gain curves for smooth musical fades without abrupt volume jumps.
 */
object MusicFadeCurves {
    private const val HALF_PI = (PI / 2.0)

    fun fadeOutGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f).toDouble()
        return cos(t * HALF_PI).toFloat().coerceIn(0f, 1f)
    }

    fun fadeInGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f).toDouble()
        return sin(t * HALF_PI).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Shuffle-bag queue that plays every gameplay track in random order before repeating
 * and avoids back-to-back repeats across shuffle cycles.
 */
class GameplayShuffleBag(
    private val tracks: List<ParlorMusicTrack> = ParlorMusicTrack.gameplayTracks,
    private val shuffler: (List<ParlorMusicTrack>) -> List<ParlorMusicTrack> = { it.shuffled() }
) {
    private val queue = ArrayDeque<ParlorMusicTrack>()
    var lastTrack: ParlorMusicTrack? = null
        private set

    fun next(): ParlorMusicTrack {
        require(tracks.isNotEmpty()) { "Gameplay music list must not be empty" }
        if (queue.isEmpty()) {
            queue.addAll(shuffler(tracks))
        }
        if (queue.size > 1 && queue.first() == lastTrack) {
            queue.addLast(queue.removeFirst())
        }
        val next = queue.removeFirst()
        lastTrack = next
        return next
    }
}

interface ParlorAudioEngine {
    val nowPlayingTrack: StateFlow<ParlorMusicTrack>
    fun updateSettings(sfxEnabled: Boolean, musicEnabled: Boolean, volume: Float)
    fun setScene(scene: ParlorMusicScene, pickFreshGameplayTrack: Boolean = false)
    fun onForegroundChanged(inForeground: Boolean)
    fun playSfx(sfx: ParlorSfx)
    fun release()
}
