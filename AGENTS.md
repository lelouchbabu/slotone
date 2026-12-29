# AGENTS.md — SlotOne Android Engineering & Context Guide

This file provides complete architectural, product, Firebase, build, and release context for AI coding agents working on **SlotOne** (`com.nitc.slotone`).

---

## 1. Product Identity & Hard User Constraints

**SlotOne** is a fast, minimal, native Android app (Kotlin + Jetpack Compose) for **NIT Calicut (NITC) Slot System 1**, the official **Winter Semester 2026–27 Academic Calendar**, **Attendance tracking**, **Tasks & Deadlines**, and **Friends QR timetable sharing**.

Follow these non-negotiable user preferences in every change:
1. **Strictly Light Theme Only**: No dark mode toggle, no dark surfaces (except crisp `#0F172A` primary ink buttons/pills). Follow the calm, airy Gallery-Light aesthetic (`#F8FAFC` canvas, `#FFFFFF` cards, `#E8EDF4` hairline borders, Nordic pastel timetable tiles).
2. **Minimal, Low-Noise UI**: Avoid cluttered multi-banner stacks, heavy box borders, redundant icons, or unnecessary features. Keep copy crisp and scannable.
3. **Zero Class Notifications**: Do **NOT** re-introduce Android push notifications, `POST_NOTIFICATIONS` permission, notification channels, test alert buttons, or schedule alert feeds. The user explicitly rejected class notifications as bloat.
4. **Zero Default Sample Data**: Fresh installs start completely empty (`WorkspaceSnapshot()`). Never pre-populate fake courses, tasks, or friends.
5. **No Gemini API**: Do not add AI/Gemini API dependencies.
6. **Exact Logo Parity**: The in-app `BrandMark` composable (`ui/components/MotionComponents.kt`) MUST match the Android launcher adaptive icon (`res/drawable/ic_launcher_foreground.xml`) 1:1 — 2×2 rounded Swiss grid with the crisp white **"1"** inside the top-left cobalt (`#2563EB`) tile.
7. **Performance First (No UI Lag / Heavy APKs)**:
   - Keep `HorizontalPager` at `beyondViewportPageCount = 0` so heavy timetable/calendar grids are not pre-composed 3× simultaneously.
   - Avoid per-item `composed { animateFloatAsState(...) }` wrappers on lists/cells (keep `bounceClick` lightweight).
   - Avoid double-composing entire screens with `AnimatedContent` on top-level tab switches.
   - Memoize (`remember`) date/calendar/session computations outside per-cell loops.
   - Ship **R8-minified, resource-shrunk release APKs** (`assembleRelease`), never unminified debug APKs.

---

## 2. Tech Stack & Version Info

