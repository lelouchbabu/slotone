# SlotOne — NITC Timetable, Tasks, Academic Calendar & Attendance (Android)

A native Android planner built with **Kotlin + Jetpack Compose** for **NIT Calicut (NITC) Slot System 1** and the official **Winter Semester 2026–27 Academic Calendar**.

## Features

- **Schedule** — Swipe through days on **Today**, weeks on **Week**, and months on **Planner → Calendar**. The clock shows the current time during a class and the start time of the next class between sessions.
- **Tasks & Deadlines**: 1-second quick add for upcoming tasks with or without deadlines (`Anytime`), optional NITC course tags, categories, priority flag, smart grouping (**Overdue**, **Upcoming Deadlines**, **Anytime**, **Completed**), and a subtle **Due Today** strip on Today.
- **NITC Slot System 1 & Winter 2026–27 Academic Calendar**:
  - Full 08:00–17:50 Slot 1 timetable grid (including 3-hour afternoon labs `P1`–`T1` and 90° fullscreen landscape view).
  - All **65 Instructional Days** (`29 Dec 2026` – `20 Apr 2027`), automatic **Friday-timetable swap days** (`29 Mar` & `20 Apr`), holidays, Mid-Sem/End-Sem exam blocks, Ragam '27, and custom date overrides.
  - Full edge-case engine: cross/self slot conflicts, per-slot effective start dates, Extra-to-Regular transitions, weekend expansion, and exact attendance `canMiss` / `mustAttend` margins.
- **Friends + Offline QR Share & Live Scan**: Shareable QR code, native CameraX + ML Kit QR scanner, live campus status (`In Class` / `Free Now`), swipeable friend weekly timetable, and **Free Together** comparison.
- **Cloud Sync & In-App Auto-Updater**: Optional Google Sign-In + Firebase Firestore sync, plus built-in GitHub Releases auto-updater (`lelouchbabu/slotone`).

## Using SlotOne

- Open **Settings → Appearance** from the toolbar or Profile to choose **System**, **Light**, or **Dark**. System follows Android by default. Your choice stays on this device.
- Tap the profile icon in the upper right to open **My QR code**, **Scan a friend’s QR code**, or **Settings**. Sign in here to sync courses and attendance. An available update also appears here.
- Use **Week → Courses → Add course** to build your timetable. Tap a course to edit its slots.
- Open the date menu on **Today** to edit the academic day or return to today. Tap a class to see its details or the attendance check or cross to change a mark.
- In **Planner → Tasks**, use the quick entry field or tap a task to edit it. The three-dot menu lets you move a task to tomorrow or remove its date. Optional reminders can be scheduled for a task with a date and time.
- In **Attendance**, tap **What if?** to try future attendance scenarios without editing your records.
- Add **Today**, **Tasks**, **Calendar**, **Campus**, or **Attendance** from the launcher’s Widgets menu. Widgets follow Android’s theme independently of your in-app choice. Android controls the timing of periodic widget refreshes.
- After a quick attendance mark or task addition, the confirmation offers **Undo**.

### Live timetables

1. Both people sign in. The owner opens **Profile → My QR code** and selects **Enable live sharing**. Wait for the live link to appear.
2. The recipient opens **Profile → Scan a friend’s QR code** and scans the new code or pastes it. Old codes are offline copies. Scan a new live code once to follow changes.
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
