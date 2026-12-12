# Events: fair campsite booking by lottery

**Events** is an Android app that replaces first-come, first-served campsite booking with a
**lottery**. Owners open a waiting list for a block of dates, anyone can join, and when
registration closes the app draws winners at random, who then pick their nights and book. You
don't have to be the fastest to refresh a page, just interested.

Built by Team Carbon for CMPUT 301 (Introduction to Software Engineering) at the University of
Alberta, Fall 2026: 66 user stories across three roles, written in Kotlin with Jetpack Compose and
Firebase.

<p align="center">
  <img src="images/ui/launch/S-WELCOME.png" width="150" alt="Welcome screen">
  <img src="images/ui/entrant/E-HOME.png" width="150" alt="Explore campsites and nearby lotteries">
  <img src="images/ui/entrant/E-LOTTERY-WINTER-ESCAPE.png" width="150" alt="Lottery details">
  <img src="images/ui/entrant/E-WON-PICK.png" width="150" alt="Choosing a campsite after winning">
  <img src="images/ui/entrant/E-CHAT-REACTED.png" width="150" alt="Messaging the host">
</p>
<p align="center">
  <img src="images/ui/owner/O-HOME.png" width="150" alt="Owner's campsites">
  <img src="images/ui/owner/O-LOTTERIES.png" width="150" alt="Owner's lotteries">
  <img src="images/ui/admin/A-CAMPSITES.png" width="150" alt="Admin console">
</p>

