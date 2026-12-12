<p align="center">
  <img src="images/readme-banner.png" alt="Events: Stop refreshing. Start camping.">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Firebase-DD2C00?logo=firebase&logoColor=white" alt="Firebase">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/tests-1%2C000%2B-2ea44f" alt="1,000+ tests">
</p>

# Events 🏕️

You know the drill. Bookings open at 7:00 a.m., you hit refresh at 7:00:01, and every site is gone.
**Events fixes that with a lottery.** Everyone who's interested gets the same shot, and the app
draws the winners fairly. Being fastest doesn't matter.

*Built by Team Carbon for CMPUT 301 at the University of Alberta, Fall 2026.*

## How it works

| 🏕️ | 🙋 | 🎲 | 🌲 |
|:---:|:---:|:---:|:---:|
| **Owners open a lottery** for a block of dates | **Campers join** the waiting list, any time before it closes | **The app draws winners** at random when registration ends | **Winners pick their nights** and book, or pass the spot on |

Didn't win? Stay on the list. When a winner declines or cancels, their spot is drawn again among
everyone still waiting, and the new winner gets a notification.

<p align="center">
  <img src="images/readme-screens.png" width="900" alt="Explore, lottery details, choosing a campsite after winning, messaging the host, and the owner's lotteries">
</p>

## Why it's more than a booking app

- 🛡️ **Cheat-proof draws.** The fairness lives in Firestore's security rules, not just the app.
  A draw only runs once registration has closed by the *server's* clock, and nobody (owners
  included) can mark themselves or a friend as a winner.
- 💬 **Real-time chat with your host.** Photos, emoji reactions, unread badges and announcements,
  so "is firewood available?" gets answered before you arrive.
- 🤝 **Shared lotteries.** One lottery can cover several campsites, even ones run by different owners.
- 🔔 **You hear about it first.** Wins, open spots, new lotteries and messages arrive as phone
  notifications, even while the app is closed.
- ✈️ **Runs with no backend at all.** Every data layer has a Firestore and an in-memory version,
  so you can demo it offline and most tests run without a network.
- ✅ **Over 1,000 automated tests**, plus security-rule tests against the Firebase emulators, all in CI.

## Three apps in one

| 🎒 Campers | 🏡 Campsite owners | 🛡️ Admins |
|---|---|---|
| Search by place, dates, guests or vibe, or scan a campsite's QR code | List campsites with photos, prices, rules and a map pin | Browse and remove campsites and profiles |
| Join lotteries and follow campsites for new ones | Run lotteries and share them with other owners | Remove photos and policy-breaking reviews |
| Pick your nights, cancel, and download confirmations | Track waiting lists, booked dates and reservations | Warn or block users |
| Rate your stay and chat with your host | Message guests and send notices | Review notification and message logs |

## Architecture

Model–View–Controller with Compose: screens are the views, ViewModels the controllers, and the
model is plain Kotlin.

```text
app/src/main/java/com/carbon/events/
├─ ui/        Compose screens and ViewModels for each role
├─ domain/    Business rules: lottery draws, bookings, search, validation
├─ data/      Models, repositories (Firestore and in-memory), sign-in, background sync
└─ location/  Device location and OpenStreetMap maps
```

