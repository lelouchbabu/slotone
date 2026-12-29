# SlotOne — NITC Timetable, Academic Calendar & Attendance (Android)

A minimal, light-theme-only native Android app built with **Kotlin + Jetpack Compose** for **NIT Calicut (NITC) Slot System 1** and the official **Winter Semester 2026–27 Academic Calendar**.

100% offline-first on-device storage — zero Firebase, zero Google Cloud, zero Gemini API dependencies.

## Highlights

- **Live Timetable & Fullscreen Landscape Sheet**: Interactive Fit, Scroll/Zoom, and 90° rotated fullscreen landscape views for the full 8:00–17:50 NITC Slot 1 grid with 3-hour afternoon lab blocks (`P1`–`T1`), 1-tap Present/Absent agenda controls, and local Android push alerts.
- **Official NITC Winter Semester 2026–27 Academic Calendar**:
  - All **65 Instructional Days** (`29 Dec 2026` – `20 Apr 2027`) with live progress tracking.
  - **Automatic Timetable Day-Order Swaps**: `Mon, 29 Mar 2027 (#Friday's Timetable)` and `Tue, 20 Apr 2027 (##Friday's Timetable)` automatically resolve Friday's NITC Slot 1 schedule.
  - Automatic regular-class suspension on **Holidays** (Christmas, Pongal, Republic Day, Eid-Ul-Fitr*, Good Friday, Rama Navami, Mahavir Jayanti, Bakrid*, Buddha Purnima, Muharram*), **Mid-Sem Exams** (`16–26 Feb`), **Ragam '27** (`19–21 Mar`), **Buffer Day** (`21 Apr`), and **End-Sem Exams** (`22 Apr – 5 May`).
  - **Custom Day Overrides**: Shift moon-sighting holidays, add rain holidays, or set custom weekday timetable swaps for any date, and revert to the official NITC calendar in one tap.
- **Full Edge-Case Engine**:
  - Cross-subject & intra-subject (self) NITC Slot 1 conflict detection.
  - Per-slot effective start dates (`slotEffectiveFrom`) & automatic Extra-to-Regular transition when adding a slot that already has an Extra Class in the current week.
  - Extra class duplicate blocking, 3-hour lab clash warnings, canceled-slot reuse, and weekend (Saturday/Sunday) auto-expansion.
  - Mathematically exact NITC attendance calculator (`canMiss` / `mustAttend` margins, excluding `Not Taken` and `Canceled` classes) with animated progress ring and filterable session log.

## Build & Install

The ready-to-install APK is available at:
- `SlotOne-Android.apk` (root)
- `app/build/outputs/apk/debug/app-debug.apk`

To run unit tests and rebuild from source (requires JDK 21 & Android SDK):

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```
