# Privacy Policy

Events was built as a university project. This page explains what the app stores, why, and how
to remove it.

## What we collect

| Data | Why | Where it's kept |
|---|---|---|
| Name, email or phone number, and age | Your profile and sign-in | Firebase Authentication and Firestore |
| Profile photo (optional) | Shown to hosts, guests and admins | Firestore, as a compressed image |
| A phone ID and model, if you choose "Trust this device" | Keeping you signed in on that phone | Firestore |
| Waiting lists you join, bookings, ratings and reviews | Running lotteries and stays | Firestore |
| Messages and photos you send in chats | Talking to your host or guests | Firestore |
| Campsites, lotteries and photos you list (owners) | Showing them to campers | Firestore |
| Notification preferences | Choosing which alerts you get | Firestore |

## What we don't collect
* **Your location is never uploaded.** The app reads your approximate location only on your phone,
  to show nearby lotteries and to start a new campsite's map pin. Only a pin an owner saves on
  a campsite is stored.
* **Camera images aren't stored.** The camera is used only to scan campsite QR codes.
* **No payment details, advertising IDs or analytics.**

## Permissions the app asks for
* **Location (approximate):** "Lotteries near me", and the map pin when an owner creates a
  campsite (asked as the form opens). Optional: without it, the owner sets the pin on the map.
* **Camera:** scanning a campsite's QR code. Optional.
* **Notifications:** lottery results, open spots and messages. Optional.

## Who can see your data
* **Hosts** see the name, booking dates and messages of people on their waiting lists and guests.
* **Guests** see the host's name and messages, and other winners' booked nights (so nobody books
  the same night twice).
* **Admins** can see everything, to moderate the app.
* **Nobody else.** The Firestore security rules enforce these limits on the server.

## Your choices
* **Edit** your profile, photo and notification preferences at any time in **Profile**.
* **Remove trusted phones** in **Profile → Trusted devices**.
* **Delete your profile** in **Profile**. This removes your profile, trusted phones,
  notifications and login, and takes you off every waiting list. Records others rely on, such as
  past reviews or messages in a host's chat, may remain.

## Contact
Questions about your data: email a team member listed in the [README](README.md#team).
