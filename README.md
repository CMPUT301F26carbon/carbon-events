# carbon-events

Welcome to **carbon-events**, a campsite reservation Android app by Team Carbon (CMPUT 301, Fall 2026).

Popular campsites fill up fast and are spread across different websites. carbon-events uses a **lottery** instead of first-come, first-served: owners list a campsite for a block of time, anyone can join the waiting list, and the app randomly draws winners when registration closes. You don't have to be first, just interested.

## Table of Contents
* [Team Members](#team-members)
* [Overview](#overview)
* [Features](#features)
* [Project Status](#project-status)
* [Tech Stack](#tech-stack)
* [Getting Started](#getting-started)
* [Wiki Page](#wiki-page)
* [License](#license)
* [Credits](#credits)
* [References and Resources](#references-and-resources)
* [AI Use](#ai-use)

## Team Members

| CCID | Github Username | Name |
| ------------- | ------------- | ------------- |
| anair5 | [nair-adi](https://github.com/nair-adi) | Aditya Nair |
| arajput3 | [rajputansh09](https://github.com/rajputansh09) | Ansh Rajput |
| rdcunha | [raynerdcunha](https://github.com/raynerdcunha) | Rayner Dcunha |
| suvir1 | [SiliconBeast](https://github.com/SiliconBeast) | Suvir Duggal |
| tausifha | [TausifHasnineChoudhury](https://github.com/TausifHasnineChoudhury) | Tausif Hasnine Choudhury |
| baswala | [RedCyrus14](https://github.com/RedCyrus14) | Vaibhav Baswala |

## Overview

The app has three roles:

* **Entrant:** searches and filters campsites, joins lottery waiting lists, reserves a spot after winning, and manages their reservations. Entrants can also review campsites and message their hosts.
* **Campsite Owner:** lists campsites, runs lotteries, manages reservations, and messages guests. Owners can also invite other owners to join a shared lottery.
* **Administrator:** moderates campsites, profiles, campsite and profile photos, ratings and reviews, and reviews notification and message logs. An admin can also act as an entrant or owner.

## Features

* Search and filter campsites by location, dates and number of guests. View listing details, including amenities, prices, ratings and availability
* Join and leave a lottery's waiting list
* Notifications when you win or lose a lottery, with scheduled Android alerts when enabled
* Promo QR codes: owners get one per campsite, and entrants scan it to open the campsite
* Choose a campsite and available dates after winning, or decline the spot. View active and past stays, cancel a booking, and download reservation or cancellation confirmations as CSV. Cancellation confirmations also appear in Notifications
* Set up a profile on a trusted phone, update or delete it, and add, replace or remove a profile photo. Read the app policies and manage notification preferences
* Rate a campsite and post a written review after booking a stay
* Owners register, view, update and list their campsites. They manage availability, prices, and listing details, including optional photos and rules that entrants acknowledge before confirming a booking
* Owners set registration and booking periods, the number of winners and an optional waitlist cap. They can edit a lottery, include multiple campsites or invite other owners to join a shared lottery. Draws run automatically when due on a signed-in owner's device
* Owners see booked dates, active and past reservations, and the waitlist. They can also view cancelled reservations and reject reservations
* Owners notify waitlisted entrants and review their sent announcements. Eligible entrants and owners can message each other about a reservation
* Admins browse and remove campsites and profiles, including owners who violate app policy. They can remove campsite and profile photos, moderate ratings and written reviews, and review notification logs and read-only message histories
* **Wow factor:** originally approved by our TA for Part 3, our messaging tool builds on required reservation messaging and admin logs. Eligible owners and entrants chat in real time with emoji reactions, emoji and picture messages, and in-app new-message banners. It also includes an inbox with unread counts, owner announcements, notice-only conversations for entrants who cannot yet reply, and scheduled Android message alerts. See [Part 4: Wow Factor](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Wow-Factor)

## Project Status

**Project Part 4 (final checkpoint):** Part 3 completed 30 of the original 60 user stories. Part 4 covers the remaining stories and six new ones. The [Part 4: Product Backlog](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Product-Backlog) marks all 66 stories as Done.

## Tech Stack

* Android (Kotlin), Jetpack Compose with Material 3, Android ViewModels as controllers, and repositories for data access
* Firebase Cloud Firestore and Firebase Authentication
* WorkManager for background lottery draws, results and message alerts
* OpenStreetMap (osmdroid) for campsite maps, and OpenStreetMap Nominatim to centre the map on a typed location, with no API key
* CameraX and ML Kit for QR code scanning; ZXing for generating QR codes
* JUnit, Robolectric, Compose UI tests, Espresso and the Firebase Emulator for testing, with Roborazzi for screenshots
* GitHub Actions for continuous integration (unit, UI and Firestore tests)
* Dokka for the generated code documentation
* Figma for UI mockups and storyboards

## Getting Started

1. Clone the repository and open it in Android Studio. Use JDK 21 for Gradle and install Android SDK Platform 37.0, as in CI.
2. Without Firebase set up, the app still builds and runs in **offline demo mode**: it starts empty, nothing is saved, and a red "Offline demo" strip shows at the top. To connect it to Firebase, follow [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md). `google-services.json` is not committed to the repository.
   * For a connected build, put `google-services.json` in `app/`, enable Anonymous and Email/Password sign-in, and publish the repository's Firestore rules and indexes. To set up an admin, set `isAdmin` on the `users` document identified by `accounts/{authUid}.userId`.
3. Run the app on an emulator or phone with Android 8.0 (API 26) or newer.
4. Build, test and generate the code documentation:
   * Debug build: `./gradlew :app:assembleDebug`
   * Unit tests: `./gradlew :app:testDebugUnitTest`
   * UI tests (emulator or phone connected): `./gradlew :app:connectedDebugAndroidTest`
   * Firestore emulator tests: see the [Firestore tests workflow](.github/workflows/firestore-tests.yml) for the local Auth and Firestore emulator command
   * Code documentation: `./gradlew :app:dokkaGenerateHtml`

## Wiki Page

Project details, meeting minutes, the product backlog, CRC cards and storyboards are on our [wiki](https://github.com/CMPUT301F26carbon/carbon-events/wiki).

* [Project Problem Description](https://ualberta-cmput301.github.io/projects/project_problem_descr.html)
* [Part 4: Product Backlog](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Product-Backlog)
* [Part 4: Sprint Planning and Reviews](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Sprint-Planning-and-Reviews)
* [Part 4: MVC Design](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-MVC-Design)
* [Part 4: CRC Cards](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-CRC-Cards)
* [Part 4: UML Class Diagram](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UML-Class-Diagram)
* [Part 4: UI Mockups](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UI-Mockups)
* [Part 4: Storyboard](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Storyboard)
* [Part 4: Wow Factor](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Wow-Factor)
* [Part 4: TA Feedback Addressed](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-TA-Feedback-Addressed)

## License

Copyright (C) 2026 Team Carbon (Aditya Nair, Ansh Rajput, Rayner Dcunha, Suvir Duggal, Tausif Hasnine Choudhury, Vaibhav Baswala).

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY. See the [LICENSE](LICENSE) file for the full text.

## Credits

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
| [Nominatim](https://nominatim.org/) (OpenStreetMap) | Finding a typed campsite location on the map | © OpenStreetMap contributors, ODbL |
| [JUnit 4](https://junit.org/junit4/), [AndroidX Test and Espresso](https://developer.android.com/training/testing) | Unit and UI tests | EPL 1.0 / Apache 2.0 |
| [Robolectric](https://robolectric.org/) | Running Android tests on the JVM | MIT |
| [Roborazzi](https://github.com/takahirom/roborazzi) | Screenshot tests | Apache 2.0 |
| [Dokka](https://github.com/Kotlin/dokka) | Generating the KDoc documentation site | Apache 2.0 |
| [Fraunces](docs/FONT_LICENSE_OFL.txt), [Plus Jakarta Sans](https://github.com/google/fonts/blob/main/ofl/plusjakartasans/OFL.txt) | App typography | SIL Open Font License 1.1 |

## References and Resources

> Anthropic (2026), Claude (Claude Opus 5.5), "Verification of button placement, colour scheme, Storyboard design and arrangement using the Figma -Claude connector, implementation of user stories and wow-factor requirements for the Campsite app", October 19, 2026.

We used Claude (Claude Opus 5.5) from Anthropic as a verification and review tool during the development of the Campsite app. We used the Figma - Claude connector to review and verify the Storyboard design and layout/arrangement in Figma. Claude was also used to verify button placement and colour scheme.

The Part 4 CRC cards and Product Backlog were completed manually without the use of an LLM. Claude was used to check the Part 4 user-story and Wow Factor coverage.

## AI Use

| AI assistance (model) | Date accessed | Prompt given (summary) | Used for |
|---|---|---|---|
| Codex, OpenAI | November 2026 | "Help organize the code, write KDoc and debug build and startup issues." | Code organization, KDoc and debugging |
| Claude (Claude Opus 5.5), Anthropic | November 6, 2026 | "Add the purpose and any outstanding issues to the header comment of every source file." | Source file header comments |
| Claude (Claude Opus 5.5), Anthropic, with the Figma connector | November 5–6, 2026 | "Take our Figma screens and download the pictures so we can push them onto GitHub." | Exporting the UI mockup and storyboard images in `images/part3` |
| Codex, OpenAI | November 29, 2026 | "Help update the README for Part 4 and verify setup, dependencies and project references" | Source review, documentation checks and drafting of the Part 4 README |
| Codex, OpenAI | November 30, 2026 | "Assist me with the storyboard sequences based on the UI screens present on figma currently" | Exporting Storyboard |

Team Carbon is responsible for reviewing and validating AI-assisted work and for everything submitted.
