# Contributing to Events

Thanks for helping build Events. This guide covers how we branch, commit, review and document
changes so the project stays easy to work on.

## Getting set up
1. Follow [Getting started](README.md#getting-started) to build and run the app.
2. To work against a real backend, follow [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).
   Never commit `google-services.json`.
3. Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is organised.

## Branches
Never commit straight to `master`. Create a branch from the latest `master`, named after the
kind of change:

| Prefix | For | Example |
|---|---|---|
| `feat/` | New features | `feat/shared-owner-lotteries` |
| `fix/` | Bug fixes | `fix/draw-timing` |
| `test/` | Tests only | `test/basic-spots-page` |
| `chore/` | Build, CI and housekeeping | `chore/final-part-story-tags` |
| `images/` | Wiki and README images | `images/storyboard` |

## Commits
* **Order:** CI workflow changes first, then tests, then the code they test. Tests land before
  the code so reviewers can see each test fail without the change.
* **Small and meaningful:** one logical change per commit, several commits per branch.
* **Messages:** an imperative summary under about 72 characters that says what changes for the
  user, for example `Open a lottery's page from its notification`.
* Reference user stories as `US 01.02.01` where they apply.

## Pull requests
1. Push your branch and open a pull request into `master` using the template.
2. **The author never approves or merges their own pull request.** Another team member reviews,
   approves and merges it.
3. All three CI workflows (unit, UI and Firestore tests) must pass before merging.
4. Prefer **Squash** or **Merge** to keep `master` buildable at every commit.

## Code style
* Kotlin with the official code style (Android Studio's default formatter).
* Everything is in the `com.carbon.events` package, organised into the `ui`, `domain`, `data`
  and `location` folders.
* Business rules go in `domain/` as plain Kotlin with no Android code, so they can be unit tested.
* Screens read state from a ViewModel and never talk to Firestore directly; data goes through
  the repository interfaces in `data/Repositories.kt`.
* User-facing text is plain and specific: say what happened and what to do next.
* Every interactive element has a `testTag` so UI tests can find it.

## Documentation
* Every source file starts with a header:
  ```kotlin
  /*
   * FileName.kt (Author)
   *
   * What the file is for, with the user stories it covers (US xx.xx.xx).
   *
   * Outstanding issues: none known.
   */
  ```
* Every class, object and public function has a **KDoc** comment. Dokka builds the API site from
  them: `./gradlew :app:dokkaGenerateHtml`.
* Update the README, [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) and the
  [CHANGELOG](CHANGELOG.md) when your change affects them.

## Tests
Add or update tests with every change. See [docs/TESTING.md](docs/TESTING.md) for which kind
of test to write and how to run each.

## Firestore rules and data
* Rule changes go in `docs/firestore.rules` with a matching test in an `*AccessRulesTest` or
  `*FirestorePersistenceTest`, run against the emulators.
* Never test against or change production data. Publishing rules to the live project is done by
  a team lead after the pull request merges.

## Conduct
Everyone taking part follows our [Code of Conduct](CODE_OF_CONDUCT.md).
