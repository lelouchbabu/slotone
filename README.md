# SlotOne — NITC Timetable, Tasks, Academic Calendar & Attendance (Android)

A native Android planner built with **Kotlin + Jetpack Compose** for **NIT Calicut (NITC) Slot System 1** and the official **Winter Semester 2026–27 Academic Calendar**.

## Features

- **Swipeable Daily, Weekly & Monthly Cards**: Smoothly swipe left/right across days on **Today**, weeks on **Week**, and months on **Calendar**, plus a live **Happening Now / Up Next** progress strip.
- **Tasks & Deadlines**: 1-second quick add for upcoming tasks with or without deadlines (`Anytime`), optional NITC course tags, categories, priority flag, smart grouping (**Overdue**, **Upcoming Deadlines**, **Anytime**, **Completed**), and a subtle **Due Today** strip on Today.
- **NITC Slot System 1 & Winter 2026–27 Academic Calendar**:
  - Full 08:00–17:50 Slot 1 timetable grid (including 3-hour afternoon labs `P1`–`T1` and 90° fullscreen landscape view).
  - All **65 Instructional Days** (`29 Dec 2026` – `20 Apr 2027`), automatic **Friday-timetable swap days** (`29 Mar` & `20 Apr`), holidays, Mid-Sem/End-Sem exam blocks, Ragam '27, and custom date overrides.
  - Full edge-case engine: cross/self slot conflicts, per-slot effective start dates, Extra-to-Regular transitions, weekend expansion, and exact attendance `canMiss` / `mustAttend` margins.
- **Friends + Offline QR Share & Live Scan**: 1-tap shareable rounded-dot QR code, native CameraX + ML Kit QR scanner, live campus status (`In Class` / `Free Now`), swipeable friend weekly timetable, and **Free Together** comparison.
- **Cloud Sync & In-App Auto-Updater**: Optional Google Sign-In + Firebase Firestore sync, plus built-in GitHub Releases auto-updater (`lelouchbabu/slotone`).

## Using SlotOne v2.4.0

- Choose **Settings → Appearance** to follow Android, use Light, or use Dark. This preference stays on this device.
- Add **SlotOne · Today** and **SlotOne · Tasks** from the launcher’s Widgets menu. They show the next remaining class and the earliest pending task. Tap to open the corresponding tab. Android controls the timing of periodic widget refreshes.
- In **Tasks**, tap **+** or edit a pending task. Pick a date and a time, then select **At deadline**, **15 min early**, or **1 hour early**. Reminders start off. Grant notification access for delivery. If Android offers precise alarm access, enabling it reduces delays. Completing or deleting a task cancels its reminder. No class notifications are scheduled.
- After a quick attendance mark or task addition, the confirmation offers **Undo**.

### Live timetables

1. Both people sign in. The owner opens the QR icon and selects **Enable live sharing**. Wait for the live link to appear.
2. The recipient opens **Week → Friends → Scan Friend QR** and scans the new code or pastes it. Old codes are offline copies. Scan a new live code once to follow changes.
3. The friend’s status, timetable and Free Together use the latest shared courses, effective dates, cancellations, extras and calendar adjustments. While offline the last saved schedule stays visible. **Live** indicates a server-backed subscription, not whether the owner is online.
4. Use **Stop sharing** on the device that enabled it to retire the code for all recipients. A new link requires a new scan. Previously cached copies cannot be recalled.

Only give the code to trusted people. Any signed-in person with the code can read its timetable. The sharing device publishes changes while signed in and connected, including after it reconnects. Signing out pauses updates but does not revoke the link. Firestore stores the owner ID, timestamp and schedule projection. The QR also contains the display name, branch or batch, and a basic offline course list. Tasks, private notes, attendance, cancellation reasons and instructor fields are excluded.

## Download

Grab the latest release APK from [GitHub Releases](https://github.com/lelouchbabu/slotone/releases/latest).

## Build from Source

Requires **JDK 21** and **Android SDK (API 36)**:

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon
```

For full engineering, Firebase, and release guidelines, see [AGENTS.md](AGENTS.md).
