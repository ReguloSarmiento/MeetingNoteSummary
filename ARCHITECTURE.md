##  System Architecture Overview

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

## Component Interaction Diagram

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

## Data Flow 

### A. Live Streaming Recording Pipeline
1. **User Action**: Tap **Start Recording** in `MeetingScreen`.
2. **Audio Engine**: `MeetingViewModel` starts `AudioRecordingService` (`FOREGROUND_SERVICE_MICROPHONE`) and launches `AudioRecorder` capturing 16kHz 16-bit PCM audio on `Dispatchers.IO`.
3. **Real-time WebSocket Streaming**: PCM byte chunks are pushed via `SharedFlow` to `DeepgramLiveStreamer`, which streams audio to Deepgram Nova-3 API over WebSockets.
4. **Resilient Chunk Buffer**: If network drops briefly, audio chunks are cached in a 60-element ring-buffer (~3–5s). The client auto-reconnects using exponential backoff and flushes buffered chunks upon reconnection.
5. **UI Rendering**: Live hypothesis transcript snippets are emitted to `MeetingViewModel` and rendered in real-time.

### B. Post Meeting Analysis & Offline Sync 
1. **User Action**: Tap **Stop Recording**. `AudioRecorder` closes PCM output.
2. **Local Persistence**: `MeetingRepository` converts raw PCM to `.wav` via `WavConverter` and saves the meeting record in Room as `PENDING_ANALYSIS`.
3. **Online Analysis Execution**: `DeepgramIntelligenceClient` executes batch REST analysis requesting summarization v2, key topics, action items, and diarized speaker turns. Upon success, Room updates entity status to `COMPLETED`.
4. **Offline Background Sync**: If the network is unavailable when recording completes, `MeetingAnalysisWorker` is enqueued with `NetworkType.CONNECTED` constraint. WorkManager automatically completes analysis when the device comes back online.

## Fallback & Error Recovery

| Failure Scenario | Mitigation Strategy | Result |
| :--- | :--- | :--- |
| **Brief Wi-Fi / Cell drop during live recording** | 60-chunk ring buffer caches up to ~5s of PCM audio; WebSocket auto-reconnects with exponential backoff. | Zero lost audio tokens; seamless streaming recovery. |
| **No Internet when stopping meeting** | Audio is already saved locally as `.wav`; record saved in Room as `PENDING_ANALYSIS`; WorkManager `MeetingAnalysisWorker` is enqueued with `NetworkType.CONNECTED`. | Meeting is safe; analysis automatically runs in background once online. |
| **AI Intelligence API endpoint partial failure** | Multi-tier fallback in `DeepgramIntelligenceClient`: if summarization/intents request fails, client falls back to pure transcription + diarization. | User still receives accurate transcripts and audio even during AI provider degradation. |
| **App backgrounded / Screen locked** | `AudioRecordingService` runs as a foreground service with `FOREGROUND_SERVICE_MICROPHONE` type and persistent notification. | Recording is never killed by Android OS battery optimization. |

---

