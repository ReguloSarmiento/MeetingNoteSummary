# Meeting Note Summary

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24-blue?style=flat-square)](https://developer.android.com/about/versions/nougat)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-37-blue?style=flat-square)](https://developer.android.com)
[![AI Engine](https://img.shields.io/badge/AI-Deepgram-13EF93?style=flat-square)](https://deepgram.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square)](LICENSE)

An Android app that records meetings, transcribes audio in real time using Deepgram, and automatically generates summaries, key topics, and action item checklists.

---

## 📸 Screenshots

| 1. Saved Meetings & Search | 2. Live Recording & Waveform | 3. AI Insights & Tasks (Dark) | 4. AI Insights & Tasks (Light) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_history_screen.png" width="220" alt="Meeting History Screen"/> | <img src="docs/screenshots/02_live_recording.png" width="220" alt="Live Recording Screen"/> | <img src="docs/screenshots/03_meeting_insights.png" width="220" alt="Meeting Insights Screen (Dark)"/> | <img src="docs/screenshots/04_meeting_insights_light.png" width="220" alt="Meeting Insights Screen (Light)"/> |

---

## 📑 Table of Contents

- [Features](#-features)
- [How It Works](#-how-it-works)
- [Architecture & Tech Stack](#-architecture--tech-stack)
- [Permissions](#-permissions)
- [Testing](#-testing)
- [Project Structure](#-project-structure)
- [License](#-license)

---

## ✨ Features

- **Live Transcription**: Streams audio in real time to Deepgram Nova-3 over WebSockets, with a live waveform visualizer as you speak.
- **AI Summary & Action Items**: Automatically summarizes the discussion, tags main topics, and extracts follow-up tasks into an interactive checklist.
- **Speaker Diarization**: Separates and labels different speakers with timestamps so the conversation is easy to read.
- **Built-in Audio Player**: Play back any recording directly in the app, with adjustable speed (1.0x – 2.0x), 15-second skip buttons, and seek controls.
- **Offline Support**: If connection drops during or after a meeting, the audio is safely saved locally and processed in the background once you're back online.
- **Adaptive Layout**: Designed with Jetpack Navigation 3 and Material 3 adaptive layouts to look great on phones, foldables, and tablets.
- **Quick Search & Sharing**: Filter past meetings by title or topic, copy notes with one tap, or share them through Android's system share sheet.

---

## 🔄 How It Works

1. **Record**: Tap record to start. A foreground service keeps recording uninterrupted even if you lock the screen or switch apps.
2. **Stream**: Audio is streamed live to Deepgram. A short local buffer prevents lost words if Wi-Fi or mobile data stutters.
3. **Analyze**: When you hit stop, the recording is saved as a `.wav` file, and Deepgram processes the audio for summaries, key points, action items, and speaker labels.
4. **Offline Queue**: If there's no internet connection when recording stops, Android's WorkManager holds the job and finishes analysis automatically when connectivity returns.

---

## 🛠️ Architecture & Tech Stack

The app follows standard Clean Architecture with Unidirectional Data Flow (UDF):

- **UI**: Jetpack Compose, Material 3, Navigation 3, and Hilt ViewModels.
- **Data & Storage**: Room database for local caching, Android AudioRecord for 16kHz PCM capture, and WorkManager for background sync.
- **Media**: Jetpack Media3 ExoPlayer for in-app audio playback.
- **Speech & AI**: Deepgram Java SDK and REST API (Nova-3 for live streaming, Nova-2 for post-meeting analysis).

For full architectural diagrams and database schema details, see [ARCHITECTURE.md](./ARCHITECTURE.md).

---

## 🔒 Permissions

| Permission | Why It's Needed |
| :--- | :--- |
| `RECORD_AUDIO` | To capture microphone audio during meetings. |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MICROPHONE` | Keeps recording active in the background when the screen is off. |
| `POST_NOTIFICATIONS` | Shows a recording status notification while active (Android 13+). |
| `INTERNET` | Connects to Deepgram for live transcription and summary generation. |

---

## 🧪 Testing

Run the unit test suite:
```bash
./gradlew testDebugUnitTest
```

---

## 📁 Project Structure

```text
MeetingNoteSummary/
├── app/
│   ├── src/main/java/com/example/meetingnotesummary/
│   │   ├── data/
│   │   │   ├── audio/          # Recording service, PCM capture, and WAV conversion
│   │   │   ├── config/         # API key configuration
│   │   │   ├── local/          # Room database, DAOs, and entities
│   │   │   ├── remote/         # Deepgram WebSocket streamer and REST client
│   │   │   ├── repository/     # MeetingRepository (single source of truth)
│   │   │   └── worker/         # WorkManager background sync
│   │   ├── di/                 # Dagger Hilt dependency injection
│   │   ├── domain/             # Domain models and interfaces
│   │   ├── ui/                 # Compose screens (history, recording, summary)
│   │   └── MainActivity.kt     # App entry point and navigation setup
│   └── build.gradle.kts
├── ARCHITECTURE.md             # System design and architecture specs
├── local.properties.example    # Template for API key configuration
└── README.md
```

---

## 📄 License

This project is open source under the [Apache License 2.0](http://www.apache.org/licenses/LICENSE-2.0).
