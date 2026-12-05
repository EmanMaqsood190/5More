# 5More

> "We all say 5 more minutes. Now you earn them."

5More is an Android app that limits daily reel time. You pick a daily limit once and can never change it. Each day you must finish a camera-checked exercise quest (squats or push-ups) before the reels unlock. When your time is used up, the app locks until midnight. Close friends can gift each other minutes and chat.

Built as a Mobile app by Eman.

## Features
- Email/password sign up and login (Firebase Authentication)
- One-time daily limit (30/45/60/90/120 min). Firestore rules refuse any change afterwards
- Daily quest: 5 squats or 5 push-ups, picked at random, counted live by the camera (ML Kit Pose Detection)
- Bonus: 8 reps gives +15 minutes
- Full-screen vertical reels feed (ExoPlayer + ViewPager2)
- 12-block time bar, 5-minute warning, lock until midnight
- "Today" is decided by server time, so changing the phone clock does not reset the limit
- Close friends: search by email, send/accept requests, see each friend's remaining minutes
- Gift time: 5 to 30 minutes in steps of 5, taken from the giver's own remaining time (Firestore transaction)
- Live one-to-one chat; gifts appear in the chat as special messages

## Screenshots
| | | |
|---|---|---|
| ![Splash](screenshots/01_splash.png) | ![Login](screenshots/02_login.png) | ![Limit](screenshots/03_limit.png) |
| ![Quest](screenshots/04_quest.png) | ![Feed](screenshots/05_feed.png) | ![Lock](screenshots/06_lock.png) |
| ![Friends](screenshots/07_friends.png) | ![Gift](screenshots/08_gift.png) | ![Chat](screenshots/09_chat.png) |

## Tech stack
Java, Android Studio, CameraX, ML Kit Pose Detection, Media3 ExoPlayer, ViewPager2, Firebase Authentication, Cloud Firestore.

## How the main parts work
- **Rep counting:** both counters implement one `ExerciseCounter` interface. Squats use the hip-to-ankle height divided by the knee-to-ankle height (about 2.0 standing, below 1.35 when down). Push-ups use the elbow angle (above 150 degrees up, below 95 degrees down). A rep counts when the state goes down and then back up.
- **Time tracking:** the feed counts one second at a time only while it is on screen and saves used seconds to Firestore every 15 seconds and when you leave.
- **Server time:** the app writes a server timestamp to the user's document and reads it back. The day key and the midnight countdown come from that, not from the phone clock.
- **Gifts:** one Firestore transaction increases the giver's `giftedOutSeconds` and creates a gift document for the receiver, so minutes can't be created from nothing. The receiver claims it (also in a transaction) the next time the app loads.
- **Chat:** messages live at `chats/{chatId}/messages`, where `chatId` is both user IDs sorted and joined. A snapshot listener shows new messages live.

## Firestore data
- `users/{uid}`: name, email, limitMinutes, day, usedSeconds, bonusSeconds, giftInSeconds, giftedOutSeconds, questDone
- `users/{uid}/gifts/{id}`: from, fromName, minutes, day, claimed
- `requests/{fromUid_toUid}`: friend requests
- `friendships/{uidA_uidB}`: members, names
- `chats/{chatId}/messages/{id}`: from, text, type, createdAt

Security rules are in `firestore.rules`.

## Run it yourself
1. Create a Firebase project and add an Android app with package `com.eman.fivemore`.
2. Download `google-services.json` into `app/` (it is not in this repo).
3. Enable Authentication, Email/Password.
4. Create a Firestore database and paste `firestore.rules` into its Rules tab.
5. Add vertical clips named `reel1.mp4`, `reel2.mp4`, ... to `app/src/main/res/raw`.
6. Run on a real phone (the camera quest needs a camera).

## Known limitations
- Used time is saved by the app, so a determined user with a rooted phone or the Firebase console could change it. A production version would validate this with Cloud Functions.
- Any signed-in user can read user documents (needed for friend search by email).
- No push notifications. Messages and gifts appear when the app is open.
- The "steal time after a challenge" idea was left out.

## Credits
Video clips from Pexels/Pixabay. Pose detection by Google ML Kit. Backend by Firebase.