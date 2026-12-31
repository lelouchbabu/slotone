package com.nitc.slotone.background

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nitc.slotone.MainActivity
import com.nitc.slotone.data.CampusToolsRepository
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.data.WorkspaceRepository
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Android Quick Settings Tile displaying your live NITC class, next slot,
 * active laundry countdown, or next campus bus right in the notification shade.
 */
class SlotOneTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var openToolsOnClick: Boolean = false

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            refreshTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            action = if (openToolsOnClick) MainActivity.OPEN_TOOLS else MainActivity.OPEN_TODAY
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this,
                701,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun refreshTile() {
        val tile = qsTile ?: return
        val now = LocalDateTime.now()
        val todayIso = now.toLocalDate().toString()
        val nowMin = now.hour * 60 + now.minute

        val snapshot = runCatching { WorkspaceRepository(applicationContext).load() }.getOrNull()
        val campusRepo = CampusToolsRepository(applicationContext)
        val timer = runCatching { campusRepo.loadLaundryTimer() }.getOrNull()
        val remainingTimerMins = timer?.let {
            ((it.endEpochMillis - System.currentTimeMillis()) / 60_000L).toInt()
        }

        val activeSessions = if (snapshot != null) {
            TimetableEngine.resolveSessionsForDate(
                dateStr = todayIso,
                subjects = snapshot.subjects,
                overrides = snapshot.overrides,
                attendanceRecords = snapshot.attendance,
                calendarOverrides = snapshot.calendarOverrides,
                respectAcademicCalendar = snapshot.settings.respectAcademicCalendar,
            ).filter { it.state != SessionState.CANCELED }
        } else {
            emptyList()
        }

        val ongoing = activeSessions.firstOrNull { s ->
            val end = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).last().endMinutes
            nowMin in s.periodId.startMinutes until end
        }
        val nextUp = activeSessions.firstOrNull { it.periodId.startMinutes > nowMin }

        when {
            ongoing != null -> {
                openToolsOnClick = false
                val end = NitcSlots.getCoveredPeriods(ongoing.periodId, ongoing.spanPeriods).last().endTime
                tile.state = Tile.STATE_ACTIVE
                tile.label = NitcSlots.getShortSubjectLabel(ongoing.subject.name)
                if (Build.VERSION.SDK_INT >= 29) {
                    tile.subtitle = "${ongoing.slotCode} · until $end"
                }
            }
            nextUp != null -> {
                openToolsOnClick = false
                tile.state = Tile.STATE_ACTIVE
                tile.label = "${nextUp.periodId.startTime} · ${NitcSlots.getShortSubjectLabel(nextUp.subject.name)}"
                if (Build.VERSION.SDK_INT >= 29) {
                    val mins = nextUp.periodId.startMinutes - nowMin
                    tile.subtitle = if (mins < 60) "in ${mins}m · ${nextUp.slotCode}" else "Next · ${nextUp.slotCode}"
                }
            }
            remainingTimerMins != null && remainingTimerMins > 0 -> {
                openToolsOnClick = true
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Laundry · ${remainingTimerMins}m"
                if (Build.VERSION.SDK_INT >= 29) {
                    tile.subtitle = timer.label
                }
            }
            else -> {
                val istNow = now.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("Asia/Kolkata"))
                val prefs = runCatching { campusRepo.loadPreferences() }.getOrNull()
                val busDataset = runCatching { campusRepo.loadBundledBusDataset() }.getOrNull()
                val nextBus = if (prefs != null && busDataset != null && !CampusToolsEngine.isWeekend(istNow.toLocalDate())) {
                    CampusToolsEngine.resolveBusTrips(busDataset, prefs.busStop, istNow.hour * 60 + istNow.minute)
                        .first.firstOrNull()
                } else null

                if (nextBus != null && nextBus.minutesFromNow <= 90) {
                    openToolsOnClick = true
                    tile.state = Tile.STATE_ACTIVE
                    tile.label = "Bus ${nextBus.depart12h}"
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = "${CampusToolsEngine.shortStopLabel(nextBus.trip.from)} · ${CampusToolsEngine.formatCountdown(nextBus.minutesFromNow)}"
                    }
                } else {
                    openToolsOnClick = false
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = "SlotOne"
                    if (Build.VERSION.SDK_INT >= 29) {
                        tile.subtitle = if (snapshot?.subjects.isNullOrEmpty()) "Add courses" else "Free today"
                    }
                }
            }
        }
        tile.updateTile()
    }
}