- **Package / App ID**: `com.nitc.slotone`
- **Current Version**: `2.3.0` (`versionCode = 5`) — bump both `versionCode` and `versionName` in `app/build.gradle.kts` for every new release.
- **Tooling**: Kotlin `2.3.20`, AGP `9.0.1`, Gradle `9.1.0`, JVM Toolchain `21`, Compose BOM `2026.03.01`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`.
- **Key Libraries** (`gradle/libs.versions.toml`):
  - Jetpack Compose + Material 3 + `material-icons-extended` (R8 strips unused icons in release builds)
  - `kotlinx-serialization-json` (local persistence, QR codec, GitHub Releases JSON)
  - Firebase BOM `34.10.0` (`firebase-auth`, `firebase-firestore`) + Android Credential Manager (`androidx.credentials`, `googleid`)
  - `zxing-core` (QR generation), `androidx.camera` (CameraX) + `com.google.mlkit:barcode-scanning` (live QR scan)

---

## 3. Repository & Architecture Map

```
c:\Users\kames\Documents\SlotOne\
├── AGENTS.md                           # This context file
├── README.md                           # Project overview
├── app/
│   ├── build.gradle.kts                # App config, versionCode/Name, R8 release signing
│   ├── proguard-rules.pro              # R8 keep rules for kotlinx.serialization, models, Firebase/Credentials
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     # INTERNET, ACCESS_NETWORK_STATE, CAMERA, REQUEST_INSTALL_PACKAGES, FileProvider
│       │   ├── res/
│       │   │   ├── drawable/ic_launcher_foreground.xml   # 108dp vector adaptive icon ("1" badge in safe zone 34..74)
│       │   │   ├── drawable/ic_launcher_background.xml   # Pure white #FFFFFF
│       │   │   └── xml/file_paths.xml                    # FileProvider cache-path "updates/" for APK installer
│       │   └── kotlin/com/nitc/slotone/
│       │       ├── MainActivity.kt                       # Edge-to-edge light status/nav bars entry point
│       │       ├── model/TimetableModels.kt              # All @Serializable models (Subject, Override, Attendance, AcademicDay, FriendProfile, StudentTask, WorkspaceSnapshot)
│       │       ├── data/
│       │       │   ├── NitcSlots.kt                      # Official NITC Slot System 1 definitions (A1-E1, A1+-F+, F/G/H, P1-T1, PA1-TB1) + short label generator
│       │       │   ├── NitcAcademicCalendar.kt           # Official NITC Winter 2026-27 calendar (65 instructional days, holidays, exams, Ragam, Fri-TT swaps, overrides)
│       │       │   ├── WorkspaceRepository.kt            # Atomic local JSON persistence (`files/slotone_workspace_v3.json`)
│       │       │   ├── FirebaseCloudSync.kt              # Google Credential Manager + Firebase Auth + Firestore real-time sync
│       │       │   ├── FriendQrCodec.kt                  # Offline deflated Base64URL QR codec (`slotone://friend/v1?d=...`)
│       │       │   ├── AppUpdater.kt                     # GitHub Releases (`lelouchbabu/slotone`) checker, APK downloader, FileProvider installer
│       │       │   └── SeedData.kt                       # Legacy optional sample builder (unused on fresh install)
│       │       ├── engine/TimetableEngine.kt             # Pure schedule resolution, conflict detection, extra-to-regular transitions, attendance math
│       │       ├── viewmodel/SlotOneViewModel.kt         # Single StateFlow (`SlotOneUiState`), CRUD for subjects/overrides/attendance/calendar/friends/tasks + updater
│       │       └── ui/
│       │           ├── SlotOneApp.kt                     # Top bar (BrandMark, Update pill, 1-tap QR Hub, Google avatar/Sign in, Tune Settings), 5-tab router, modal sheets
│       │           ├── theme/Theme.kt                    # Light-only Nordic palette (`SlotOneColors`, `SubjectColorId.palette()`, `AcademicDayKind.tone()`)
│       │           ├── components/
│       │           │   ├── MotionComponents.kt           # BrandMark (with "1"), SurfaceCard, StatusPill, FloatingBottomDock (5 tabs), AnimatedToastOverlay
│       │           │   ├── TimetableGridSheet.kt         # Live & Standard 5x9 NITC Slot 1 grid + 90-deg fullscreen landscape dialog
│       │           │   └── QrComponents.kt               # MinimalQrCode (ZXing rounded Canvas) + LiveQrScannerDialog (CameraX + ML Kit + torch + paste)
│       │           ├── screens/
│       │           │   ├── TodayScreen.kt                # Swipeable daily HorizontalPager, 7-day scrubber, Live "Now / Up Next" hero, 1-tap attendance, Due Today tasks strip
│       │           │   ├── TasksScreen.kt                # 1-sec quick-add undated tasks, filter pills, Overdue/Upcoming/Anytime/Done sections, TaskEditorSheet
│       │           │   ├── TimetableScreen.kt            # 3-way switch (`Week | Slot 1 | Friends`), swipeable weekly HorizontalPager, courses list, Friends live status
│       │           │   ├── CalendarScreen.kt             # Swipeable 8-month HorizontalPager (Dec 2026-Jul 2027), selected day + task deadlines, official milestones
│       │           │   └── AttendanceScreen.kt           # Animated attendance ring, per-subject canMiss/mustAttend margins, filterable session log
│       │           └── sheets/
│       │               ├── SlotOneSheets.kt              # ClassActionSheet, SubjectEditorSheet, ExtraClassSheet, CalendarDayOverrideSheet, SettingsSheet
│       │               └── FriendsAndUpdateSheets.kt     # MyQrShareSheet (with Scan Friend shortcut), FriendTimetableSheet (swipeable weeks + Free Together), AppUpdateSheet
│       └── test/kotlin/com/nitc/slotone/
│           └── TimetableEngineTest.kt                    # Unit tests for Slot 1, conflicts, transitions, NITC calendar, swaps, attendance, QR codec, semver, tasks
```

---

## 4. Core Domain Rules & Invariants (Do Not Break)

### NITC Slot System 1 (`NitcSlots.kt` & `TimetableEngine.kt`)
- **Periods**: Morning `P1`–`P5` (`08:00–12:50`), Lunch (`12:50–14:00`), Afternoon `P7`–`P10` (`14:00–17:50`).
- **Electives (`F`, `F+`, `G`, `H`)**: Positioned in `P1` (08:00) and `P10` (17:00) so they have **zero clashes** with 3-hour afternoon labs (`P1`–`T1`, spanning `P7..P9`).
- **Edge Cases Covered**:
  - Cross-subject & intra-subject (self) slot conflicts (e.g., `P1` clashes with `PA1`/`PB1`).
  - Per-slot effective start dates (`slotEffectiveFrom`) & automatic Extra-to-Regular week transition when adding a slot that already has an Extra class in the current week.
  - Extra class duplicate blocking, 3-hour lab clash warnings, canceled-slot reuse, and weekend (Sat/Sun) auto-expansion.
  - Exact attendance math: `conducted = present + absent` (excludes `NOT_TAKEN` and `CANCELED`), computing `canMiss` and `mustAttend` against per-subject/global target.

### Official NITC Winter Semester 2026–27 Academic Calendar (`NitcAcademicCalendar.kt`)
- **65 Instructional Days**: `2026-12-29` (Day 1) through `2027-04-20` (Day 65). Note: `2027-01-01` IS an instructional day (Day 4).
- **Automatic Day-Order Timetable Swaps**:
  - `2027-03-29` (Mon) → follows **Friday's Timetable** (`#Friday's Timetable`).
  - `2027-04-20` (Tue) → follows **Friday's Timetable** (`##Friday's Timetable`).
- **Regular-Class Suspension**: Holidays (Pongal Jan 15, Republic Day Jan 26, Eid-Ul-Fitr* Mar 10, Good Friday Mar 26, Rama Navami Apr 15, Mahavir Jayanti Apr 19, etc.), Mid-Sem (`Feb 16–26`), Ragam '27 (`Mar 19–21`), Buffer Day (`Apr 21`), End-Sem (`Apr 22–May 5`). Extra classes added explicitly on these dates still render.
- **Custom Day Overrides**: Users can edit any date (e.g., moon-sighting holiday shift, rain holiday, custom weekday swap) and revert cleanly.

---

## 5. Firebase Cloud Sync Contract (`FirebaseCloudSync.kt`)

SlotOne connects to the user's existing Firebase project (`lively-rune-t4flp`, initialized programmatically via `FirebaseOptions` — no `google-services.json` required):
- **Project ID**: `lively-rune-t4flp`
- **Android App ID**: `1:991698264853:android:d59095922356d26b493f1c`
- **Named Firestore Database**: `ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05` (NOT `(default)`!)
- **Registered Debug Signing Certificate** (used for both debug & release builds!):
  - SHA-1: `CE:5E:ED:80:DF:69:97:25:94:CE:FB:F0:3F:B2:BA:77:64:D5:15:7A`
  - SHA-256: `CA:E9:32:26:85:FA:86:ED:17:20:FE:6F:E9:2B:88:85:6F:B6:E8:0E:35:DE:A4:8C:31:5D:F2:0A:8D:69:68:B0`

### CRITICAL Firestore Security Rules Constraints
The deployed rules in `lively-rune-t4flp` are **strict**:
1. Every subcollection query (`subjects`, `overrides`, `attendance`) **MUST** include `.whereEqualTo("ownerId", uid)` or Firestore will reject with `PERMISSION_DENIED`.
2. `users/{uid}` settings writes **MUST** match the exact `hasOnly(...)` schema: `uid`, `targetAttendance`, `notificationsEnabled` (send `false`), `theme` (`"light"`), `semesterName`, `updatedAt` (`FieldValue.serverTimestamp()`).
3. `createdAt` / `updatedAt` fields are Firestore `Timestamp`s (write with `FieldValue.serverTimestamp()`, read safely via `readTimestampIso`).
4. **Local-Only Collections**: Default-deny rules block new subcollections. Therefore `tasks`, `friends`, and `calendarOverrides` are persisted **locally only** in `files/slotone_workspace_v3.json` via `WorkspaceRepository` (making Tasks & Friends 100% offline-capable).

---

## 6. In-App Auto-Updater & GitHub Releases (`AppUpdater.kt`)

- **Target Repo**: `https://github.com/lelouchbabu/slotone` (`REPO_OWNER = "lelouchbabu"`, `REPO_NAME = "slotone"`).
- **Update Flow**:
  1. Checks `https://api.github.com/repos/lelouchbabu/slotone/releases/latest` silently on app start and manually from **Settings → App Updates**.
  2. Compares `tag_name` against `BuildConfig.VERSION_NAME` using `AppUpdater.isNewerVersion(...)`.
  3. Streams the first `.apk` asset into `cacheDir/updates/` with live progress, then launches Android's package installer via `FileProvider` (`${applicationId}.fileprovider`).
