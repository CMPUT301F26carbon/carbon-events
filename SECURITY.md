# Security Policy

## Reporting a vulnerability
Please **don't open a public issue** for a security problem. Email a team member listed in the
[README](README.md#team) with:

* what the problem is and what someone could do with it,
* the steps to reproduce it, and
* the app version or commit you tested.

We aim to reply within 3 days and to fix confirmed issues before discussing them publicly.

## Supported versions
Only the latest commit on `master` is supported.

## How the app is protected
* **Server-side rules.** Every read and write is checked by the Firestore security rules in
  [`docs/firestore.rules`](docs/firestore.rules), so a modified app can't get around them. The
  rules are tested against the Firebase emulators in CI.
* **Accounts.** Sign-in uses Firebase Authentication. Passwords never reach our database, and
  changing a login's email asks for the password again.
* **Least privilege.** People can change only their own data. Owners manage only their own
  campsites, lotteries and guests. Admin rights are granted by hand in the Firebase console and
  can't be given from the app.
* **Fair draws.** A draw runs only after registration has closed by the server's clock, and each
  winner must come from the same write that marks the lottery drawn.
* **Blocking.** Blocked or removed profiles can't write anything, and a phone an admin removed
  can't be trusted again.
* **Secrets.** `google-services.json` is git-ignored and never committed. The app needs no other
  API keys.
* **Input limits.** Names, locations, rules, messages and photos have size limits, enforced in
  the app and again in the rules.

## Known limitations
* The lottery draw runs on the owner's phone when the app is open or during background sync,
  not on a server. The rules stop a phone from drawing early or picking winners, but a draw
  can be delayed until an owner's phone runs.
* Photos are stored as compressed base64 text inside Firestore documents, which limits their size.
