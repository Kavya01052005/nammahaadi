# 🗺️ Namma-Haadi — Community Shortcut Guide

**MindMatrix VTU Internship Program | Project #26**  
*Android App Development using GenAI*

---

## 📖 About

Namma-Haadi ("Our Path" in Kannada) is a community-powered app that maps rural footpaths and shortcuts **not found on Google Maps**.  
Villagers and delivery workers can:
- **Trace** new shortcuts using GPS on the map
- **Mark status** — Dry ✅ / Muddy 🟡 / Flooded 🔴 — in one tap
- **See live updates** from other community members
- **Earn points** for contributing and climb the leaderboard 🏆

---

## 🚀 Setup Instructions

### Step 1: Clone/Open in Android Studio
1. Unzip this project folder
2. Open Android Studio → **File → Open** → Select the `NammaHaadi` folder
3. Wait for Gradle sync to complete

### Step 2: Set Up Firebase
1. Go to [https://console.firebase.google.com](https://console.firebase.google.com)
2. Create a new project: `NammaHaadi`
3. Add an **Android App** with package name: `com.nammahaadi.app`
4. Download `google-services.json` → replace the placeholder file at `app/google-services.json`
5. In Firebase Console, enable:
   - **Authentication** → Email/Password ✅ + Anonymous ✅
   - **Cloud Firestore** → Create database in **Test Mode**

### Step 3: Get Google Maps API Key
1. Go to [https://console.cloud.google.com](https://console.cloud.google.com)
2. Select your Firebase project
3. Enable **Maps SDK for Android**
4. Create an API key (restrict it to your app's SHA-1 for security)
5. In `app/build.gradle`, replace:
   ```
   MAPS_API_KEY: "YOUR_GOOGLE_MAPS_API_KEY_HERE"
   ```
   with your actual key.

### Step 4: Deploy Firestore Security Rules
```bash
npm install -g firebase-tools
firebase login
firebase init firestore
# Copy contents of firestore.rules
firebase deploy --only firestore:rules
```

### Step 5: Build & Run
- Connect an Android device (API 24+) or start an emulator
- Click **Run ▶** in Android Studio

---

## 🏗️ Architecture

```
com.nammahaadi.app/
├── data/
│   ├── model/           Models.kt (Path, UserStats, PathStatus)
│   └── repository/      PathRepository.kt (Firestore CRUD + realtime)
├── ui/
│   ├── SplashActivity   2s splash with auth check
│   ├── MainActivity     Bottom navigation host
│   ├── auth/
│   │   └── LoginActivity   Email + Anonymous login
│   ├── map/
│   │   ├── MapFragment      Google Maps + path tracing
│   │   └── MapViewModel     State management
│   └── leaderboard/
│       └── LeaderboardFragment  Top contributors list
```

**Tech Stack:**
- Kotlin + Coroutines + Flow
- Firebase Firestore (realtime DB) + Firebase Auth
- Google Maps SDK (Polyline overlays)
- MVVM Architecture + LiveData
- Navigation Component + Bottom Nav
- Material Design 3

---

## 🗺️ Features

| Feature | Description |
|---------|-------------|
| **Draw Path** | Tap on map to trace GPS waypoints, save as named shortcut |
| **Status Toggle** | Tap any polyline → pick Dry/Muddy/Flooded |
| **Color Coding** | Green=Dry, Yellow=Muddy (dashed), Red=Flooded (dotted) |
| **Safety Alert** | Automatic warning shown after 6 PM |
| **Leaderboard** | Real-time top-20 contributors by score |
| **Scoring** | +10 for new path, +5 for status update |
| **Auth** | Email signup or anonymous guest mode |

---

## 🎯 Success Criteria (from brief)

✅ Shortcuts appear as colored overlays on standard Google Map  
✅ "Flooded" status is visually distinct (Red/Dashed line)  
✅ UI is data-efficient (realtime Firestore listeners, no polling)  

---

## 📝 Notes for Developers
- The app defaults to **Karnataka, India** as map center (lat 15.31, lng 75.71)
- Replace with your region's coordinates in `MapFragment.kt → defaultLocation`
- Firestore indexes are auto-created for `updatedAt` and `score` fields
