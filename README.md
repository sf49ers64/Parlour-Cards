# Parlour Cards

A classic Android & Web card-game compilation inspired by vintage Parlour card packs, built with **Kotlin** and **Compose Multiplatform (Material 3)**. Play six traditional card games offline on Android or instantly in your browser against illustrated AI rivals or locally in Pass & Play mode.

**Play Online:** https://sf49ers64.github.io/Parlour-Cards/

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

- **Play Anywhere (Android & Web)**: Shared Compose Multiplatform UI and game engines compiled natively for Android and to Kotlin/WasmJs for modern desktop and mobile browsers.
- **Illustrated Parlour Rivals**: Challenge *Capt. Redbeard* (Novice), *Lady Evelyn* (Club), or *Prof. Barnaby* (Master), each with signature games, adaptive AI difficulty, and optional tabletop banter.
- **Pass & Play Mode**: Local two-player support with a privacy cover between turns so hands stay hidden.
- **Zero-Asset Procedural Audio**: Pure-Kotlin DSP sound effects (riffle shuffles, card deals, baize snaps, flips, chimes) and looping felt-piano background music (*Evening Waltz* and *Fireside Ragtime*) synthesized via Android `AudioTrack` or the browser Web Audio API.
- **Customizable Card Table**: Four table felt finishes (*Emerald Baize*, *Crimson Velvet*, *Admiralty Navy*, *Walnut Study*), optional 4-color deck, haptics, hints, undo, and an in-app Rulebook.
- **Persistent Settings**: Saved locally via Jetpack DataStore Preferences on Android and `localStorage` on the web.

## Tech Stack

- **Language**: Kotlin 2.4 Multiplatform (Android JVM 11 + Kotlin/WasmJs)
- **UI**: Compose Multiplatform 1.13, Material 3, adaptive navigation bar / rail for phones, tablets, and desktop browsers
- **State & Persistence**: Multiplatform `ViewModel`, Kotlin Coroutines & `StateFlow`, DataStore Preferences (Android), `localStorage` (Web)
- **Testing**: JUnit 4, Robolectric, Coroutines Test
- **Android SDK**: `minSdk 24`, `targetSdk 36`, `compileSdk 37`

## Project Structure

```text
composeApp/src/
├── commonMain/
│   ├── composeResources/            # Shared hero banner, rival portraits, game thumbnails, fonts, strings
│   └── kotlin/com/parlourcards/
│       ├── ParlorClassicsApp.kt     # Shared root Compose UI & adaptive scaffold
│       ├── audio/                   # Pure-Kotlin PCM synthesizer & ParlorAudioEngine contract
│       ├── data/                    # Shared ParlorSettings & ParlorSettingsStore contract
│       ├── engine/                  # Pure-Kotlin game engines & AI (all 6 games)
│       ├── model/ParlorModels.kt    # Game metadata, rivals, and rulebooks
│       ├── platform/                # expect/actual back handler
│       ├── ui/                      # Card rendering, dealing animations, tables, lobby, theme
│       └── viewmodel/ParlorViewModel.kt
├── androidMain/                     # Android AudioTrack engine, DataStore repository, BackHandler
└── wasmJsMain/                      # Browser entry point, Web Audio API engine, localStorage store, index.html

app/src/main/java/com/parlourcards/
└── MainActivity.kt                  # Thin Android launcher wiring platform services into ParlorClassicsApp
```

## Building & Testing

### Prerequisites
- JDK 17+ (tested with OpenJDK 21)
- Android SDK with platform `android-37` (auto-downloaded by Gradle if missing)

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Build Web (Kotlin/WasmJs) Distribution
```bash
./gradlew :composeApp:wasmJsBrowserDistribution
```
The production web bundle is output to `composeApp/build/dist/wasmJs/productionExecutable/`.

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```
The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

### Build Release APK
Provide a keystore at `my-upload-key.jks` (or via `KEYSTORE_PATH`) along with `STORE_PASSWORD` and `KEY_PASSWORD` environment variables, then run:
```bash
./gradlew :app:assembleRelease
```

## CI & Automated Deployments

- **[Deploy Web App (GitHub Pages)](.github/workflows/pages.yml)**: Builds `:composeApp:wasmJsBrowserDistribution` and deploys it to `https://sf49ers64.github.io/Parlour-Cards/` on every push to `main`.
- **[Android CI & APK Build](.github/workflows/android-ci.yml)**: Runs unit tests and builds a consistently signed release APK (using `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` repository secrets) on every push to `main`, manual dispatch, and version tag (`v*`).

## License

See [LICENSE](LICENSE) for details.
