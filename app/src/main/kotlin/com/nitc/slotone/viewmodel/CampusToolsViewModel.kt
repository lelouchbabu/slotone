package com.nitc.slotone.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.engine.CraveboxStock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.nitc.slotone.data.CampusToolPreferences
import com.nitc.slotone.data.CampusToolsRepository
import com.nitc.slotone.model.BusDataset
import com.nitc.slotone.model.CampusHealthResponse
import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.model.LaundryStatusResponse
import com.nitc.slotone.model.LaundryTimerState
import com.nitc.slotone.model.MessAlternative
import com.nitc.slotone.model.MessCaterer
import com.nitc.slotone.model.MessFoodFlag
import com.nitc.slotone.model.MessMenuDataset
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CampusToolTab(val label: String) {
    BUS("Bus"),
    MESS("Mess"),
    LAUNDRY("Laundry"),
    CRAVEBOX("Cravebox"),
    CAMPUS("Campus"),
}

data class CampusToolsUiState(
    val assetsLoaded: Boolean = false,
    val activeTool: CampusToolTab = CampusToolTab.BUS,
    val selectedBusStop: String = CampusToolPreferences.DEFAULT_BUS_STOP,
    val selectedMessCode: String = CampusToolPreferences.DEFAULT_MESS_CODE,
    val selectedCraveboxId: String = CampusToolPreferences.DEFAULT_CRAVEBOX_ID,
    val selectedLaundryLocation: String = CampusToolPreferences.DEFAULT_LAUNDRY_LOCATION,
    val favoriteMessDishes: Set<String> = emptySet(),
    val busDataset: BusDataset = BusDataset(),
    val messDataset: MessMenuDataset = MessMenuDataset(),
    val messCaterers: Map<String, MessCaterer> = emptyMap(),
    val messFlags: List<MessFoodFlag> = emptyList(),
    val messAlternatives: List<MessAlternative> = emptyList(),
    val messLiveLoaded: Boolean = false,
    val laundryStatus: LaundryStatusResponse? = null,
    val laundryLoading: Boolean = false,
    val laundryError: String? = null,
    val laundryTimer: LaundryTimerState? = null,
    val craveboxMachines: List<CraveboxMachine> = emptyList(),
    val craveboxInventories: Map<String, CraveboxInventoryResponse> = emptyMap(),
    val stockLoaded: Boolean = false,
    val checkingPin: String? = null,
    val failedPin: String? = null,
    val healthTesting: Boolean = false,
    val healthResult: CampusHealthResponse? = null,
    val healthError: String? = null,
)

class CampusToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = CampusToolsRepository(application.applicationContext)

    private val initialPrefs = repo.loadPreferences()
    private val initialTab = CampusToolTab.entries.firstOrNull { it.name == initialPrefs.activeTool }
        ?: CampusToolTab.BUS

    private val _state = MutableStateFlow(
        CampusToolsUiState(
            activeTool = initialTab,
            selectedBusStop = initialPrefs.busStop,
            selectedMessCode = initialPrefs.messCode,
            selectedCraveboxId = initialPrefs.craveboxId,
            selectedLaundryLocation = initialPrefs.laundryLocation,
            favoriteMessDishes = repo.loadFavoriteMessDishes(),
        ),
    )
    val state: StateFlow<CampusToolsUiState> = _state.asStateFlow()

    private var activeBaseUrl: String = ""
    private var stockRequested = false
    private var hasSyncedBase: Boolean = false
    private var hasMigratedLegacyPrefs: Boolean = false

    init {
        viewModelScope.launch {
            val busDeferred = async { runCatching { repo.loadBundledBusDataset() }.getOrDefault(BusDataset()) }
            val messDeferred = async { runCatching { repo.loadBundledMessDataset() }.getOrDefault(MessMenuDataset()) }
            val craveDeferred = async { runCatching { repo.loadBundledCraveboxMachines().machines }.getOrDefault(emptyList()) }
            repo.clearCraveboxTokens()
            val timer = repo.loadLaundryTimer()

            _state.update {
                it.copy(
                    assetsLoaded = true,
                    busDataset = busDeferred.await(),
                    messDataset = messDeferred.await(),
                    craveboxMachines = craveDeferred.await(),
                    laundryTimer = timer,
                )
            }
            if (_state.value.activeTool == CampusToolTab.CRAVEBOX) {
                ensureCraveboxStockLoaded()
            }
        }
    }

    fun syncLegacyPreferences(
        busStop: String,
        messCode: String,
        craveboxId: String,
        laundryLocation: String,
    ) {
        if (hasMigratedLegacyPrefs) return
        hasMigratedLegacyPrefs = true
        val migrated = repo.migratePreferencesIfUnset(
            busStop = busStop,
            messCode = messCode,
            craveboxId = craveboxId,
            laundryLocation = laundryLocation,
        )
        _state.update {
            it.copy(
                selectedBusStop = migrated.busStop,
                selectedMessCode = migrated.messCode,
                selectedCraveboxId = migrated.craveboxId,
                selectedLaundryLocation = migrated.laundryLocation,
            )
        }
    }

    fun selectBusStop(stop: String) {
        val clean = stop.trim()
        if (clean.isEmpty()) return
        repo.saveBusStop(clean)
        _state.update { it.copy(selectedBusStop = clean) }
    }

    fun selectMessCode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        repo.saveMessCode(clean)
        _state.update { it.copy(selectedMessCode = clean) }
    }

    fun selectCraveboxMachine(machineId: String) {
        val clean = machineId.trim()
        if (clean.isEmpty()) return
        repo.saveCraveboxId(clean)
        _state.update { it.copy(selectedCraveboxId = clean) }
    }

    fun selectLaundryLocation(location: String) {
        val clean = location.trim().ifEmpty { CampusToolPreferences.DEFAULT_LAUNDRY_LOCATION }
        repo.saveLaundryLocation(clean)
        _state.update { it.copy(selectedLaundryLocation = clean) }
    }

    fun toggleFavoriteDish(rawDish: String) {
        val key = CampusToolsEngine.normalizeDishKey(rawDish)
        if (key.isEmpty()) return
        val current = _state.value.favoriteMessDishes
        val next = if (key in current) current - key else current + key
        repo.saveFavoriteMessDishes(next)
        _state.update { it.copy(favoriteMessDishes = next) }
    }

    fun updateMachinePin(id: String, pin: String) {
        if (CampusToolsEngine.machineUrl(pin) == null) return
        repo.saveMachinePin(id, pin)
        _state.update { state ->
            state.copy(craveboxMachines = state.craveboxMachines.map { if (it.id == id) it.copy(vpin = pin) else it })
        }
    }

    private fun ensureCraveboxStockLoaded() {
        if (stockRequested) return
        stockRequested = true
        viewModelScope.launch {
            val snapshots = runCatching { repo.loadStockSnapshots() }.getOrDefault(emptyMap())
            _state.update { it.copy(craveboxInventories = snapshots, stockLoaded = true) }
        }
    }

    fun selectTool(tool: CampusToolTab) {
        repo.saveActiveTool(tool.name)
        _state.update { it.copy(activeTool = tool) }
        if (tool == CampusToolTab.CRAVEBOX) {
            ensureCraveboxStockLoaded()
        }
    }

    // The caller owns the lifecycle. Switching pins or leaving Cravebox cancels the reader.
    suspend fun watchStock(machine: CraveboxMachine, force: Boolean) {
        val pin = machine.vpin ?: return
        val previous = state.value.craveboxInventories[pin]
        if (!force) delay(CraveboxStock.nextCheckMs(previous?.fetchedAt))
        while (currentCoroutineContext().isActive) {
            _state.update { it.copy(checkingPin = pin, failedPin = null) }
            try {
                val result = try {
                    repo.refreshStock(machine)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    null
                }
                currentCoroutineContext().ensureActive()
                if (result != null) {
                    _state.update { it.copy(craveboxInventories = it.craveboxInventories + (pin to result)) }
                    repo.cacheStock(state.value.craveboxInventories)
                } else {
                    _state.update { it.copy(failedPin = pin) }
                }
            } finally {
                _state.update { if (it.checkingPin == pin) it.copy(checkingPin = null) else it }
            }
            delay(CraveboxStock.INTERVAL_MS)
        }
    }

    fun onApiBaseUrlChanged(baseUrl: String) {
        val normalized = CampusToolsRepository.normalizeBaseUrl(baseUrl).orEmpty()
        val baseChanged = !hasSyncedBase || normalized != activeBaseUrl
        activeBaseUrl = normalized
        if (baseChanged) {
            hasSyncedBase = true
            _state.update {
                it.copy(
                    messCaterers = emptyMap(),
                    messFlags = emptyList(),
                    messAlternatives = emptyList(),
                    messLiveLoaded = false,
                    laundryStatus = null,
                    laundryError = null,
                    healthResult = null,
                    healthError = null,
                )
            }
            refreshMessLive(normalized)
            refreshLaundry(normalized, fresh = false)
        }
    }

    fun testConnection(rawUrl: String) {
        val normalized = CampusToolsRepository.normalizeBaseUrl(rawUrl)
        if (normalized == null) {
            _state.update { it.copy(healthTesting = false, healthResult = null, healthError = "Enter a valid http:// or https:// URL.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(healthTesting = true, healthResult = null, healthError = null) }
            repo.checkHealth(normalized).fold(
                onSuccess = { health ->
                    _state.update { it.copy(healthTesting = false, healthResult = health, healthError = null) }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            healthTesting = false,
                            healthResult = null,
                            healthError = err.message ?: "Could not reach server.",
                        )
                    }
                },
            )
        }
    }

    fun clearHealthFeedback() {
        _state.update { it.copy(healthResult = null, healthError = null) }
    }

    fun refreshMessLive(baseUrl: String) {
        val base = CampusToolsRepository.normalizeBaseUrl(baseUrl).orEmpty()
        viewModelScope.launch {
            val caterersJob = async { repo.fetchMessCaterers(base).getOrNull() }
            val flagsJob = async { repo.fetchMessFlags(base).getOrNull() }
            val altJob = async { repo.fetchMessAlternatives(base).getOrNull() }

            val caterers = caterersJob.await()?.messes.orEmpty().associateBy { it.messCode }
            val flags = flagsJob.await()?.flags.orEmpty()
            val alts = altJob.await()?.alternatives.orEmpty().filter { it.active }

            if (caterers.isNotEmpty() || flags.isNotEmpty() || alts.isNotEmpty()) {
                _state.update {
                    it.copy(
                        messCaterers = if (caterers.isNotEmpty()) caterers else it.messCaterers,
                        messFlags = flags,
                        messAlternatives = alts,
                        messLiveLoaded = true,
                    )
                }
            }
        }
    }

    fun refreshLaundry(baseUrl: String, fresh: Boolean = true) {
        val base = CampusToolsRepository.normalizeBaseUrl(baseUrl).orEmpty()
        viewModelScope.launch {
            _state.update { it.copy(laundryLoading = true, laundryError = null) }
            repo.fetchLaundryStatus(base, fresh = fresh).fold(
                onSuccess = { status ->
                    _state.update {
                        it.copy(
                            laundryStatus = status,
                            laundryLoading = false,
                            laundryError = null,
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            laundryLoading = false,
                            laundryError = err.message ?: "Could not load laundry status.",
                        )
                    }
                },
            )
        }
    }

    fun startLaundryTimer(label: String, durationMinutes: Int) {
        val timer = LaundryTimerState(
            label = label,
            durationMinutes = durationMinutes,
            endEpochMillis = System.currentTimeMillis() + durationMinutes * 60_000L,
        )
        repo.saveLaundryTimer(timer)
        _state.update { it.copy(laundryTimer = timer) }
    }

    fun extendLaundryTimer(extraMinutes: Int = 5) {
        val current = _state.value.laundryTimer ?: return
        val baseEnd = maxOf(current.endEpochMillis, System.currentTimeMillis())
        val updated = current.copy(
            durationMinutes = current.durationMinutes + extraMinutes,
            endEpochMillis = baseEnd + extraMinutes * 60_000L,
        )
        repo.saveLaundryTimer(updated)
        _state.update { it.copy(laundryTimer = updated) }
    }

    fun clearLaundryTimer() {
        repo.saveLaundryTimer(null)
        _state.update { it.copy(laundryTimer = null) }
    }
}
