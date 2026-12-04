# 5More

> We all say 5 more minutes. 5More makes you earn them.

5More is a reels app with a strict daily screen limit. Before the feed opens each day,
you must complete an exercise (squats or push-ups), checked by AI through your camera.
When your time runs out, the app locks until tomorrow. There is no "ignore limit" button.

**Status:** In progress (semester project, Mobile App Development)

## Features
- Daily limit (30, 45, 60, 90 or 120 min), set once and can never be changed
- Daily quest: a random exercise (5 squats or 5 push-ups) counted by AI pose detection
- Bonus: do 8 reps instead of 5 to earn +15 minutes for the day
- Full-screen vertical reels feed with a 12-block "time blocks" bar
- Timer runs only while the app is open
- 5-minute warning, then the app locks until midnight
- Close friends: gift up to 30 minutes, or steal time after an extra challenge
- All time data stored in Cloud Firestore, so reinstalling or changing the phone clock can't reset it

## Tech Stack
- Android (Java, XML layouts), min SDK 24
- CameraX + Google ML Kit Pose Detection
- Firebase Authentication (email/password)
- Cloud Firestore
- Media3 ExoPlayer

## Screenshots
_Coming soon._

## How to Run
1. Clone this repo and open it in Android Studio.
2. Create a Firebase project and add an Android app with package name `com.eman.fivemore`.
3. Enable **Email/Password** sign-in in Firebase Authentication and create a **Cloud Firestore** database.
4. Download your own `google-services.json` and place it in the `app/` folder.
   (This file is not in the repo for security reasons.)
5. Connect an Android phone (USB debugging on) and press **Run**.

## Demo Video
_Coming soon._

## Author
**Eman Maqsood**