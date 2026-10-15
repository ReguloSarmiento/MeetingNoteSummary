# Meeting Note Summary (Android)

A production-grade Android application built with **Jetpack Compose**, **Material 3 Adaptive**, **Room Database**, **WorkManager**, and **Deepgram AI Voice Intelligence**. Captures live microphone audio in real-time, streams speech tokens over WebSockets, generates executive summaries, key topics, action items, and diarized speaker turns, and provides offline background sync.

---

## 🚀 Key Features

* **Real-time Live Audio Streaming**: Captures 16kHz 16-bit PCM microphone audio and streams tokens via Deepgram Nova-3 WebSockets with a live waveform visualizer.
* **Resilient Audio Buffer**: Features a 60-chunk ring buffer and exponential backoff auto-reconnecting WebSocket stream during brief network interruptions.
* **Offline First & Background Sync**: Automatically saves audio files locally as `PENDING_ANALYSIS`. Uses **WorkManager** (`NetworkType.CONNECTED`) to analyze pending recordings when network connectivity is restored.
* **Diarized Speaker Turns & Insights**: Extracts full text summaries, key topics chips, action item checklists, and speaker turns ("Speaker A", "Speaker B") with precise timestamps.
* **Adaptive Multi-Pane Navigation**: Built on **Jetpack Navigation 3** and **Material 3 Adaptive Layouts** (`ListDetailSceneStrategy`) supporting phones, foldables, and tablets.
* **Interactive Media Player**: Integrated **Jetpack Media3 ExoPlayer** bar with playback speed adjustment (1.0x - 2.0x), 15s skip, and audio seeking.
* **Instant Search & Export**: Real-time meeting search by title or topic, copy-to-clipboard actions, and native Android share sheet integration.

---

## 🛠️ Architecture & Tech Stack

The project follows **Clean Architecture** and **Unidirectional Data Flow (UDF)** guidelines:

* **UI Layer**: Jetpack Compose, Material 3, Navigation 3, Hilt ViewModels (`MeetingViewModel`, `MeetingHistoryViewModel`).
* **Domain Layer**: Vendor-agnostic `VoiceIntelligenceEngine` contract and pure domain models (`MeetingIntelligence`, `SpeakerTurn`).
* **Data Layer**: Single source of truth `MeetingRepository`, Room SQLite persistence, `AudioRecorder` PCM engine, `AudioRecordingService` foreground service, and `WorkManager` background sync.

For full architectural details, diagrams, and component interactions, see [ARCHITECTURE.md](./ARCHITECTURE.md).

---

## 📋 Prerequisites & Setup

1. **Android Studio**: Android Studio Ladybug or newer.
2. **Min SDK**: API 24 (Android 7.0+) | **Target SDK**: API 37 (Android 15+).
3. **Deepgram API Key**:
   * Sign up for an API key at [Deepgram Console](https://console.deepgram.com/).
   * Add your API key to `local.properties` at the root of the project:
     ```properties
     DEEPGRAM_API_KEY=your_deepgram_api_key_here
     ```

---

## 📱 Project Structure

```text
MeetingNoteSummary/
├── app/
│   ├── src/main/java/com/example/meetingnotesummary/
│   │   ├── data/
│   │   │   ├── audio/          # AudioRecorder, AudioRecordingService, WavConverter
│   │   │   ├── config/         # ApiKeyProvider
│   │   │   ├── local/          # AppDatabase, MeetingDao, MeetingEntity, Converters
│   │   │   ├── remote/         # DeepgramLiveStreamer, DeepgramIntelligenceClient
│   │   │   ├── repository/     # MeetingRepository (Single Source of Truth)
│   │   │   └── worker/         # MeetingAnalysisWorker (WorkManager Sync)
│   │   ├── di/                 # Dagger Hilt Modules (AppModule, VoiceEngineModule)
│   │   ├── domain/             # Domain Models & Engine Contracts
│   │   ├── ui/                 # Jetpack Compose UI (history, meeting, navigation, theme)
│   │   └── MainActivity.kt     # App Entry Activity & Navigation 3 Setup
│   └── build.gradle.kts
├── ARCHITECTURE.md             # Detailed Clean Architecture & System Design Specs
└── README.md
```
