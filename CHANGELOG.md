# Changelog

Notable changes to Events. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
- Owners are asked once for notification permission, and phone notifications now pop down over the
  screen.
- Owner's booked dates: page through later weeks, see both months when two weeks span them, and
  tap a day to see who's staying.
- A new campsite asks for location access when its form opens and starts at the phone's location,
  with a **Use my location** button. If the location isn't known, the owner must set the spot on
  the map before moving on.
- Joining a lottery sends a "You joined" notification with the draw date.
- Lotteries can have their own photo, Explore shows each lottery's name, and joining or leaving
  shows a banner.
- Owners see their bell notifications in a list like entrants do, and can message anyone on a
  waiting list.
- Owner's Lotteries tab is split into Live Now, Opening Soon and Recently Drawn, with invitations
  shown inside each lottery.
- Changing your email takes effect straight away after you confirm your password.
- Tests for shared lottery invitations, editing a group's lotteries, campsite room checks, the
  "You joined" notice and ended reservations, so every source file has its own tests.
- Project documentation: contributing guide, code of conduct, security and privacy policies,
  architecture, testing and release guides, and a full Firebase setup and data guide.

### Changed
- Tapping a lottery notification, in the bell or on the phone, opens that lottery's page.
- Tapping anywhere on a lottery card, or its View button, opens the lottery's page.
- New campsites always get a map pin.
- Every class, function, field and constant has API documentation, so Dokka reports nothing
  undocumented.
- The bell's unread count shows in full over the icon, and opening the notifications marks them read.
- Screens fill the full width on tablets and in landscape.

### Fixed
- Bottom tabs work from the notifications page, and a tab no longer reopens a page you left on it.
- Admins no longer see "Not found" while a campsite loads or is being removed, and the "removed"
  banner scrolls into view.
- Deleted profiles come off waiting lists even after registration closes, so no draw can pick them.
- Signing in works on a new phone or tablet.
- After booking, **View my bookings** switches tabs properly, so the Lotteries tab works again.

### Removed
- Unused icons and helpers.

## [1.0.0] - 2026-11-30
Final project release (Part 4): all 66 user stories.

### Added
- Sign up and sign in with an email or a phone number, and trust a phone to stay signed in.
- Lotteries shared across several campsites, including other owners' campsites by invitation.
- Spots per night shared within a campsite's size, and closing a lottery's registration early.
- Messaging from the lottery page, notice-only chats for entrants not yet selected, and photo
  messages and reactions.
- Admins remove ratings and reviews that break the app policy.
- Booking deadlines for winners, with unbooked spots offered again.

### Fixed
- Draw timing follows the server's clock.
- Profile load errors, email changes, name changes, and chats with returning guests.

## [0.3.0] - 2026-11-06
Halfway checkpoint (Part 3): the 30 selected user stories.

### Added
- Explore with search, filters and campsite details, and QR code scanning.
- Joining and leaving waiting lists, the random draw, and result notifications.
- Choosing nights after winning, and viewing and cancelling bookings.
- Owners create and manage campsites and lotteries.
- Profiles and trusted phones.
- Admins browse and remove campsites and profiles.
- Real-time owner–guest messaging.
- Firestore security rules, and unit, UI and rules tests in CI.

[Unreleased]: https://github.com/CMPUT301F26carbon/carbon-events/compare/master...fix/new
