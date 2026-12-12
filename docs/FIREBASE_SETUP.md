# Firebase setup and data guide

Everything needed to connect Events to a Firebase project, publish its security rules and
indexes, and understand what is stored where. Setup takes about 15 minutes on the free
**Spark** plan; nothing here needs billing.

Until the app is connected it runs in **offline demo mode**: it starts empty, nothing is saved,
and a red "Offline demo – no Firebase, nothing is saved" strip shows at the top.

* [1. Create the project](#1-create-the-project)
* [2. Register the Android app](#2-register-the-android-app)
* [3. Turn on sign-in](#3-turn-on-sign-in)
* [4. Create the Firestore database](#4-create-the-firestore-database)
* [5. Publish the security rules](#5-publish-the-security-rules)
* [6. Publish the indexes](#6-publish-the-indexes)
* [7. Run the app](#7-run-the-app)
* [8. Make someone an admin](#8-make-someone-an-admin)
* [9. Where everything is stored](#9-where-everything-is-stored)
* [10. Who can do what](#10-who-can-do-what)
* [11. Testing the rules locally](#11-testing-the-rules-locally)
* [12. Troubleshooting](#12-troubleshooting)

## 1. Create the project
1. Go to <https://console.firebase.google.com> and sign in with a team Google account.
2. **Add project** and name it, for example `carbon-events`. Google Analytics is optional.
3. Stay on the **Spark** plan.

## 2. Register the Android app
1. In the project overview, click the **Android** icon.
2. **Android package name:** `com.carbon.events` (it must match exactly).
3. App nickname: `Events`. The SHA-1 is not needed.
4. Download **`google-services.json`** and put it in the `app/` folder, next to
   `app/build.gradle.kts`.
5. Skip the "add SDK" steps; the project already has them.

`google-services.json` is git-ignored and must never be committed. Each team member downloads
their own copy from **Project settings → Your apps**. Without it the app still builds and runs in
offline demo mode.

## 3. Turn on sign-in
**Build → Authentication → Get started**, then:

1. **Sign-in method → Email/Password → Enable** (leave "Email link" off). People who sign up
   with a phone number also use this provider: the app turns the number into a private login
   address ending in `@phone.carbon-events.app`, so no SMS service is needed.
2. **Settings → User actions → Email enumeration protection → turn it off.** With it on,
   Firebase won't change a login's email directly and sends a verification link instead, so
   changing your email in Profile would wait on that link. With it off, the change happens straight
   away once the person re-enters their password.

The Anonymous provider is not used.

## 4. Create the Firestore database
1. **Build → Firestore Database → Create database**.
2. Location: `northamerica-northeast2 (Toronto)` or `nam5`. It can't be changed later.
3. Choose **production mode**. The rules in the next step replace the defaults.

## 5. Publish the security rules
The rules are in [`docs/firestore.rules`](firestore.rules). Always publish the copy in the
repository, never an older saved copy, because the app relies on every rule in it (for example,
the "You joined" notification is refused by older versions).

**Console:** Firestore Database → **Rules** → replace everything with the contents of
`docs/firestore.rules` → **Publish**.

**Command line** (needs Node.js):
```bash
npm install --global firebase-tools
firebase login
firebase use --add                       # pick your project
firebase deploy --only firestore:rules   # uses firebase.json at the repository root
```

## 6. Publish the indexes
Some screens read across every campsite at once (Firestore "collection-group" queries): an
owner's Sent notices, an entrant's lotteries and bookings, an owner's guests, and the lists that
find open lotteries. Firestore needs an index for each of these, listed in
[`docs/firestore.indexes.json`](firestore.indexes.json).

**Command line:** `firebase deploy --only firestore:indexes`

**Console:** Firestore Database → **Indexes → Single field → Add exemption**, and for each row
below enable both **Ascending** index scopes (Collection and Collection group):

| Collection ID | Field | Used by |
|---|---|---|
| `announcements` | `ownerId` | Owner's Sent notices |
| `lotteries` | `status` | Open lotteries on Explore and Near Me |
| `lotteries` | `ownerId` | Owner's Lotteries tab |
| `entrants` | `userId` | Entrant's My Lotteries and Bookings |
| `entrants` | `ownerId` | Owner's Bookings and guests |
| `entrants` | `campsiteId` | A campsite's booked dates |

A new index takes a few minutes to build. While it builds, the screen that needs it shows
"The query requires an index"; it works once the index shows **Enabled**.

## 7. Run the app
Sync Gradle in Android Studio and press **Run**. The red "Offline demo" strip no longer shows.
The database starts empty: sign up as a campsite owner and tap **Add** to create the first
campsite, then sign up as an entrant on another phone or emulator to join its lottery.

## 8. Make someone an admin
Admins are granted by hand in the console; nobody can make themselves an admin from the app.
1. The person signs up in the app first.
2. **Authentication → Users**: copy their **User UID**.
3. **Firestore → `accounts` → the document with that UID**: note its `userId`.
4. **Firestore → `users` → the document with that `userId`**: set `isAdmin` (boolean) to `true`.
5. They sign out and back in, then open **Profile → Viewing as → Admin**.

## 9. Where everything is stored
Dates and times are Firestore timestamps; stay dates are ISO day strings (`2026-12-05`).
Photos are compressed JPEGs stored as base64 text inside the document (no Cloud Storage).

```text
accounts/{authUid}                          login → profile
devices/{androidId}                         phones trusted to stay signed in
users/{userId}
  └─ notifications/{id}                     the bell's notifications
campsites/{campsiteId}
  ├─ ratings/{userId}                       one rating and review per guest
  ├─ followers/{userId}                     told when a new lottery opens
  └─ lotteries/{lotteryKey}
       ├─ entrants/{userId}                 waiting list, results and bookings
       └─ announcements/{id}                notices the owner sent
chats/{campsiteId}--{userId}
  └─ messages/{id}
lotteryInvites/{id}                         lotteries shared between owners
reports/{id}                                campsites reported to admins
```

| Collection | Key fields |
|---|---|
| `accounts` | `userId` (the profile this login belongs to) |
| `devices` | `userId`, `model`, `addedAt`, `blocked` |
| `users` | `authUid`, `name`, `email`, `phone`, `age`, `role` (entrant / owner), `isAdmin`, `blocked`, `removed`, `warnings`, `photo`, `prefs` (notification switches), `createdAt`, `signedOutAt` |
| `notifications` | `type`, `title`, `body`, `campsiteId`, `lotteryId`, `createdAt`, `read`. Types: `won`, `lost`, `spot`, `rejected`, `joined`, `opened`, `message`, `warning`, `cancelled`, `removed`, `slots` |
| `campsites` | `ownerId`, `ownerName`, `name`, `nameLower` (for search), `location`, `latitude`, `longitude`, `maxGuests`, `amenities`, `description`, `tags`, `pricePerNight`, `photo`, `rating`, `ratingCount`, `checkInTime`, `checkOutTime`, `minNights`, `maxNights`, `rules`, `cancellation`, `createdAt` |
| `ratings` | `userName`, `stars`, `comment`, `lotteryId`, `createdAt` |
| `followers` | `userName`, `followedAt` |
| `lotteries` | `campsiteId`, `campsiteName`, `ownerId`, `name`, `opensAt`, `closesAt`, `stayFrom`, `stayUntil`, `winnerCount`, `waitlistCap`, `status` (open / drawn / …), `drawnAt`, `closedAt`, `entrantCount`, `spotsFree`, `spots`, `groupId` and `hostId` (shared lotteries), `image` |
| `entrants` | `userId`, `userName`, `joinedAt`, `status` (waiting / won / lost / …), `checkIn`, `checkOut`, `bookedAt`, `guests`, `agreedToRules`, `note`, `wonAt`, `endedAt`, plus `campsiteId`, `campsiteName`, `lotteryId`, `ownerId` copied in for the cross-campsite lists |
| `announcements` | `campsiteId`, `campsiteName`, `ownerId`, `text`, `audience`, `recipientCount`, `sentAt` |
| `chats` | `campsiteId`, `campsiteName`, `ownerId`, `ownerName`, `entrantId`, `entrantName`, `lotteryId`, `lastText`, `lastAt`, `lastSenderId`, `unreadForOwner`, `unreadForEntrant` |
| `messages` | `senderId`, `senderName`, `text`, `sentAt`, `photo`, `announcement`, `reactions` |
| `lotteryInvites` | `groupId`, `fromOwnerId`, `fromOwnerName`, `fromCampsiteId`, `fromCampsiteName`, `campsiteId`, `campsiteName`, `toOwnerId`, `lotteryName`, `opensAt`, `closesAt`, `stayFrom`, `stayUntil`, `winnerCount`, `waitlistCap`, `status`, `lotteryId`, `createdAt`, `answeredAt` |
| `reports` | `campsiteId`, `campsiteName`, `reporterId`, `reporterName`, `reason`, `createdAt` |

Inside the app, a lottery's ID is `{campsiteId}/{lotteryKey}`; in Firestore the `lotteryId`
fields hold only the `lotteryKey` part.

The mapping code is in `app/src/main/java/com/carbon/events/data/FirestoreMapping.kt`, and the
collection names are in `Paths` in `Repositories.kt`.

## 10. Who can do what
The rules check every write on the server, so a modified app can't get around them.

* **Everyone** signs in with Firebase Authentication. `accounts/{authUid}` tells the rules which
  profile the caller is and whether they are an admin.
* **Entrants** change only their own profile, phones, waiting-list entries, bookings, ratings,
  follows, chats and reports. They join only while registration is open and the list isn't full,
  and can never mark themselves winners.
* **Owners** manage only their own campsites, lotteries, waiting lists and guests. The draw runs on
  the owner's phone, but only after registration has closed by the **server's** clock, and each
  change to an entry must match the lottery change made in the same write, so an owner can't
  simply pick a winner.
* **Ratings** move a campsite's average only by the guest's own stars, and only guests who won and
  booked a stay can rate.
* **Chats:** the owner can always write; an entrant can reply only once selected.
* **Admins** (`isAdmin`, set only in the console) can read and remove anything, but never draw a
  lottery.
* **Blocked** profiles can read but not write, and a phone an admin removed can't be trusted again.

The full rules, with a comment on each, are in [`docs/firestore.rules`](firestore.rules).

## 11. Testing the rules locally
The rules and the Firestore code are tested against the local Firebase emulators, never the real
project (the demo project ID `demo-carbon-events` can't reach the internet).

```bash
npm install --global firebase-tools
FIRESTORE_EMULATOR=127.0.0.1:8180 AUTH_EMULATOR=127.0.0.1:9199 \
firebase emulators:exec --project demo-carbon-events --config firebase.test.json --only auth,firestore \
  "./gradlew :app:testDebugUnitTest --tests '*FirestorePersistenceTest' --tests '*AccessRulesTest'"
```

On Windows PowerShell, set the two variables first with `$env:FIRESTORE_EMULATOR="127.0.0.1:8180"`
and `$env:AUTH_EMULATOR="127.0.0.1:9199"`. The same command runs in the
[Firestore tests workflow](../.github/workflows/firestore-tests.yml).

## 12. Troubleshooting
| What you see | Cause and fix |
|---|---|
| Red "Offline demo" strip | `google-services.json` is missing from `app/`. Add it and rebuild. |
| "The query requires an index" | The indexes in step 6 aren't published or are still building. Publish them and wait until they show **Enabled**. |
| "Missing or insufficient permissions" | The published rules are older than the app. Publish `docs/firestore.rules` from the repository again (step 5). |
| Changing your email asks you to open a link | Email enumeration protection is on (step 3). |
| Changing your email asks for your password | Normal: Firebase wants a recent sign-in before changing it. Enter the password and save again. |
| A notification never pops up on the phone | Allow notifications for Events in the phone's settings. They show under "Lotteries and messages". |