Class diagrams are in [`images/uml`](images/uml). The data layout and security rules are
explained in [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

## Tech stack

| Area | Tools |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, Coroutines and Flow |
| Backend | Firebase Firestore and Authentication |
| Background | WorkManager |
| Maps and QR | osmdroid (OpenStreetMap), CameraX, ML Kit, ZXing |
| Testing | JUnit, Robolectric, Compose UI tests, Espresso, Firebase Emulator Suite |
| Tooling | GitHub Actions, Dokka, Figma |

## Getting started

1. Open the project in Android Studio with JDK 21 and Android SDK Platform 37.
2. Run it on Android 8.0 (API 26) or newer.
3. Without Firebase it runs in **offline demo mode** (empty, nothing saved). To connect your own
   project, follow [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

```bash
./gradlew :app:assembleDebug              # build
./gradlew :app:testDebugUnitTest          # unit tests
./gradlew :app:connectedDebugAndroidTest  # UI tests (device or emulator)
./gradlew :app:dokkaGenerateHtml          # API docs → app/build/dokka/html
```

## Documentation

| Document | What's inside |
|---|---|
| 🧭 [Architecture](docs/ARCHITECTURE.md) | How the app is built, and the key decisions behind it |
| 🔥 [Firebase setup and data](docs/FIREBASE_SETUP.md) | Connecting a project, publishing rules and indexes, every collection and field |
| 🧪 [Testing](docs/TESTING.md) | The three test layers and how to run them |
| 🚀 [Releasing](docs/RELEASE.md) | Versioning, building, installing and tagging a release |
| 🤝 [Contributing](CONTRIBUTING.md) | Branches, commits, reviews and code style |
| 📝 [Changelog](CHANGELOG.md) | What changed in each version |
| 🔒 [Security](SECURITY.md) and [Privacy](PRIVACY.md) | Reporting issues, how data is protected, and what the app stores |
| 💛 [Code of Conduct](CODE_OF_CONDUCT.md) | How we work together |
| 📚 API reference | `./gradlew :app:dokkaGenerateHtml` |

## Team

[Aditya Nair](https://github.com/nair-adi) ·
[Ansh Rajput](https://github.com/rajputansh09) ·
[Rayner Dcunha](https://github.com/raynerdcunha) ·
[Suvir Duggal](https://github.com/SiliconBeast) ·
[Tausif Hasnine Choudhury](https://github.com/TausifHasnineChoudhury) ·
[Vaibhav Baswala](https://github.com/RedCyrus14)

<details>
<summary>CCIDs</summary>

| Name | CCID |
|---|---|
| Aditya Nair | anair5 |
| Ansh Rajput | arajput3 |
| Rayner Dcunha | rdcunha |
| Suvir Duggal | suvir1 |
| Tausif Hasnine Choudhury | tausifha |
| Vaibhav Baswala | baswala |

</details>

## Project documents

The [wiki](https://github.com/CMPUT301F26carbon/carbon-events/wiki) has the full project record:
[Problem Description](https://ualberta-cmput301.github.io/projects/project_problem_descr.html) ·
[Product Backlog](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Product-Backlog) ·
[Sprint Planning](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Sprint-Planning-and-Reviews) ·
[MVC Design](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-MVC-Design) ·
[CRC Cards](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-CRC-Cards) ·
[UML](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UML-Class-Diagram) ·
[UI Mockups](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UI-Mockups) ·
[Storyboard](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Storyboard) ·
[Wow Factor](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Wow-Factor) ·
[TA Feedback](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-TA-Feedback-Addressed)

## License

Copyright (C) 2026 Team Carbon (Aditya Nair, Ansh Rajput, Rayner Dcunha, Suvir Duggal, Tausif Hasnine Choudhury, Vaibhav Baswala).

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY. See the [LICENSE](LICENSE) file for the full text.

<details>
<summary>Credits</summary>

We use these open-source and third-party libraries. Each is used under its own license.

| Library | Used for | License |
|---|---|---|
| [Jetpack Compose, Material 3, Navigation, Lifecycle](https://developer.android.com/jetpack) | UI, navigation and ViewModels | Apache 2.0 |
| [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) | Background lottery draws and alerts | Apache 2.0 |
| [CameraX](https://developer.android.com/media/camera/camerax) | Camera preview for QR scanning | Apache 2.0 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Asynchronous work | Apache 2.0 |
| [Firebase Firestore and Authentication](https://firebase.google.com/) | Database and sign-in | Apache 2.0 (Firestore SDK), Android SDK License (Auth SDK), [Firebase service terms](https://firebase.google.com/terms/) |
| [ML Kit Barcode Scanning](https://developers.google.com/ml-kit/vision/barcode-scanning) | Reading QR codes | ML Kit Terms of Service |
| [ZXing](https://github.com/zxing/zxing) | Generating promo QR codes | Apache 2.0 |
| [osmdroid](https://github.com/osmdroid/osmdroid) | Campsite maps | Apache 2.0 |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Map tiles and data | © OpenStreetMap contributors, ODbL |
| [JUnit 4](https://junit.org/junit4/), [AndroidX Test and Espresso](https://developer.android.com/training/testing) | Unit and UI tests | EPL 1.0 / Apache 2.0 |
| [Robolectric](https://robolectric.org/) | Running Android tests on the JVM | MIT |
| [Roborazzi](https://github.com/takahirom/roborazzi) | Screenshot tests | Apache 2.0 |
| [Dokka](https://github.com/Kotlin/dokka) | Generating the KDoc documentation site | Apache 2.0 |
| [Fraunces](docs/FONT_LICENSE_OFL.txt), [Plus Jakarta Sans](https://github.com/google/fonts/blob/main/ofl/plusjakartasans/OFL.txt) | App typography | SIL Open Font License 1.1 |

</details>

<details>
<summary>References and AI use</summary>

> Anthropic (2026), Claude (Claude Opus 5.5), "Verification of button placement, colour scheme, Storyboard design and arrangement using the Figma -Claude connector, implementation of user stories and wow-factor requirements for the Campsite app", October 19, 2026.

We used Claude (Claude Opus 5.5) from Anthropic as a verification and review tool during the development of the Campsite app. We used the Figma - Claude connector to review and verify the Storyboard design and layout/arrangement in Figma. Claude was also used to verify button placement and colour scheme.

The Part 4 CRC cards and Product Backlog were completed manually without the use of an LLM. Claude was used to check the Part 4 user-story and Wow Factor coverage.

| AI assistance (model) | Date accessed | Prompt given (summary) | Used for |
|---|---|---|---|
| Codex, OpenAI | November 2026 | "Help organize the code, write KDoc and debug build and startup issues." | Code organization, KDoc and debugging |
| Claude (Claude Opus 5.5), Anthropic | November 6, 2026 | "Add the purpose and any outstanding issues to the header comment of every source file." | Source file header comments |
| Claude (Claude Opus 5.5), Anthropic, with the Figma connector | November 5–6, 2026 | "Take our Figma screens and download the pictures so we can push them onto GitHub." | Exporting the UI mockup and storyboard images in `images/part3` |
| Codex, OpenAI | November 29, 2026 | "Help update the README for Part 4 and verify setup, dependencies and project references" | Source review, documentation checks and drafting of the Part 4 README |
| Codex, OpenAI | November 30, 2026 | "Assist me with the storyboard sequences based on the UI screens present on figma currently" | Exporting Storyboard |
| Claude (Claude Opus 5.5), Anthropic | December 4, 2026 | "Revamp the README so it presents the project properly, and write a complete Firebase setup and data guide." | Drafting this README and `docs/FIREBASE_SETUP.md` |

Team Carbon is responsible for reviewing and validating AI-assisted work and for everything submitted.

</details>

