# SlotOne MCP Server (for OpenBot & MCP Clients)

Connect your **SlotOne** Android app (NIT Calicut Slot System 1 timetable, Winter 2026–27 Academic Calendar, Attendance, Tasks, and Friends) directly to **OpenBot** (`openbot.run`) or any MCP client.

Changes to **courses, canceled classes, extra classes, attendance, and settings** sync live with your SlotOne Android phone via Firebase Cloud Firestore (`lively-rune-t4flp` / `ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05`).

## Quick Start

```bash
cd mcp-server
npm install
npm run build
npm start
```

- **Streamable HTTP MCP endpoint**: `http://127.0.0.1:3847/mcp`
- **Setup & Google Sign-In UI**: `http://127.0.0.1:3847/setup`
- **Health check**: `http://127.0.0.1:3847/health`
- **Stdio mode** (for local process MCP configs): `node dist/src/index.js --stdio`

## Environment Variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `SLOTONE_MCP_HOST` | `127.0.0.1` | Bind address (`0.0.0.0` if accessed remotely) |
| `SLOTONE_MCP_PORT` | `3847` | HTTP port |
| `SLOTONE_MCP_TOKEN` | _(empty)_ | Optional Bearer token protecting `/mcp` and `/setup` |
| `SLOTONE_DATA_DIR` | `~/.slotone-mcp` | Local storage for `slotone_workspace_v3.json` & auth |
| `SLOTONE_FIREBASE_REFRESH_TOKEN` | _(optional)_ | Firebase Auth refresh token (or sign in via `/setup`) |
| `GOOGLE_APPLICATION_CREDENTIALS` | _(optional)_ | Path to Firebase Service Account JSON |
| `SLOTONE_UID` | _(optional)_ | SlotOne Firebase UID (auto-detected if single user) |

## Included MCP Tools (26 tools)

- **Daily & Weekly Schedule**: `get_today_overview`, `get_day_schedule`, `get_week_schedule`, `get_standard_timetable`, `list_nitc_slots`
- **Courses**: `list_subjects`, `add_subject`, `update_subject`, `delete_subject`
- **Class Overrides**: `cancel_class`, `restore_class`, `add_extra_class`, `delete_extra_class`, `list_overrides`
- **Attendance**: `get_attendance_summary`, `mark_attendance`, `clear_attendance`, `get_attendance_log`, `simulate_attendance`
- **NITC Academic Calendar**: `get_academic_calendar`, `set_calendar_override`, `remove_calendar_override`
- **Tasks & Deadlines**: `list_tasks`, `add_task`, `update_task`, `delete_task`
- **Friends & QR**: `list_friends`, `add_friend_from_qr`, `remove_friend`, `find_free_together`, `export_my_qr`
- **Settings & Cloud Sync**: `get_settings`, `update_settings`, `get_sync_status`
