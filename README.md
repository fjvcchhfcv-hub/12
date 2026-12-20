# Vibe — Social Video, Reels, Stories & Chat (Android)

**Vibe** is a dark-first, mobile-native social media Android app built with **Kotlin, Jetpack Compose, Material 3, Firebase (Auth + Firestore + AI Logic + App Check), and DataStore**.

## Key Features
- **Authentication & Onboarding**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), auto sign-in, first-login profile setup (`@username`, display name, aura avatar), sign out, and sign out of all devices.
- **Home Feed & 24h Stories**: Gradient story rings (seen/unseen), full-screen story viewer with progress bars and chat replies, Following / Explore toggle, pull-to-refresh, skeleton loaders, content warnings.
- **Reels Vertical Pager**: Snap scrolling, tap to pause, double-tap heart burst, mute toggle, live progress bar, right-side action rail (like, comment, share, save, remix), original audio and view counts.
- **Create & Remix + Gemini AI**: Choose Post / Reel / Video / Story, zero-permission Android Photo Picker (`PickVisualMedia`), side-by-side Remix layout ("Remix of @user"), upload progress bar, and **Gemini AI "Suggest caption"** (powered by Firebase AI Logic — no client API key required).
- **Engagement & Insights**: Likes, comments with replies and comment likes, **Gemini AI toxic comment screening**, saved collections, share sheet (send in chat, copy link, system share), per-user daily view tracking, and a **14-day views bar chart** Insights sheet.
- **Realtime Messages**: 1-to-1 Firestore chat with unread badges, shared post preview cards, quick emojis, read receipts, and delete own message.
- **Search, Explore & Notifications**: People & `#hashtag` search with persisted recent searches, trending Explore grid, and unread notification center.
- **Full Settings & Localization**: Dark / Light / System theme, **English & Bangla (বাংলা)** full UI switch, privacy controls, blocked/muted users, notification toggles, playback preferences, watch history, terms/privacy modal, and account deletion.

## Firestore Data Model
- `users/{userId}` — public profile (`profileVisibility`, counts, privacy flags)
- `users/{userId}/private/settings` — owner-only PII (`email`, `phone`) and app preferences
- `users/{userId}/saves/{postId}` — saved posts by collection
- `users/{userId}/blocks/{targetUid}` & `users/{userId}/mutes/{targetUid}`
- `users/{userId}/watchHistory/{entryId}`
- `users/{userId}/followRequests/{requesterUid}`
- `posts/{postId}` — posts, long videos, and reels
  - `comments/{commentId}`, `likes/{userId}`, `views/{viewKey}`
- `follows/{followId}` (`{followerUid}_{targetUid}`)
- `stories/{storyId}` & `viewers/{viewerUid}`
- `conversations/{convId}` & `messages/{messageId}` (participant-isolated)
- `notifications/{notifId}` (recipient-isolated)
- `reports/{reportId}` (reporter-isolated)

Schema blueprint: `firebase-blueprint.json`  
Security rules: `firestore.rules` (verified by `firestore.test.js` against the local Firestore emulator).

## Firebase Setup Notes
This environment automatically provisions:
- **Firestore Enterprise edition** (named database in `firebase_applet_config.xml`)
- **Firebase Authentication with Google Sign-In**
- **Firebase AI Logic & App Check** (no `GEMINI_API_KEY` needed)

To add optional capabilities in production via the Firebase Console:
1. Enable **Email/Password** or **Phone Auth (SMS OTP)** providers in Authentication.
2. Enable **Firebase Storage** for uploading full video/photo blobs from the device.
3. Configure **Firebase Cloud Messaging (FCM)** for background push notifications.

## Still Requires a Production Backend Server
- Adaptive video transcoding & HLS streaming pipeline (e.g., Cloud Run + FFmpeg / Media CDN).
- Personalized ML recommendation ranking service.
- Scheduled cleanup of expired 24h stories and push notification fan-out.
