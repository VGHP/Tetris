# Tetris

An Android application implementing Tetris using Jetpack Compose and custom 2D Canvas rendering.

## Tech Stack
* **Min SDK:** 29
* **Target/Compile SDK:** 36
* **Language:** Kotlin
* **UI Framework:** Jetpack Compose (Material 3, Canvas API)
* **Concurrency:** Kotlin Coroutines, StateFlow
* **Persistence:** AndroidX DataStore (Preferences)
* **Multiplayer Matchmaking:** Firebase Anonymous Auth & Realtime Database (opt-in)
* **Architecture:** MVVM + pure domain engine (`TetrisEngine`)

## Core Features
* **Unidirectional State Management:** `TetrisViewModel` orchestrates game loops, persistence, audio, and multiplayer via `StateFlow<GameState>`.
* **Pure Game Engine:** `TetrisEngine` encapsulates collision detection, wall-kick rotation, ghost projection, line clearing, serialization validation, and achievement evaluation.
* **Custom Canvas Rendering:** Dedicated `TetrisBoard` composable with 5 visual themes (Neon, Nyan Cat, Retro, Classic, Minimal), drop trails, clear animations, and next-piece preview.
* **Audio & Haptics:** `SoundManager` wraps `MediaPlayer` and `SoundPool` with proper lifecycle cleanup and automatic pause when backgrounded.
* **Local Persistence:** `SettingsStore` persists preferences, high scores, unlocked achievements, and saved game snapshots locally via DataStore.

## Security & Privacy
* **Zero Background Telemetry:** Firebase Analytics, ADID collection, Crashlytics, and Performance monitoring are explicitly disabled in `AndroidManifest.xml`.
* **Opt-In Networking:** Firebase Authentication is initialized lazily only when the user opens multiplayer actions; offline play produces no network traffic.
* **Local Data Isolation:** `android:allowBackup="false"` and explicit exclusion rules in `backup_rules.xml` and `data_extraction_rules.xml` prevent local preferences and saves from being uploaded to cloud backups or transferred off-device.
* **Transport Security:** `network_security_config.xml` enforces HTTPS-only traffic (`cleartextTrafficPermitted="false"`) and trusts only system CAs.
* **Hardened Multiplayer PvP:** Cryptographically random 6-character room codes (`SecureRandom`), deterministic shared piece seed, live opponent mini-board and score sync, garbage line attacks with counter-cancellation, disconnect/victory handling (`onDisconnect`), atomic Firebase transactions, and strict per-player rules in `database.rules.json`.

## Setup & Build Instructions
1. Clone the repository.
2. Copy `app/google-services.json.example` to `app/google-services.json` and fill in your Firebase project configuration (the real file is ignored by Git).
3. Deploy `database.rules.json` to your Firebase Realtime Database and enable Anonymous Authentication in Firebase Console.
4. Open the project in Android Studio with JDK 17 and build/run on an Android device or emulator (API 29+).

## License

Distributed under the [MIT License](LICENSE). Audio tracks are sourced from open free-to-distribute collections, and the splash artwork was created and edited specifically for this project.
