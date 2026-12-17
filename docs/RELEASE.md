# Releasing

How to build a version of Events to install on phones or hand in.

## 1. Before you build
- [ ] `master` is green: the unit, UI and Firestore workflows all pass.
- [ ] The Firebase project has the latest rules and indexes from `docs/` published
      ([FIREBASE_SETUP.md, steps 5 and 6](FIREBASE_SETUP.md#5-publish-the-security-rules)).
- [ ] `google-services.json` for the right Firebase project is in `app/`.
- [ ] [CHANGELOG.md](../CHANGELOG.md) has a section for the new version.

## 2. Set the version
In `app/build.gradle.kts`, under `defaultConfig`:
* raise `versionCode` by 1 (Android uses it to tell versions apart), and
* set `versionName` to the new version, for example `"1.1"`.

## 3. Build
**For testing (debug):**
```bash
./gradlew :app:assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

**Signed release:** in Android Studio, choose **Build → Generate Signed App Bundle or APK**, then
**APK**, and create or pick a keystore. Keep the keystore and its passwords out of the repository:
every later update must be signed with the same key.

## 4. Install
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Or copy the APK to the phone and open it (allow installing from unknown sources when asked).

## 5. Check it on a real phone
- [ ] Sign up, sign out, and sign back in with "Trust this device".
- [ ] Create a campsite and a lottery as an owner, and join it as an entrant on another phone.
- [ ] Close registration, let the draw run, and book as the winner.
- [ ] A notification pops up for the result, and tapping it opens the lottery.
- [ ] Send a chat message both ways.

## 6. Tag it
After the release pull request merges, tag the merge commit:
```bash
git tag -a v1.1 -m "Events 1.1"
git push origin v1.1
```
