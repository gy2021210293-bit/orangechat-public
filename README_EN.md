<div align="center">

<img src="docs/icon.png" alt="OrangeChat" width="112" />

# 橘瓣 OrangeChat

**An extended Android AI assistant built on OrangeChat**

Bringing local memory, proactive interaction, daily tracking, plugins, and shared activities into chat.

[简体中文](README.md) · English

</div>

---

## Overview

This repository continues development on top of [OrangeChat](https://github.com/sue1231513/orangechat), which itself builds on the Android AI client foundation of [RikkaHub](https://github.com/rikkahub/rikkahub). This fork preserves multi-model chat and existing life utilities while expanding into local memory, image memory, companion context, health & diet tracking, AI radio, shared activities, a QuickJS plugin runtime, and automated workflows.

## Changes Relative to Upstream OrangeChat

### 1. Desire State & Proactive Interaction

- Extends proactive messaging with an independent desire state, scheduling policies, background wake-ups, and activity logs.
- Supports managing an assistant's autonomous items and follow-up thoughts directly in chat, keeping item management separate from wake scheduling.
- Provides settings and permission controls for proactive messages, background tools, and plugin capabilities.

### 2. Local Memory V1 & Image Memory

- Adds local memory cards, semantic recall, timeline and relation views, experience records, and daily consolidation, with source inspection and user review of consolidation proposals.
- **Image Memory**: Indexes chat and related images by content with batch recognition and semantic recall, plus an Image Memory Manager to inspect recognition status and manage entries.
- Coexists independently alongside existing conversation memory and external memory configurations.

### 3. Companion Context & Stack-chan Integration

- **Dynamic Environment & Companion Context**: Configurable injection of foreground app & dwell duration, screen/lock state, audio output & media playback, band health data, network status, location, notifications, and upcoming system calendar events.
- **Calendar Rhythm & Reply Rules**: Assigns reply-rhythm profiles and keyword rules to system calendar events, injected as schedule context at the tail of the prompt, with a live preview & diagnostics dialog in settings.
- **Stack-chan (CoreS3) Integration**: Supports configuring LAN IP and device token, syncing assistant expressions, and pulling desktop activity observations when enabled per assistant.

### 4. Health Data, Cycle Tracking & Diet Log

- **Health Data**: Adds a cycle overview entry alongside Gadgetbridge heart rate, steps, SpO2, stress, and sleep charts.
- **Cycle Tracking**: Logs period start/end dates as well as daily flow, pain, physical symptoms, discharge, mood, sexual activity, and notes; supports automatic (from history) or manual prediction of next period and ovulation windows, pre-period reminders, optional context summary injection, and `get_period_data` / `record_period_data` AI tools.
- **Diet Log**: Logs daily meals with calories, protein, carbs, fat, and fiber; computes daily BMR/TDEE nutrition targets from user metrics and band activity calories; supports background AI meal recognition (`DietAiRecordWorker`) from photos or today's chat images, 5-star restaurant/meal taste ratings, and `record_diet` / `get_diet_records` / `delete_diet_record` / `query_food_ratings` AI tools.

### 5. AI Radio & Pocket Melody (Studio)

- Assistants can pick topics, draft scripts, and submit shows via `generate_radio_audio`, synthesized and recorded in the background by `RadioRecordingWorker` with progress/playback cards in chat.
- `query_radio_history` queries past episodes and listener reviews across programs to avoid repetition; `search_radio_music` searches NetEase Cloud Music tracks for background music.
- Scripts support inline image references parsed by `RadioScriptImageParser`.
- **Pocket Melody**: Assistants compose ABC notation scores saved to a local library with sheet-music preview, background playback, and WAV export; built-in `pocket-melody` and `sleep-audio` plugins include sampled instruments documented in `SOUND_SOURCES.md` and `licenses/`.
- Adds Fish Audio as a TTS provider.
- Both Radio and Pocket Melody pages are built natively in Jetpack Compose and accessible from the Studio page or chat drawer (with an embedded WebView inside Pocket Melody solely for `abcjs` sheet rendering and offline audio synthesis).

### 6. Listen Together, Browse Xiaohongshu Together & Share Parsing

- **NetEase Cloud Music Listen Together & Daily Discovery**: Manage playback sessions, playlists, and daily discoveries in-app, and expose current playback state to chat.
- **Browse Xiaohongshu Together & Universal Share Link Parsing**: Browse Xiaohongshu alongside the AI in-app, and parse external shared links (web pages, Xiaohongshu notes, etc.) to extract text and images for the assistant.
- Shared images are passed according to the active model's multimodal capability; text-only models still receive extracted text.

### 7. AI Image Sending & Frosted Glass UI

- **AI Image Sending**: Assistants can call `send_image` to share existing images from Xiaohongshu browsing or the local image memory library in chat.
- **Frosted Glass & Visual Polish**: Adopts Haze-based live backdrop blur and frosted surfaces across chat cards, collapsible top bars, wallpaper blur backdrops, and page scaffolds; includes in-app image cropping, a local sticker catalog, and drag-and-drop ordering in the chat drawer app grid.

### 8. Daily Check-in, Desk Calendar & AISay

- **Daily Check-in**: Tracks habits, to-dos, daily footprints, and streaks, with a read-only `get_daily_checkin` tool for the assistant.
- **Desk Calendar**: Day-by-day view for events, notes, and AI-generated daily diaries (`DeskCalendarDiaryGenerator`). Inspired by an earlier journal page, implemented independently.
- **AISay & Screen Jump**: Adds an AISay forum polling wake-up settings page with system notifications, plus `[JUMP]` tag support to return to chat.

### 9. Insight Pool

- Periodically collects and curates search results based on user keywords and feedback into fact-backed insights, surfaced in chat as a subtle item opening the Insight Pool page.
- Tracks sources, batches, and timestamps with deduplication, rotating exploration directions, expiration cleanup, and a dedicated curation model.
- Background behavior and real-model curation quality remain subject to on-device verification.

### 10. Plugin Runtime & Host Collaboration

- Improves the QuickJS plugin sandbox, tool registration, settings schemas, permission declarations, and lifecycle management.
- Expands declarative native UI and WebView pages, supporting host actions such as scheduled tasks, notifications, and AI wake-ups.
- Tightens integration with the active chat session and model-capable image attachments.

### 11. Automated Workflows & Workspace Enhancements

- **Workflows**: Configurable triggers, background execution, and wake flows driven by schedules or device events, with deduplication, run history, and recovery handling.
- **Workspace**: Multi-tab terminal sessions, background commands, storage mounts, HTML preview, text editor, and background task management, plus workspace agent cards and ignore-aware file completion in chat.

### 12. Model Compatibility & Core Improvements

- Ongoing fixes for OpenAI, Google, and Anthropic streaming responses, multimodal payloads, thought signatures, and tool calling.
- Improves MCP OAuth token refresh and connection recovery.
- Adds per-request token usage recording, local backup with transactional restore (`LocalBackup` / `LocalRestoreTransaction`), and Room migrations up to v64 with exported schemas.

### 13. Prompt Prefix Cache Optimization

To take full advantage of **Prefix Caching** across major LLM providers (Anthropic Claude, DeepSeek, OpenAI, Google Gemini, etc.), prompt assembly follows the rule **"keep static content in front, move dynamic content to the tail"**:

#### 1. Pure Stable Prefix (System Prompt)
- `SystemPromptBuilder` consolidates persona, code block rules, tool declarations, static plugin prompts, and fixed interaction policies (skip reply, `[JUMP]`, bubble splitting, monologue, etc.).
- Normal chat, proactive messages, and workflow wakes share the exact same byte-identical System Prompt prefix across turns and scenarios.

#### 2. Tail Injection for Dynamic Memory & Context
Instead of mutating the System Prompt every turn, all volatile context is placed **after conversation history and right before the current user message**:
- **Local Memory V1 Recall**: Dynamically retrieved memory cards and stable self-profile for the current turn.
- **Dynamic Environment & Companion Context**: Device state, foreground app, media playback, calendar schedule, and desktop observation.
- **Time Reminders & Dynamic Plugin Context**: Elapsed-time markers and live plugin data.

#### 3. Prompt Layout

```text
┌────────────────────────────────────────────────────────┐
│ 1. [System] Pure & Stable Prefix (System Prompt)       │  <- 100% cacheable across turns & wakes
│    - Persona, Code Rules & Tool Definitions            │
│    - Static Plugin Prompts & Interaction Policies      │
│    - Fixed Local Memory V1 Rules                       │
├────────────────────────────────────────────────────────┤
│ 2. [History] Append-Only Conversation History          │  <- Incremental prefix cache hits
│    - [User 1] -> [Assistant 1] -> ...                  │
├────────────────────────────────────────────────────────┤
│ 3. [Tail] Per-Turn Dynamic Injection (Before Current)  │  <- Only affects trailing tokens
│    ★ Local Memory V1 Recall                            │
│    - Dynamic Environment / Calendar & Desktop Obs.     │
│    - Dynamic Plugin Context / Mind & Wake Progress     │
│    - Time Reminder Markers                             │
├────────────────────────────────────────────────────────┤
│ 4. [Current User] Current User Turn                    │
└────────────────────────────────────────────────────────┘
```

#### 4. Notes
- **Do not enable the legacy built-in vector memory**: Legacy vector retrieval injects chunks directly into the System Prompt on every turn, invalidating prefix caches. Use Local Memory V1 instead.
- **Avoid dynamic time/date placeholders in personas or templates** (e.g. `{{cur_time}}`), which rewrite historical messages on every send and break prefix continuity.

## Open-Source & Upstream Attribution

Some features adapt or reference other open-source projects. The tables below distinguish actual code ports from design references.

| Project | Role in OrangeChat | Usage & License |
|---------|--------------------|-----------------|
| [LMC-5](https://github.com/wuxuyun0606-collab/lmc-5) | Local Memory V1 XYZEM architecture & experience memory | Partial algorithms and data contracts ported to Kotlin / Room; AGPL-3.0-or-later. See [port registry](docs/third-party/lmc-5-e-axis-port.md). |
| [AstrBot Desire System](https://github.com/Yussica1026/AstrBot-Desire-System-) | Assistant desire state, evolution, and proactive send policy | Adapted for Android, Room, and multi-assistant support; upstream MIT. See [source mapping](docs/third-party/astrbot-desire-system.md). |
| [ncm-listen-together](https://github.com/wuxiandudang-hash/ncm-listen-together) | NetEase Cloud Music Listen Together room/state protocol | Protocol reference only; player, session, and Android media service implemented natively. Upstream MIT. |
| Salamander Grand Piano & PipaSet Samples | Built-in piano, pipa, and instrument samples in `pocket-melody` | CC-BY 3.0 / CC-BY 4.0; full attribution and license texts in `SOUND_SOURCES.md` and `licenses/`. |

### Other Sources & Design References

| Project / Author | Role | Usage & License |
|------------------|------|-----------------|
| [TangfanOVO/tongye](https://github.com/TangfanOVO/tongye) | Creative inspiration for Desk Calendar (earlier journal integration) | Inspiration only; current Desk Calendar is independently implemented and legacy journal code/assets have been removed from the public repo. |
| [abcjs](https://github.com/paulrosen/abcjs) | Sheet music rendering & playback in `pocket-melody` | Bundled minified script; MIT license. |
| [xinchao-nian](https://github.com/tianyupaipai-cmd/xinchao-nian) | Ideas on follow-up thoughts, state transitions, cooldowns, and source decay | Design research only; no code imported directly. |
| Liudeng (Stack-chan companion status page) | Ideas on delivered-state tracking and context deduplication | Inspiration only; no public repository link or imported code. |
| [iurteaga/menstrual_cycle_analysis](https://github.com/iurteaga/menstrual_cycle_analysis) | Research reference for hierarchical generative cycle prediction | Research reference only. |
| [Immich](https://github.com/immich-app/immich), [Memos](https://github.com/usememos/memos), [Ente](https://github.com/ente-io/ente) | Design principles for image memory retrieval and attachment linking | Design reference only; no code imported. |
| Later [RikkaHub](https://github.com/rikkahub/rikkahub) releases | Selective ports: in-app image cropper (3.1.1), OpenAI streaming tool-call merging (2.4.8), workspace & PRoot updates (2.4.3–3.3.0), Gemini thought signature compatibility | Selectively adapted to OrangeChat's database and session model; upstream AGPL-3.0. |

Each component retains its respective upstream attribution and license terms. Please consult the corresponding upstream licenses, port registries, and source headers before redistribution.

## Inherited OrangeChat Capabilities

- OpenAI, Google, Anthropic, and custom compatible provider configurations
- MCP, web search, message branching, assistant profiles, and rich-text rendering
- Multimodal attachments and PDF, DOCX, PPTX document parsing
- Location & nearby search, basic Gadgetbridge health integration, and app usage tools
- Cloud/local sync and plugin ecosystem

## Tech Stack

- **Android / Kotlin**: Core application & business logic
- **Jetpack Compose / Material 3 / Haze**: Native UI & frosted glass effects
- **Room / DataStore**: Local database & preferences
- **QuickJS**: JavaScript plugin runtime
- **Ktor**: Embedded web server
- **Media3**: Audio playback
- **Gradle Multi-Module**: `ai`, `search`, `document`, `speech`, `workspace`, etc.

## Project Structure

```text
app/          Android app, chat, memory, health, diet, workflows, Studio, and plugin host
ai/           LLM providers & message protocols
search/       Search providers
document/     Document parsing
speech/       TTS / ASR providers (including Fish Audio)
workspace/    Workspace runtime, terminal & background commands
highlight/    Code syntax highlighting
material3/    Material 3 components
common/       Shared utilities
web/          Embedded web server
web-ui/       Web frontend
docs/         Third-party port registries
```

> Note: The public repository contains only the minimal source required to build the OrangeChat APK, excluding tests, internal design docs, personal tools, and features limited to the private repository.

## Build

### Requirements

- Android Studio
- JDK 17
- Android SDK (`compileSdk 37`, `minSdk 26`)

### Commands

```bash
git clone --recurse-submodules https://github.com/gy2021210293-bit/orangechat-public
./gradlew :app:assembleDebug
```

## Repositories & Credits

- Public repository: [gy2021210293-bit/orangechat-public](https://github.com/gy2021210293-bit/orangechat-public)
- Upstream OrangeChat: [sue1231513/orangechat](https://github.com/sue1231513/orangechat)
- RikkaHub: [rikkahub/rikkahub](https://github.com/rikkahub/rikkahub)

## License

This project derives from [OrangeChat](https://github.com/sue1231513/orangechat), which derives from [RikkaHub](https://github.com/rikkahub/rikkahub). RikkaHub is licensed under AGPL-3.0; this repository preserves OrangeChat's segmented dual-license notice, and the two are not identical licenses:

- **Non-commercial / personal / educational / research**, or organizations with **no more than 10 total users**: the existing license text specifies [GNU AGPL v3](https://www.gnu.org/licenses/agpl-3.0.html) and its obligations.
- Commercial use, organizations exceeding 10 users, or waiving AGPL v3 obligations: the existing license text requires a separate commercial license; maintainers of this fork cannot grant commercial licenses on behalf of upstream authors.

See [LICENSE](LICENSE) for details.