- **CRITICAL Signing Rule**: `buildTypes.release` uses `signingConfig = signingConfigs.getByName("debug")` so new R8-minified releases install **directly in-place** over previously installed versions (`v2.2.0`, `v2.3.0`, etc.) without requiring uninstall or data loss. Do NOT switch the signing key unless the user explicitly agrees to uninstall & reinstall.

---

## 7. Build, Test & Release Commands (Windows PowerShell 5.1)

> **Environment Note**: Default `java` on PATH may be JDK 8. Always set `JAVA_HOME` to JDK 21 and `ANDROID_HOME` before running Gradle. In Windows PowerShell 5.1, use `;` (not `&&`).

### Run Unit Tests & Build R8-Optimized Release APK
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"
$env:ANDROID_HOME = "C:\Users\kames\AppData\Local\Android\Sdk"
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon
```
Output APK: `app\build\outputs\apk\release\app-release.apk` (~25.8 MB). Copy to `SlotOne-vX.Y.Z.apk` and `SlotOne-Android.apk` (both are gitignored so APKs are never committed as git blobs).

### Verify R8 Release APK on Emulator (`slotone_pixel`) or Connected Phone
Always verify R8 builds on Android (`adb install -r`, launch `com.nitc.slotone/.MainActivity`, check `adb logcat -d -s AndroidRuntime:E` for zero crashes, and visually inspect screenshots):
- Emulator AVD `slotone_pixel` (Android 34 x86_64) is pre-created; launch with `-gpu host` (fast hardware acceleration; avoid `swiftshader_indirect`).
- Pull screenshots cleanly using `adb shell screencap -p /sdcard/shot.png; adb pull /sdcard/shot.png <dest>` (avoid PowerShell `>` redirection on binary PNGs).

### Publish New Release to `lelouchbabu/slotone`
Confirm `gh auth status` has `lelouchbabu` active (`gh auth switch --user lelouchbabu` if needed):
```powershell
git add -A
git commit -m "SlotOne vX.Y.Z: <summary>"
git push origin main
gh release create vX.Y.Z "SlotOne-vX.Y.Z.apk" --repo lelouchbabu/slotone --title "SlotOne vX.Y.Z" --notes "<release notes>"
```

---

## 8. Known Gotchas

- **Material Icons casing**: Always use capitalized `Icons.Rounded.*` and `Icons.AutoMirrored.Rounded.*` (never lowercase `Icons.rounded`).
- **R8 & `kotlinx.serialization`**: Any new `@Serializable` DTOs outside `com.nitc.slotone.model` (e.g., nested private DTOs in `data/`) MUST have a `-keep` entry in `app/proguard-rules.pro`.
- **Canvas clipping**: Any custom `Canvas` drawing hatches/overlays inside timetable cells needs `.clipToBounds()` to prevent bleeding into neighboring cells.
- **No APKs in Git**: `.gitignore` excludes `*.apk`, `build/`, `app/build/`, `.gradle/`, `.kotlin/`, `local.properties`. Always distribute APKs exclusively via GitHub Releases.