## Table of Contents
* [Highlights](#highlights)
* [Features](#features)
* [Architecture](#architecture)
* [Tech Stack](#tech-stack)
* [Getting Started](#getting-started)
* [Testing](#testing)
* [Project Documents](#project-documents)
* [Team](#team)
* [License](#license)
* [Credits](#credits)
* [References and Resources](#references-and-resources)
* [AI Use](#ai-use)

## Highlights
* **Fairness enforced on the server.** Firestore security rules, not just the app, decide who may
  do what: a draw can run only after registration has closed by the server's clock, each change to
  a waiting-list entry must match the lottery change in the same write (so an owner can't hand-pick
  winners), entrants can't make themselves winners, and a rating can move a campsite's average only
  by that guest's own stars.
* **Real-time messaging** (our "wow factor"): owner–guest chat with photos, emoji reactions,
  unread counts, owner announcements and in-app banners, with notice-only conversations for
  entrants who haven't been selected yet.
* **Notifications** for joining, winning or losing, spots opening up and new messages, in the app's
  bell and as phone notifications, kept up to date by a WorkManager job every 15 minutes while
  the app is closed.
* **Shared lotteries:** one lottery can span several campsites, including ones run by other owners
  who accept an invitation.
* **Works without a backend:** the same repository interfaces have a Firestore implementation and
  an in-memory one, so the app runs in an offline demo mode and most tests run without a network.
* **About 1,000 automated tests:** 656 unit tests and 387 Compose UI tests, plus security-rule
  tests against the Firebase emulators, run by three GitHub Actions workflows.

## Features
**Entrants**
* Search and filter campsites by location, dates, guests and amenities; browse by vibe, see
  lotteries near you, and open a campsite from its promo QR code
* Join or leave a lottery's waiting list, follow a campsite to hear when a new lottery opens, and
  get told when you win or lose
* After winning, choose a campsite and nights from what's still free, or decline the spot; view,
  cancel and download (CSV) bookings and cancellation confirmations
* Rate and review a campsite after a stay, message the host, and report a campsite
* Sign up with an email or a phone number, trust a phone to stay signed in, edit or delete the
  profile and photo, and choose which notifications to get

**Campsite owners**
* List campsites with photos, prices, amenities, rules, a map pin (starting at the phone's
  location) and check-in times
* Run lotteries with registration and stay periods, number of winners and an optional waitlist
  cap; edit them, close registration early, or share one with other owners' campsites
* See the waiting list, booked dates, and active, past and cancelled reservations; reject a
  reservation
* Send notices to a lottery's waiting list and message any guest on it

**Administrators**
* Browse, search and remove campsites and profiles, including owners who break the app policy
* Remove campsite and profile photos and policy-breaking reviews, and warn or block users
* Review notification logs and read-only message histories

## Architecture
The app follows Model–View–Controller with Compose: screens are the views, Android
ViewModels are the controllers, and the model is plain Kotlin data and rules.

```text
app/src/main/java/com/carbon/events/
├─ ui/        Compose screens and ViewModels for each role (entrant, owner, admin, account,
│             messaging) and the shared theme
├─ domain/    Business rules with no Android code: lottery draws and shared lotteries,
│             booking rules, search, validation, QR codes
├─ data/      Models, repository interfaces, and their Firestore and in-memory
│             implementations; sign-in; background sync
└─ location/  Device location and OpenStreetMap maps
```

Class diagrams are in [`images/uml`](images/uml) and on the
[UML Class Diagram](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UML-Class-Diagram)
wiki page. The Firestore data layout and security rules are explained in
[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

## Tech Stack
* **App:** Kotlin, Jetpack Compose with Material 3, Navigation, ViewModels, Kotlin Coroutines and Flow
* **Backend:** Firebase Cloud Firestore and Firebase Authentication, with security rules in
  [`docs/firestore.rules`](docs/firestore.rules)
* **Background work:** WorkManager for lottery draws, results and message alerts
* **Maps and location:** OpenStreetMap through osmdroid (no API key), and the phone's location
* **QR codes:** CameraX and ML Kit for scanning; ZXing for generating
* **Testing:** JUnit, Robolectric, Compose UI tests, Espresso, Roborazzi screenshots and the
  Firebase Emulator Suite
* **Tooling:** GitHub Actions CI, Dokka for the API documentation, Figma for UI design

## Getting Started
1. Clone the repository and open it in Android Studio. Use JDK 21 for Gradle and install Android
   SDK Platform 37.
2. Run it on an emulator or phone with Android 8.0 (API 26) or newer.
3. Without Firebase it runs in **offline demo mode**: it starts empty, nothing is saved, and a red
   "Offline demo" strip shows at the top. To connect it to your own Firebase project, follow
   [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md). `google-services.json` is never committed.

| Task | Command |
|---|---|
| Debug build | `./gradlew :app:assembleDebug` |
| Unit tests | `./gradlew :app:testDebugUnitTest` |
| UI tests (emulator or phone connected) | `./gradlew :app:connectedDebugAndroidTest` |
| API documentation | `./gradlew :app:dokkaGenerateHtml` (output in `app/build/dokka/html`) |

## Testing
* **Unit tests** (`app/src/test`) cover the lottery, booking, search and validation rules, the
  ViewModels, and the in-memory store.
* **UI tests** (`app/src/androidTest`) drive the Compose screens for each role: signing up,
  joining and winning a lottery, booking, messaging, owner management and admin moderation.
* **Firestore tests** run the real Firestore code and the security rules against the local Auth
  and Firestore emulators; see [Testing the rules locally](docs/FIREBASE_SETUP.md#11-testing-the-rules-locally).
* **CI:** the [unit](.github/workflows/android-ci.yml), [UI](.github/workflows/ui-tests.yml) and
  [Firestore](.github/workflows/firestore-tests.yml) workflows run on every push and pull request to
  `master`.

## Project Documents
The [wiki](https://github.com/CMPUT301F26carbon/carbon-events/wiki) has the full project record:

* [Project Problem Description](https://ualberta-cmput301.github.io/projects/project_problem_descr.html)
* [Product Backlog](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Product-Backlog): all 66 user stories, marked Done
* [Sprint Planning and Reviews](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Sprint-Planning-and-Reviews)
* [MVC Design](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-MVC-Design)
* [CRC Cards](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-CRC-Cards)
* [UML Class Diagram](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UML-Class-Diagram)
* [UI Mockups](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-UI-Mockups)
* [Storyboard](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Storyboard)
* [Wow Factor](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-Wow-Factor)
* [TA Feedback Addressed](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-TA-Feedback-Addressed)

## Team

| Name | GitHub | CCID |
| ------------- | ------------- | ------------- |
| Aditya Nair | [nair-adi](https://github.com/nair-adi) | anair5 |
| Ansh Rajput | [rajputansh09](https://github.com/rajputansh09) | arajput3 |
| Rayner Dcunha | [raynerdcunha](https://github.com/raynerdcunha) | rdcunha |
| Suvir Duggal | [SiliconBeast](https://github.com/SiliconBeast) | suvir1 |
| Tausif Hasnine Choudhury | [TausifHasnineChoudhury](https://github.com/TausifHasnineChoudhury) | tausifha |
| Vaibhav Baswala | [RedCyrus14](https://github.com/RedCyrus14) | baswala |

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
| Claude (Claude Opus 5.5), Anthropic | December 4, 2026 | "Revamp the README so it presents the project properly, and write a complete Firebase setup and data guide." | Drafting this README and `docs/FIREBASE_SETUP.md` |

Team Carbon is responsible for reviewing and validating AI-assisted work and for everything submitted.
