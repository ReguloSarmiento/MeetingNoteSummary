# Meeting Note Summary (Android)

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24-blue?style=flat-square)](https://developer.android.com/about/versions/nougat)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-37-blue?style=flat-square)](https://developer.android.com)
[![AI Engine](https://img.shields.io/badge/AI-Deepgram%20Nova--3%20%2F%20Nova--2-13EF93?style=flat-square)](https://deepgram.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square)](LICENSE)

A production-grade Android application built with **Jetpack Compose**, **Material 3 Adaptive**, **Room Database**, **WorkManager**, and **Deepgram AI Voice Intelligence**. 

Captures high-fidelity live microphone audio in real-time, streams speech tokens over WebSockets, generates executive summaries, key topics, action items, and diarized speaker turns, and provides offline background sync.

---

## 📸 App Screenshots

| 1. Saved Meetings & Search | 2. Live Recording & Waveform | 3. AI Insights & Tasks (Dark) | 4. AI Insights & Tasks (Light) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_history_screen.png" width="220" alt="Meeting History Screen"/> | <img src="docs/screenshots/02_live_recording.png" width="220" alt="Live Recording Screen"/> | <img src="docs/screenshots/03_meeting_insights.png" width="220" alt="Meeting Insights Screen (Dark)"/> | <img src="docs/screenshots/04_meeting_insights_light.png" width="220" alt="Meeting Insights Screen (Light)"/> |

---

## 📑 Table of Contents

- [App Screenshots](#-app-screenshots)
- [Key Features](#-key-features)
- [System Architecture](#-system-architecture)
- [Prerequisites & Setup](#-prerequisites--setup)
- [Build & Run](#-build--run)
- [Android Permissions](#-android-permissions)
- [Testing & Quality Assurance](#-testing--quality-assurance)
- [Project Structure](#-project-structure)
- [Offline Resilience & Sync](#-offline-resilience--sync)
- [Contributing](#-contributing)
- [License](#-license)

---

## 🚀 Key Features

* **Real-time Live Audio Streaming**: Captures 16kHz 16-bit PCM microphone audio and streams tokens via Deepgram Nova-3 WebSockets with a dynamic, real-time audio waveform visualizer.
* **Resilient Audio Buffer**: Features a 60-chunk ring buffer (~3–5s audio cache) and exponential backoff auto-reconnecting WebSocket stream during brief network interruptions.
* **Offline-First & Background Sync**: Automatically saves audio files locally as `PENDING_ANALYSIS`. Uses **WorkManager** (`NetworkType.CONNECTED`) to automatically process pending recordings when network connectivity is restored.
* **Diarized Speaker Turns & AI Insights**: Extracts full-text summaries, key topics chips, actionable next-step checklists, and distinct speaker turns ("Speaker A", "Speaker B") with precise sub-second timestamps (via Deepgram Nova-2 REST intelligence).
* **Adaptive Multi-Pane Navigation**: Built on **Jetpack Navigation 3** and **Material 3 Adaptive Layouts** (`ListDetailSceneStrategy`), seamlessly scaling across compact phones, foldables, and large tablet displays.
* **Interactive Media Player**: Integrated **Jetpack Media3 ExoPlayer** bottom bar with playback speed adjustment (1.0x – 2.0x), 15s forward/rewind skips, and audio waveform seeking.
* **Instant Search & Export**: Real-time meeting search by title or topic, one-tap copy-to-clipboard actions, and native Android share sheet integration.

---

## 🛠️ System Architecture

The application strictly adheres to **Clean Architecture**, **Unidirectional Data Flow (UDF)**, and Android architectural best practices:

* **Presentation Layer**: Built 100% in **Jetpack Compose** with Material 3 Adaptive styling, Hilt-injected ViewModels (`MeetingViewModel`, `MeetingHistoryViewModel`), and Jetpack Navigation 3.
* **Domain Layer**: Vendor-agnostic `VoiceIntelligenceEngine` interface and pure Kotlin domain models (`MeetingIntelligence`, `SpeakerTurn`).
* **Data Layer**: Single source of truth `MeetingRepository`, Room SQLite persistence with atomic `@Transaction` operations, foreground microphone recording service (`AudioRecordingService`), and background sync workers (`MeetingAnalysisWorker`).

For comprehensive diagrams, sequence flows, and component matrices, refer to [ARCHITECTURE.md](./ARCHITECTURE.md).

---

## 📋 Prerequisites & Setup

### Requirements
- **Android Studio**: Android Studio Ladybug (2024.2.1) or newer.
- **JDK**: Java 17 or Java 21.
- **Android SDK**: Min SDK **24** (Android 7.0+) | Target SDK **37** (Android 16+ / Preview).
- **Deepgram API Key**: Free API key from the [Deepgram Console](https://console.deepgram.com/).
  * Live transcription uses **Deepgram Nova-3** over WebSockets.
  * Post-meeting intelligence analysis (summary, topics, action items, diarization) uses **Deepgram Nova-2** REST endpoints.

### Quick Setup

1. **Clone the repository:**
   ```bash
   git clone https://github.com/ReguloSarmiento/MeetingNoteSummary.git
   cd MeetingNoteSummary
   ```

2. **Configure your API Key:**
   Copy the example properties file and add your Deepgram API Key:
   ```bash
   cp local.properties.example local.properties
   ```
   Open `local.properties` and paste your key:
   ```properties
   DEEPGRAM_API_KEY=your_deepgram_api_key_here
   ```
   > [!NOTE]
   > `local.properties` is explicitly ignored by `.gitignore` and will never be committed to version control.

---

## 🔨 Build & Run

### Build via Gradle
```bash
# Build Debug APK
./gradlew assembleDebug

# Build and verify compilation
./gradlew build
```

### Run on a Connected Device / Emulator
```bash
./gradlew installDebug
```
Or open the project in **Android Studio** and click **Run 'app'** (`Ctrl+R` / `Cmd+R`).

---

## 🔒 Android Permissions

| Permission | Type | Rationale |
| :--- | :--- | :--- |
| `RECORD_AUDIO` | Runtime | Required to capture microphone audio during meetings. |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Notifies the user while the foreground recording service is active. |
| `FOREGROUND_SERVICE` | Install-time | Keeps the audio recording service running when the screen turns off or app is backgrounded. |
| `FOREGROUND_SERVICE_MICROPHONE` | Install-time (API 34+) | Declares microphone foreground service type as required by Android 14+. |
| `INTERNET` | Install-time | Communicates with Deepgram WebSocket and REST APIs. |

---

## 🧪 Testing & Quality Assurance

The codebase includes comprehensive unit tests covering business logic, data conversion, state management, and mock network clients:

```bash
# Run all unit tests
./gradlew testDebugUnitTest
```

### Test Suite Highlights
- **`AudioRecorderTest` & `WavConverterTest`**: Verifies 16kHz PCM capture parameters, little-endian RIFF header generation, and WAV file integrity.
- **`MeetingRepositoryTest`**: Tests transactional Room database writes, entity-to-domain mapping, and voice engine delegation.
- **`MeetingViewModelTest` & `MeetingHistoryViewModelTest`**: Validates UDF state transitions, timer updates, and live search filtering.
- **`DeepgramIntelligenceClientTest`**: Tests parsing of summaries, topics, action items, and diarized turns.
- **`ConvertersTest`**: Ensures Room SQLite JSON serialization/deserialization for list types.

---

## 📱 Project Structure

```text
MeetingNoteSummary/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/meetingnotesummary/
│   │   │   │   ├── data/
│   │   │   │   │   ├── audio/          # AudioRecorder, AudioRecordingService, WavConverter
│   │   │   │   │   ├── config/         # ApiKeyProvider (BuildConfig reader)
│   │   │   │   │   ├── local/          # AppDatabase, MeetingDao, Entities (Room DB)
│   │   │   │   │   ├── remote/         # DeepgramLiveStreamer (WS), DeepgramIntelligenceClient (REST)
│   │   │   │   │   ├── repository/     # MeetingRepository (Single Source of Truth)
│   │   │   │   │   └── worker/         # MeetingAnalysisWorker (WorkManager Offline Sync)
│   │   │   │   ├── di/                 # Dagger Hilt Modules (AppModule, VoiceEngineModule)
│   │   │   │   ├── domain/             # Domain Models & Engine Contracts
│   │   │   │   ├── ui/                 # Jetpack Compose UI
│   │   │   │   │   ├── history/        # MeetingHistoryScreen, HistoryList, HistoryDetails
│   │   │   │   │   ├── meeting/        # MeetingScreen, MeetingSummaryScreen, AudioPlayer
│   │   │   │   │   ├── navigation/     # AppRoute, Navigation 3 Destinations
│   │   │   │   │   └── theme/          # Material 3 Color Schemes & Typography
│   │   │   │   ├── MainActivity.kt     # App Entry Activity & Navigation 3 Setup
│   │   │   │   └── MeetingApplication.kt# Hilt Application Class
│   │   │   ├── res/                    # Vector Drawables, Mipmaps, Values, Themes
│   │   │   └── AndroidManifest.xml     # App Manifest & Service Declarations
│   │   └── test/                       # Unit Test Suite (JUnit 4, Coroutines Test)
│   └── build.gradle.kts                # App-level build script & dependency versions
├── gradle/
│   └── libs.versions.toml              # Centralized Gradle Version Catalog
├── ARCHITECTURE.md                     # Deep-dive System Architecture & Design Specification
├── local.properties.example            # Template configuration for API keys
└── README.md                           # Project documentation
```

---

## 🔄 Offline Resilience & Sync

Meeting Note Summary is engineered for real-world network instability:

```
[Audio Recording Complete]
           │
           ▼
[Convert PCM to .wav locally]
           │
           ▼
[Insert Room Record as PENDING_ANALYSIS]
           │
    Network Available?
     ├── YES ──► [Direct Deepgram REST Call] ──► [Update Room to COMPLETED]
     │
     └── NO  ──► [Enqueue WorkManager Sync]
                       │
             (Wait for NetworkType.CONNECTED)
                       │
                       ▼
                 [Background Sync Executes] ──► [Update Room to COMPLETED]
```

1. Raw audio is always safely persisted on the local filesystem as a standard `.wav` file before network processing begins.
2. If internet connection is lost, the meeting is flagged as `PENDING_ANALYSIS`.
3. An expedited `OneTimeWorkRequest` is registered with Android's `WorkManager` with a `NetworkType.CONNECTED` constraint.
4. When connectivity resumes, the worker seamlessly finishes analysis and updates the Room database in the background.

---

## 🤝 Contributing

Contributions, issues, and feature requests are welcome!

1. Fork the Project.
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`).
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`).
4. Push to the Branch (`git push origin feature/AmazingFeature`).
5. Open a Pull Request.

---

## 📄 License

This project is open source and available under the [Apache License 2.0](http://www.apache.org/licenses/LICENSE-2.0).
