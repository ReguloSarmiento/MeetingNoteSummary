# System Architecture & Design Specification

This document details the Clean Architecture, component relationships, data flow pipelines, database schema, and design decisions implemented in the **Meeting Note Summary** codebase.

---

## 1. System Architecture Overview

The codebase is organized into **Presentation (UI)**, **Domain**, and **Data** layers, ensuring loose coupling, high testability, and clear separation of concerns.

```text
+-----------------------------------------------------------------------------------+
|                           PRESENTATION / UI LAYER                                 |
|                                                                                   |
|   +---------------------------------------------------------------------------+   |
|   |                              MainActivity                                 |   |
|   |                (Jetpack Navigation 3 & Scene Strategy)                   |   |
|   +------------------------------------+--------------------------------------+   |
|                                        |                                          |
|            +---------------------------+---------------------------+              |
|            |                                                       |              |
|            v                                                       v              |
|   +--------------------------+                           +--------------------+   |
|   |      MeetingScreen       |                           | MeetingHistoryScreen|  |
|   |   (Live Recording UI)    |                           |  (Saved Meetings)  |   |
|   +------------+-------------+                           +---------+----------+   |
|                |                                                   |              |
|                v                                                   v              |
|   +--------------------------+                           +--------------------+   |
|   |     MeetingViewModel     |                           |MeetingHistoryViewModel|
|   +------------+-------------+                           +---------+----------+   |
|                |                                                   |              |
+----------------|---------------------------------------------------|--------------+
                 |                                                   |
                 +-------------------------+-------------------------+
                                           |
                                           v
+-----------------------------------------------------------------------------------+
|                           DATA & DOMAIN LAYERS                                    |
|                                                                                   |
|                        +---------------------------+                              |
|                        |     MeetingRepository     |                              |
|                        | (Single Source of Truth)  |                              |
|                        +-------------+-------------+                              |
|                                      |                                            |
|          +---------------------------+---------------------------+                |
|          |                           |                           |                |
|          v                           v                           v                |
|  +---------------+        +--------------------+       +-------------------+      |
|  | AudioRecorder |        | Deepgram Network   |       | AppDatabase /     |      |
|  | & Foreground  |        | Streamer & REST    |       | MeetingDao        |      |
|  | Service       |        | (Cloud Engine)     |       | (Room SQLite DB)  |      |
|  +---------------+        +----------+---------+       +-------------------+      |
|                                      |                           ^                |
|                                      |                           |                |
|                                      v                           |                |
|                           +--------------------+                 |                |
|                           | MeetingAnalysis    |-----------------+                |
|                           | Worker (WorkSync)  |  (Offline Sync)                  |
|                           +--------------------+                                  |
+-----------------------------------------------------------------------------------+
```

---

## 2. Component Interaction Diagram

```mermaid
flowchart TD
    subgraph UI ["Presentation / UI Layer"]
        MainActivity["MainActivity (Navigation 3)"]
        MeetingVM["MeetingViewModel (Live State)"]
        HistoryVM["MeetingHistoryViewModel (History State)"]
        MeetingScreen["MeetingScreen (Live Recording)"]
        HistoryScreen["MeetingHistoryScreen (Saved Meetings)"]
        SummaryScreen["MeetingSummaryScreen (AI Insights)"]
        DetailPane["MeetingDetailPane (Summary & Transcript)"]
        AudioPlayer["AudioPlayerBar (ExoPlayer Controls)"]
    end

    subgraph DOMAIN ["Domain Layer"]
        EngineInterface["VoiceIntelligenceEngine Contract"]
        IntelligenceModel["MeetingIntelligence Model"]
        SpeakerTurnModel["SpeakerTurn Model"]
    end

    subgraph DATA ["Data Layer"]
        Repository["MeetingRepository (Single Source of Truth)"]
        AudioRecorder["AudioRecorder (16kHz PCM Capture)"]
        AudioService["AudioRecordingService (Foreground Service)"]
        WavConverter["WavConverter (PCM to WAV)"]
        LiveStreamer["DeepgramLiveStreamer (WebSocket & Ring-Buffer)"]
        RESTClient["DeepgramIntelligenceClient (OkHttp REST)"]
        VoiceEngineImpl["DeepgramVoiceEngine Implementation"]
        RoomDB[("AppDatabase & MeetingDao (Room DB)")]
        WorkSync["MeetingAnalysisWorker (WorkManager Offline Sync)"]
    end

    subgraph EXTERNAL ["External Cloud Services"]
        DeepgramAPI["Deepgram APIs (Nova-3 WS & REST)"]
    end

    MainActivity --> MeetingScreen
    MainActivity --> HistoryScreen
    MainActivity --> SummaryScreen
    HistoryScreen --> DetailPane
    SummaryScreen --> DetailPane
    DetailPane --> AudioPlayer

    MeetingScreen <--> MeetingVM
    HistoryScreen <--> HistoryVM
    SummaryScreen <--> MeetingVM

    MeetingVM --> AudioRecorder
    MeetingVM --> AudioService
    MeetingVM --> LiveStreamer
    MeetingVM --> Repository
    HistoryVM --> Repository

    Repository --> EngineInterface
    Repository --> RoomDB
    Repository --> WavConverter
    VoiceEngineImpl -.-> EngineInterface
    VoiceEngineImpl --> RESTClient

    LiveStreamer <--> DeepgramAPI
    RESTClient <--> DeepgramAPI
    WorkSync --> Repository
    WorkSync -.-> DeepgramAPI
```

