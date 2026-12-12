# Testing

Events has three layers of automated tests: about 690 unit tests, about 390 UI tests, and
Firestore tests that run the real data code and the security rules against local emulators. All
three run in GitHub Actions on every push and pull request to `master`.

## The three layers

| Layer | Folder | Runs on | What it checks |
|---|---|---|---|
| **Unit** | `app/src/test` | JVM (Robolectric where Android is needed) | Lottery, booking, search and validation rules, ViewModels, the in-memory store, notifications |
| **UI (intent)** | `app/src/androidTest` | Emulator or phone | Compose screens for every role, driven the way a person would use them |
| **Firestore** | `app/src/test`, named `*FirestorePersistenceTest` and `*AccessRulesTest` | JVM with the Firebase Auth and Firestore emulators | The Firestore code and `docs/firestore.rules`: what each kind of user may and may not do |

Shared test data (`TestData`, `SampleData`) is in `app/src/sharedTest` and is used by both unit
and UI tests.

## Running them

```bash
./gradlew :app:testDebugUnitTest            # unit tests (Firestore tests skip without emulators)
./gradlew :app:connectedDebugAndroidTest    # UI tests, with an emulator or phone connected
./gradlew :app:testDebugUnitTest --tests '*LotteryRulesTest'   # one class
```

Firestore tests need the emulators (Node.js and `firebase-tools`):

```bash
FIRESTORE_EMULATOR=127.0.0.1:8180 AUTH_EMULATOR=127.0.0.1:9199 \
firebase emulators:exec --project demo-carbon-events --config firebase.test.json --only auth,firestore \
  "./gradlew :app:testDebugUnitTest --tests '*FirestorePersistenceTest' --tests '*AccessRulesTest'"
```

They only ever talk to the emulators. The `demo-` project ID can't reach a real Firebase project.

## Continuous integration

| Workflow | Runs |
|---|---|
| [Unit tests](../.github/workflows/android-ci.yml) | Build, unit tests and the Dokka API docs |
| [UI tests](../.github/workflows/ui-tests.yml) | UI tests on an Android 15 (API 35) emulator |
| [Firestore tests](../.github/workflows/firestore-tests.yml) | Firestore and rules tests against the emulators |

`tools/check_test_results.py` fails a workflow if a suite finds no tests or any test fails, so a
misconfigured run can't pass silently.

## Writing tests
* **Test first.** Commit the test before the code that makes it pass (see
  [CONTRIBUTING.md](../CONTRIBUTING.md#commits)).
* **Name tests after the behaviour**, as a sentence:
  `aJoinThatFails_sendsNothing`, `tappingALotteryNotice_opensThatLottery`.
* **Use a fixed clock.** Pass `FixedClock(TestData.NOW)` so dates never depend on when the test runs.
* **Use the in-memory store** (`InMemoryEventsStore`) for unit and UI tests. Use the emulators only
  for Firestore code and rules.
* **Find UI elements by `testTag`,** not by text that may change.
* **Cover the unhappy paths:** full waiting lists, closed registration, blocked users, slow or
  failed connections, and what a user is *not* allowed to do.
* **Each file starts with the standard header** saying what it tests and which user stories it covers.

## Writing a rules test
Each `*AccessRulesTest` signs in separate emulator users (an owner, entrants, an admin), sets up
data, then checks that allowed writes succeed and that others fail with `PERMISSION_DENIED`.
Every change to `docs/firestore.rules` needs a test like this.
