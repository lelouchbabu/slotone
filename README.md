# SlotOne — NITC Timetable, Tasks, Academic Calendar & Attendance (Android)

A fast, minimal, strictly light-theme native Android app built with **Kotlin + Jetpack Compose** for **NIT Calicut (NITC) Slot System 1** and the official **Winter Semester 2026–27 Academic Calendar**.

## Features

- **Swipeable Daily, Weekly & Monthly Cards**: Smoothly swipe left/right across days on **Today**, weeks on **Sheet (Timetable)**, and months on **Calendar**, plus a live **Happening Now / Up Next** progress strip.
- **Tasks & Deadlines**: 1-second quick add for upcoming tasks with or without deadlines (`Anytime`), optional NITC course tags, categories, priority flag, smart grouping (**Overdue**, **Upcoming Deadlines**, **Anytime**, **Completed**), and a subtle **Due Today** strip on Today.
- **NITC Slot System 1 & Winter 2026–27 Academic Calendar**:
  - Full 08:00–17:50 Slot 1 timetable grid (including 3-hour afternoon labs `P1`–`T1` and 90° fullscreen landscape view).
  - All **65 Instructional Days** (`29 Dec 2026` – `20 Apr 2027`), automatic **Friday-timetable swap days** (`29 Mar` & `20 Apr`), holidays, Mid-Sem/End-Sem exam blocks, Ragam '27, and custom date overrides.
  - Full edge-case engine: cross/self slot conflicts, per-slot effective start dates, Extra-to-Regular transitions, weekend expansion, and exact attendance `canMiss` / `mustAttend` margins.
- **Friends + Offline QR Share & Live Scan**: 1-tap shareable rounded-dot QR code, native CameraX + ML Kit QR scanner, live campus status (`In Class` / `Free Now`), swipeable friend weekly timetable, and **Free Together** comparison.
- **Cloud Sync & In-App Auto-Updater**: Optional Google Sign-In + Firebase Firestore sync, plus built-in GitHub Releases auto-updater (`lelouchbabu/slotone`).

## Download

Grab the latest release APK from [GitHub Releases](https://github.com/lelouchbabu/slotone/releases/latest).

## Build from Source

Requires **JDK 21** and **Android SDK (API 36)**:

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon
```

For full engineering, Firebase, and release guidelines, see [AGENTS.md](AGENTS.md).
