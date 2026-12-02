# SCENAR

**Winner — Best Use of AI, AppFusion Hackathon (November 2026)**

AI-assisted emergency incident reporting for victims, witnesses, and first responders.

[![Android CI](https://github.com/Ibrahim2709-raaz/scenar/actions/workflows/main.yml/badge.svg)](https://github.com/Ibrahim2709-raaz/scenar/actions/workflows/main.yml)
[![Release](https://img.shields.io/github/v/release/Ibrahim2709-raaz/scenar?display_name=tag)](https://github.com/Ibrahim2709-raaz/scenar/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)](#getting-started)

> [!IMPORTANT]
> SCENAR is a hackathon prototype. It does not contact emergency services, diagnose medical conditions, or provide treatment advice. Dispatch, contact notifications, and facilities are simulated unless explicitly stated otherwise.

## Why SCENAR

During an emergency, frightened or injured people may provide incomplete, disorganized information. SCENAR turns a spoken or typed description into a structured incident report, asks focused follow-up questions, and requires the reporter to review and correct every field before a simulated responder handoff.

The project won **Best Use of AI** at the **AppFusion Hackathon** for combining controlled AI extraction with human verification, explicit uncertainty, privacy-aware sharing, and an offline-safe fallback.

## Product flow

```text
Speak or type an incident
        ↓
Structured extraction + validation
        ↓
Human review and correction
        ↓
Consent-aware simulated responder handoff
```

### Core capabilities

- Guided voice or text emergency intake
- Structured extraction of incident type, victims, injuries, hazards, location clues, and missing information
- Human-in-the-loop review before submission
- Deterministic offline fallback when the AI endpoint or network is unavailable
- Consent-aware medical profile and emergency-contact handling
- Simulated responder queue, priority display, incident status timeline, and field notes
- Schematic map and fictional nearby-facility experiment
- Experimental privacy-safe Bluetooth Low Energy rescue beacon

## Architecture

SCENAR is a native Android application built with Java, XML layouts, Material 3, and a single-activity fragment flow.

- `IncidentReport` is the shared contract across victim, AI, and responder features.
- `IncidentAiService` isolates the UI from the configured AI provider.
- `RealIncidentAiService` performs parsing, validation, and fallback orchestration.
- `DeterministicIncidentService` keeps the primary demo flow usable without a network or API key.
- `IncidentRepository` holds the current prototype report in memory.
- The Android client calls a backend boundary; provider credentials are never stored in the app.

## Safety and privacy boundaries

- Unknown information stays unknown; the system does not invent missing values.
- The reporter reviews and can correct all extracted fields.
- Medical information is shown to the responder view only with explicit consent.
- AI failure, retry, and fallback states are visible to the user.
- Authority dispatch and contact notifications remain clearly labelled simulations.
- Bluetooth rescue mode remains experimental until validated on physical devices.
- The release APK defaults to the deterministic local service unless a deployment supplies an approved HTTPS backend.

## Getting started

### Requirements

- Android Studio with Android SDK 37
- JDK 17 or newer
- Android device or emulator running API 26 or newer

### Run locally

1. Clone the repository.
2. Open the repository root in Android Studio.
3. Allow Gradle to sync.
4. Run the `app` configuration on an emulator or device.

The complete prototype flow works without an API key:

```text
Home → Report emergency → Review and correct → Responder incident view
```

Debug builds can use a local backend at `http://10.0.2.2:3000/api/incident`. The backend must return a validated `IncidentReport` JSON object directly. Release builds do not embed an endpoint or provider secret.

## Verification

Run the unit tests and assemble the debug APK:

```powershell
.\gradlew.bat --no-daemon testDebugUnitTest assembleDebug
```

GitHub Actions runs the same verification for pushes and pull requests. Successful main-branch runs publish a downloadable debug APK artifact.

## Team and contributions

### Ibrahim Salman — Technical lead, AI, and integration

- Defined the architecture, shared incident contracts, milestone plan, and integration workflow.
- Built and integrated the incident-structuring pipeline, JSON parsing, validation, secure backend boundary, and deterministic offline fallback.
- Added transparent AI loading, retry, failure, and fallback states.
- Led the product-wide UI redesign and built the branded home, splash experience, encrypted emergency-profile storage, and BLE rescue-beacon prototype.
- Coordinated cross-feature integration, pull-request reviews, regression testing, and release preparation.

### Fahad Shaikh — Victim reporting experience

- Built the guided victim-reporting flow, location capture, editable review, validation, and export.
- Added consent-aware handoff, routing, and user-controlled location and medical-information sharing.
- Added unit and instrumentation coverage for the victim journey and profile integration.

### Ubaidullah Wajid — Responder experience

- Built the responder dashboard, incident queue and details, priority presentation, and simulated lifecycle controls.
- Added responder mapping, facility selection, routing information, and missing-location handling.
- Added responder-focused tests, demo guidance, and presentation support.

AI development assistants, including Codex and Claude, supported code generation, review, debugging, and documentation. The human team selected the product direction, owned implementation decisions, reviewed generated work, and tested the application.

## Project documentation

- [Contribution workflow](CONTRIBUTING.md)
- [Demo recording and screenshot guide](docs/DEMO_RECORDING_GUIDE.md)
- [Presentation draft](docs/PRESENTATION_DRAFT.md)
- [Timing rehearsals](docs/TIMING_REHEARSALS.md)

## Roadmap

- Add verified product screenshots and a concise demonstration video
- Validate the BLE prototype on multiple physical Android devices
- Replace the in-memory repository with durable, encrypted storage
- Add an authenticated backend deployment and end-to-end contract tests
- Research integration requirements for NENA i3 / NG911 systems

## License

Licensed under the [MIT License](LICENSE). This license applies to the source code only and does not imply certification or approval for production emergency-service use.
