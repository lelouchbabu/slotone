# SlotOne MCP Server v2.0.0 (for OpenBot & MCP Clients)

Connect your **SlotOne** Android app (NIT Calicut Slot System 1 timetable, Winter 2026–27 Academic Calendar, Attendance, Tasks, Friends, and **NITC Campus Tools**: Shuttle Bus, Hostel Mess, Live Laundry, Cravebox Vending) directly to **OpenBot** (`openbot.run`) or any MCP client.

Changes to **courses, canceled classes, extra classes, attendance, and settings** sync live with your SlotOne Android phone via Firebase Cloud Firestore (`lively-rune-t4flp` / `ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05`).

## Quick Start

```bash
cd mcp-server
npm ci
npm run build
npm test
npm start
```

- **Streamable HTTP MCP endpoint**: `http://127.0.0.1:3847/mcp`
- **Health & metrics endpoint**: `http://127.0.0.1:3847/health`
- **Setup & Google Sign-In UI**: `http://127.0.0.1:3847/setup`
- **Stdio mode** (for local process MCP configs): `node dist/src/index.js --stdio`

## Environment Variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `SLOTONE_MCP_HOST` | `127.0.0.1` | Bind address (`0.0.0.0` if accessed remotely) |
| `SLOTONE_MCP_PORT` | `3847` | HTTP port |
| `SLOTONE_MCP_TOKEN` | _(empty)_ | Optional Bearer token protecting `/mcp` and `/setup` |
| `SLOTONE_DATA_DIR` | `~/.slotone-mcp` | Local storage for `slotone_workspace_v3.json` & auth |
| `SLOTONE_CAMPUS_DATA_DIR` | `../app/src/main/assets/campus` | Optional override for NITC bus, mess & Cravebox JSON data |
| `SLOTONE_FIREBASE_REFRESH_TOKEN` | _(optional)_ | Firebase Auth refresh token (or sign in via `/setup`) |
| `GOOGLE_APPLICATION_CREDENTIALS` | _(optional)_ | Path to Firebase Service Account JSON |
| `SLOTONE_UID` | _(optional)_ | SlotOne Firebase UID (auto-detected if single user) |

## MCP Capabilities

### 46 Tools (with MCP `title` & `ToolAnnotations`)
- **Daily & Weekly Schedule (5)**: `get_today_overview`, `get_day_schedule`, `get_week_schedule` (with `loadInsights`), `get_standard_timetable`, `list_nitc_slots`
- **Courses (4)**: `list_subjects`, `add_subject`, `update_subject`, `delete_subject` (atomic cascade delete)
- **Class Overrides (5)**: `cancel_class`, `restore_class`, `add_extra_class`, `delete_extra_class`, `list_overrides`
- **Attendance (6)**: `get_attendance_summary`, `mark_attendance` (auto-resolves `periodId` when unambiguous), `mark_day_attendance` (atomic batch), `clear_attendance`, `get_attendance_log`, `simulate_attendance`
- **NITC Academic Calendar (3)**: `get_academic_calendar`, `set_calendar_override`, `remove_calendar_override`
- **Tasks & Deadlines (5)**: `list_tasks`, `get_upcoming_deadlines`, `add_task`, `update_task`, `delete_task`
- **Friends & QR (6)**: `list_friends`, `get_friend_schedule`, `add_friend_from_qr`, `remove_friend`, `find_free_together` (single or multi-friend), `export_my_qr`
- **NITC Campus Tools (8)**: `get_bus_stops`, `get_next_bus`, `get_bus_timings`, `get_mess_menu` (all 17 mess codes, per-mess rotations, Pure Veg cycles, live caterers/flags), `search_mess_menu`, `get_mess_info`, `get_laundry_status` (live RecVerse proxy with TTL cache), `get_cravebox_stock`
- **Settings, Backup & Sync (4)**: `get_settings`, `update_settings`, `get_sync_status`, `export_workspace_backup`

### 12 Static MCP Resources + 3 Resource Templates
- `slotone://today`, `slotone://week`, `slotone://timetable/standard`, `slotone://subjects`, `slotone://attendance`, `slotone://tasks`, `slotone://calendar/milestones`, `slotone://slots`, `slotone://campus/bus/stops`, `slotone://campus/mess/today`, `slotone://campus/laundry`, `slotone://sync/status`
- Templates (with URI autocompletion): `slotone://schedule/{date}`, `slotone://subject/{subjectId}`, `slotone://campus/mess/{messCode}/{date}`

### 5 MCP Prompts
- `daily-briefing`, `bunk-planner`, `weekly-planner`, `hangout-finder`, `campus-check`