---

## 3. Data Flow Pipelines

### A. Live Streaming Recording Pipeline
1. **User Action**: Tap **Start Recording** in `MeetingScreen`.
2. **Audio Engine**: `MeetingViewModel` starts `AudioRecordingService` (`FOREGROUND_SERVICE_MICROPHONE`) and launches `AudioRecorder` capturing 16kHz 16-bit PCM audio on `Dispatchers.IO`.
3. **Real-time WebSocket Streaming**: PCM byte chunks are pushed via `SharedFlow` to `DeepgramLiveStreamer`, which streams audio to Deepgram Nova-3 API over WebSockets.
4. **Resilient Chunk Buffer**: If network drops briefly, audio chunks are cached in a 60-element ring-buffer (~3–5s). The client auto-reconnects using exponential backoff and flushes buffered chunks upon reconnection.
5. **UI Rendering**: Live hypothesis transcript snippets are emitted to `MeetingViewModel` and rendered in real-time.

### B. Post-Meeting Analysis & Offline Sync Pipeline
1. **User Action**: Tap **Stop Recording**. `AudioRecorder` closes PCM output.
2. **Local Persistence**: `MeetingRepository` converts raw PCM to `.wav` via `WavConverter` and saves the meeting record in Room as `PENDING_ANALYSIS`.
3. **Online Analysis Execution**: `DeepgramIntelligenceClient` executes batch REST analysis requesting summarization v2, key topics, action items, and diarized speaker turns. Upon success, Room updates entity status to `COMPLETED`.
4. **Offline Background Sync**: If the network is unavailable when recording completes, `MeetingAnalysisWorker` is enqueued with `NetworkType.CONNECTED` constraint. WorkManager automatically completes analysis when the device comes back online.

---

## 4. Database Schema & Entity Relationships

The local persistence layer utilizes **Room SQLite** with strong relational integrity and cascade-deletion semantics.

```mermaid
erDiagram
    meetings ||--o{ transcript_turns : "contains (CASCADE)"
    meetings {
        INTEGER id PK "Auto-generated ID"
        TEXT title "Session Title"
        INTEGER timestamp "Epoch milliseconds"
        TEXT transcript "Full raw transcript"
        TEXT summary "AI generated summary"
        TEXT topics "JSON list of strings"
        TEXT intents "JSON list of action items"
        TEXT audioFilePath "Local WAV file path"
        INTEGER durationSeconds "Duration in seconds"
        TEXT status "COMPLETED | PENDING_ANALYSIS | FAILED"
    }
    transcript_turns {
        INTEGER id PK "Auto-generated Turn ID"
        INTEGER meetingId FK "References meetings(id)"
        INTEGER speakerId "Speaker identifier (0, 1, 2...)"
        TEXT text "Spoken utterance content"
        REAL startSecs "Start offset in seconds"
        REAL endSecs "End offset in seconds"
    }
```

* **Relational Integrity**: `transcript_turns.meetingId` references `meetings.id` with `onDelete = ForeignKey.CASCADE`. Deleting a meeting automatically purges all child speaker turns.
* **Query Performance**: An index on `transcript_turns(meetingId)` ensures $O(1)$ lookup times when loading full meeting transcripts.
* **Atomic Transactions**: `MeetingDao.insertMeetingWithTurns` executes within `@Transaction`, preventing orphaned records if a write is interrupted.

---

## 5. Audio Capture & Processing Pipeline

```
  [Microphone Input]
          │
          ▼
    AudioRecord (16,000 Hz, 16-bit Mono Linear PCM, dynamic buffer via getMinBufferSize)
          │
          ├───────────────────────────────────────────────────────┐
          ▼                                                       ▼
[Peak Sample Calculation]                                  [File Output Stream]
          │                                                       │
  max(|(high << 8) | low|) / 32768.0                          raw.pcm
          │                                                       │
          ▼                                                       ▼
[Normalized 0.0 - 1.0 Flow]                                [WavConverter]
          │                                                       │
  Canvas Waveform UI                                       44-byte RIFF Header
                                                                  │
                                                                  ▼
                                                             meeting.wav
```

