# Architecture

How Events is put together, and why. For the data layout and security rules, see
[FIREBASE_SETUP.md](FIREBASE_SETUP.md). For the full API reference, run
`./gradlew :app:dokkaGenerateHtml`.

## The big picture

```text
           ┌──────────────────────────── ui/ ────────────────────────────┐
 View      │ Compose screens: entrant, owner, admin, account, messaging   │
           └──────────────▲──────────────────────────────┬────────────────┘
                          │ state (StateFlow)            │ user actions
           ┌──────────────┴──────────────────────────────▼────────────────┐
 Controller│ ViewModels: one per screen or flow                            │
           └──────────────┬──────────────────────────────┬────────────────┘
                          │ rules                        │ reads and writes
           ┌──────────────▼─────────── domain/ ┐  ┌──────▼─────── data/ ─────────────┐
 Model     │ Lottery draws, shared lotteries, │  │ Repository interfaces             │
           │ bookings, search, validation, QR │  │  ├─ FirestoreEventsStore (live)   │
           └──────────────────────────────────┘  │  └─ InMemoryEventsStore (demo,    │
                                                 │      tests)                       │
                                                 │ Auth, BackgroundSync, mapping     │
                                                 └───────────────────────────────────┘
```

* **`ui/`**: Jetpack Compose screens and their ViewModels, grouped by role. Each role has a
  *shell* (`EntrantShell`, `OwnerShell`, `AdminShell`) with its own bottom bar and navigation graph.
* **`domain/`**: business rules as plain Kotlin with no Android or Firebase code, so they are fast
  to unit test: `LotteryRules`, `LotteryGroups`, `LotteryInvites`, `BookingRules`,
  `CampsiteSearch`, `CampsiteRemoval`, `Validators`, `QrCodes`.
* **`data/`**: models (`Models.kt`), the repository interfaces (`ProfileRepository`,
  `CampsiteRepository`, `LotteryRepository`, `NotificationRepository`, plus messaging in
  `SocialData.kt`), their two implementations, sign-in (`Auth.kt`), and background sync.
* **`location/`**: the phone's approximate location and OpenStreetMap maps.

## How a screen gets its data
1. `AppContainer` holds the repositories, the sign-in service and the clock. It is created once at
   startup and handed down to every screen.
2. A screen creates its ViewModel with `containerViewModel(container, key) { ... }`.
3. The ViewModel combines repository `Flow`s into one `StateFlow` of screen state.
4. The screen collects that state and renders it. Taps call ViewModel functions, which validate with
   `domain/` rules and write through the repositories.
5. Firestore snapshot listeners push changes back through the same `Flow`s, so every screen updates
   live, across phones.

## Navigation
Each role's shell owns a `NavHost`. In the entrant and owner shells, tabs are switched with `tapTab`,
which first closes any page opened over the current tab, so a tab never comes back showing a stale page. Phone-notification taps
are routed through `NotificationTaps` to open the right chat or lottery.

## Background work
`BackgroundSyncWorker` (WorkManager) runs about every 15 minutes while the app is closed. It runs
due lottery draws on owners' phones and posts phone notifications for new results and messages.
While the app is open, the same notifications are posted as they arrive.

## Key decisions

### 1. A lottery instead of first-come, first-served
**Why:** the problem description asks for fairness when demand is higher than supply. A random
draw from everyone who joined before the deadline removes the advantage of speed.

### 2. Firestore with security rules, and no server code
**Why:** the project must stay on Firebase's free Spark plan, which has no Cloud Functions.
**Trade-off:** rules that check each write do the job a server would. For example, a draw is
accepted only after `closesAt` by the server's clock, and each winner must change in the same
batch that marks the lottery drawn. The draw itself runs on the owner's phone.

### 3. Repository interfaces with a Firestore and an in-memory version
**Why:** the app runs without a backend (offline demo mode), and most tests run fast on the JVM
without a network. The same tests can run against both versions.

### 4. Photos as compressed base64 in documents
**Why:** Cloud Storage needs a billing account. Photos are scaled and compressed to stay well
under Firestore's 1 MB document limit, and the rules cap their size.

### 5. Jetpack Compose with MVC
**Why:** Compose keeps screens declarative and testable with semantics tags. ViewModels act as
controllers and survive rotation, and the model stays free of Android code.

### 6. OpenStreetMap instead of Google Maps
**Why:** osmdroid needs no API key or billing account.

### 7. Trusted phones
**Why:** user story US 01.09.01 asks that people aren't made to sign in every time. A phone the
user trusts stays signed in, and admins can block a phone to keep a removed user out.

## Where to read more
* [FIREBASE_SETUP.md](FIREBASE_SETUP.md): collections, fields, indexes and rules
* [TESTING.md](TESTING.md): how each layer is tested
* [UML class diagrams](../images/uml) and the
  [MVC Design](https://github.com/CMPUT301F26carbon/carbon-events/wiki/Part-4:-MVC-Design) wiki page
