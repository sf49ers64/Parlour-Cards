# Parlour Cards

A classic Android card-game compilation inspired by vintage Parlour card packs, built with **Kotlin** and **Jetpack Compose (Material 3)**. Play six traditional card games offline against illustrated AI rivals or locally in Pass & Play mode.

## Games Included

| Game | Description | Deal / Format |
| --- | --- | --- |
| **Crazy Eights** | Wild suit shedding with automatic discard reshuffling and a 3-draw cap per turn | 7-card hands, 52-card deck |
| **Go Fish** | Four-of-a-kind books with AI rank memory and bonus turns on hits/wishes | 7-card hands |
| **War** | Classic head-to-head flips, 3-card face-down War stakes, Double War, and Skirmish ×5 | 26-card split |
| **Spades** | Two-player trump trick-taking with bidding, overtricks, and broken-spades rules | 13-card hands |
| **Gin Rummy** | Exact optimal meld/deadwood solver, knock/Gin scoring, lay-offs, undercuts, and 2-card wall | 10-card hands |
| **Cribbage** | 61-point sprint with crib discards, His Heels, pegging to 31, Go scoring, and full Show breakdown | 6-card deal (4 kept + 2 crib) |

## Features

- **Illustrated Parlour Rivals**: Challenge *Capt. Redbeard* (Novice), *Lady Evelyn* (Club), or *Prof. Barnaby* (Master), each with signature games, adaptive AI difficulty, and optional tabletop banter.
- **Pass & Play Mode**: Local two-player support with a privacy cover between turns so hands stay hidden.
- **Zero-Asset Procedural Audio**: Pure-Kotlin DSP sound effects (riffle shuffles, card deals, baize snaps, flips, chimes) and looping felt-piano background music (*Evening Waltz* and *Fireside Ragtime*) synthesized via `AudioTrack`.
- **Customizable Card Table**: Four table felt finishes (*Emerald Baize*, *Crimson Velvet*, *Admiralty Navy*, *Walnut Study*), dark/light parlour modes, optional 4-color deck, haptics, hints, undo, and an in-app Rulebook.
- **Persistent Settings**: Saved locally via Jetpack DataStore Preferences.

## Tech Stack

- **Language**: Kotlin 2.4 / JVM 11
- **UI**: Jetpack Compose, Material 3, adaptive navigation bar / rail for phones and tablets
- **State & Persistence**: `AndroidViewModel`, Kotlin Coroutines & `StateFlow`, DataStore Preferences
- **Testing**: JUnit 4, Robolectric, Coroutines Test
- **Android SDK**: `minSdk 24`, `targetSdk 36`, `compileSdk 36.1`

## Project Structure

```text
app/src/main/java/com/parlourcards/
├── MainActivity.kt                  # Entry point & adaptive Parlour / Table scaffold
├── audio/ParlorSoundEngine.kt       # Procedural DSP SFX & looping music engine
├── data/ParlorPreferencesRepository.kt
├── engine/                          # Pure-Kotlin game engines & AI
│   ├── CardDeck.kt
│   ├── CrazyEightsEngine.kt
│   ├── CribbageEngine.kt
│   ├── GinRummyEngine.kt
│   ├── GoFishEngine.kt
│   ├── SpadesEngine.kt
│   └── WarEngine.kt
├── model/ParlorModels.kt            # Game metadata, rivals, and rulebooks
├── ui/
│   ├── cards/                       # Card rendering, dealing animations, and game tables
│   ├── components/                  # Cabinet cards and hero banner
│   ├── screens/                     # Lobby, Rivals, Rulebook, Settings, Active Table
│   └── theme/                       # Color palettes, typography, and table finishes
└── viewmodel/ParlorViewModel.kt     # Game session state, AI scheduling, hints, undo
```

## Building & Testing

### Prerequisites
- JDK 17+ (tested with OpenJDK 21)
- Android SDK with platform `android-36.1` and Build-Tools `36.0.0`

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Build Debug APK
```bash
./gradlew assembleDebug
```
The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

### Build Release APK
Provide a keystore at `my-upload-key.jks` (or via `KEYSTORE_PATH`) along with `STORE_PASSWORD` and `KEY_PASSWORD` environment variables, then run:
```bash
./gradlew assembleRelease
```

## CI & Automated APK Builds

The [Android CI & APK Build](.github/workflows/android-ci.yml) GitHub Actions workflow automatically runs unit tests and builds a consistently signed release APK (using `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` repository secrets) on every push to `main`, manual dispatch, and version tag (`v*`):
- **Workflow artifacts**: Download `parlour-cards-apk` from any completed run under the repository's **Actions** tab.
- **GitHub Releases**: Pushing a tag such as `v9.3` (`git tag v9.3 && git push origin v9.3`) automatically publishes a GitHub Release with the signed APK attached so updates install cleanly in-place.

## License

See [LICENSE](LICENSE) for details.