1. **Audio Parameters**:
   - Sample Rate: `16,000 Hz` (optimal for Deepgram acoustic models).
   - Channel: `CHANNEL_IN_MONO`.
   - Encoding: `ENCODING_PCM_16BIT`.
   - Buffer Sizing: Dynamically computed via `AudioRecord.getMinBufferSize(16000, CHANNEL_IN_MONO, ENCODING_PCM_16BIT)`.
2. **Real-time Amplitude Meter**:
   - Zero-allocation hot path using direct bit-shifting:
     $$\text{Sample} = |(\text{high} \ll 8) \lor \text{low}|, \quad \text{Amplitude} = \min\left(1.0, \frac{\max(\text{Sample})}{32768.0}\right)$$
   - Emitted via `SharedFlow<Float>` (`extraBufferCapacity = 16`, `DROP_OLDEST`) to drive fluid Canvas waveform animations in Compose.
3. **Deepgram AI Model Strategy**:
   - **Live Streaming**: Leverages **Deepgram Nova-3** (`ListenV1Model.NOVA3`) over WebSockets for low-latency interim and final speech recognition tokens.
   - **Batch Intelligence**: Leverages **Deepgram Nova-2** REST endpoints for post-meeting summarization, key topics, action items/intents, and speaker diarization.
4. **WAV Header Specification**:
   - `WavConverter` writes a standard little-endian 44-byte RIFF/WAVE header directly around raw PCM data, ensuring compatibility with Android's Media3 ExoPlayer and standard audio tools.

---

## 6. Resilience, Fallback & Error Recovery

| Failure Scenario | Mitigation Strategy | Result |
| :--- | :--- | :--- |
| **Brief Wi-Fi / Cell drop during live recording** | 60-chunk ring buffer caches up to ~5s of PCM audio; WebSocket auto-reconnects with exponential backoff. | Zero lost audio tokens; seamless streaming recovery. |
| **No Internet when stopping meeting** | Audio is already saved locally as `.wav`; record saved in Room as `PENDING_ANALYSIS`; WorkManager `MeetingAnalysisWorker` is enqueued with `NetworkType.CONNECTED`. | Meeting is safe; analysis automatically runs in background once online. |
| **AI Intelligence API endpoint partial failure** | Multi-tier fallback in `DeepgramIntelligenceClient`: if summarization/intents request fails, client falls back to pure transcription + diarization. | User still receives accurate transcripts and audio even during AI provider degradation. |
| **App backgrounded / Screen locked** | `AudioRecordingService` runs as a foreground service with `FOREGROUND_SERVICE_MICROPHONE` type and persistent notification. | Recording is never killed by Android OS battery optimization. |

---

## 7. Component Responsibility Matrix

| Component | Layer | Description |
| :--- | :--- | :--- |
| `MainActivity` | Presentation | Configures edge-to-edge layout, Navigation 3 `ListDetailSceneStrategy`, and backstack transitions. |
| `MeetingViewModel` | Presentation | Handles live recording state, duration timer, audio waveform amplitude levels, and analysis calls. |
| `MeetingHistoryViewModel` | Presentation | Exposes saved meetings flow from Room, manages search query filtering, and handles deletions. |
| `MeetingScreen` | Presentation | Active recording screen with pulsing REC badge, canvas waveform visualizer, and recording controls. |
| `MeetingDetailPane` | Presentation | Consolidated insights view displaying AI Summary, Key Topics, Action Items, Speaker Turns, and `AudioPlayerBar`. |
| `MeetingRepository` | Data | Single source of truth coordinating voice engine, Room DB, and audio file conversions. |
| `AudioRecorder` | Data | High-performance 16kHz 16-bit PCM microphone capture on `Dispatchers.IO`. |
| `AudioRecordingService` | Data | Foreground service (`FOREGROUND_SERVICE_MICROPHONE`) keeping microphone active when screen turns off. |
| `DeepgramLiveStreamer` | Data | WebSocket client with ring-buffer chunk caching and exponential backoff auto-reconnection. |
| `DeepgramIntelligenceClient` | Data | REST client for batch intelligence with automatic fallback to pure diarization. |
| `MeetingDao` & `AppDatabase` | Data | SQLite database handling atomic multi-table inserts (`@Transaction`) and type converters. |
| `MeetingAnalysisWorker` | Data | WorkManager worker for background offline analysis sync. |
