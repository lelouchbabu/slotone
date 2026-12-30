package com.nitc.slotone.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nitc.slotone.data.CampusApiException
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
}

data class CampusToolsUiState(
    val assetsLoaded: Boolean = false,
    val activeTool: CampusToolTab = CampusToolTab.BUS,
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
    val craveboxLoadingMachine: String? = null,
    val craveboxErrorCode: String? = null,
    val craveboxErrorMessage: String? = null,
    val healthTesting: Boolean = false,
    val healthResult: CampusHealthResponse? = null,
    val healthError: String? = null,
)

class CampusToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = CampusToolsRepository(application.applicationContext)

    private val _state = MutableStateFlow(CampusToolsUiState())
    val state: StateFlow<CampusToolsUiState> = _state.asStateFlow()

    private var activeBaseUrl: String = ""
    private var activeCraveboxId: String = DEFAULT_CRAVEBOX_ID
    private var hasSyncedBase: Boolean = false

    init {
        viewModelScope.launch {
            val busDeferred = async { runCatching { repo.loadBundledBusDataset() }.getOrDefault(BusDataset()) }
            val messDeferred = async { runCatching { repo.loadBundledMessDataset() }.getOrDefault(MessMenuDataset()) }
            val craveDeferred = async { runCatching { repo.loadBundledCraveboxMachines().machines }.getOrDefault(emptyList()) }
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

            // Live out of the box: bundled schedules + direct RecVerse refresh, zero user setup.
            activeBaseUrl = ""
            activeCraveboxId = DEFAULT_CRAVEBOX_ID
            hasSyncedBase = true
            refreshMessLive("")
            refreshLaundry("", fresh = false)
            if (repo.hasCraveboxTokens()) {
                refreshCraveboxInventory("", DEFAULT_CRAVEBOX_ID, fresh = false)
            }
        }
    }

    fun selectTool(tool: CampusToolTab) {
        _state.update { it.copy(activeTool = tool) }
    }

    fun onApiBaseUrlChanged(baseUrl: String, selectedCraveboxId: String) {
        val normalized = CampusToolsRepository.normalizeBaseUrl(baseUrl).orEmpty()
        val effectiveMachine = selectedCraveboxId.ifBlank { DEFAULT_CRAVEBOX_ID }
        val baseChanged = !hasSyncedBase || normalized != activeBaseUrl
        val machineChanged = effectiveMachine != activeCraveboxId
        activeBaseUrl = normalized
        activeCraveboxId = effectiveMachine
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
                    craveboxInventories = emptyMap(),
                    craveboxErrorCode = null,
                    craveboxErrorMessage = null,
                    healthResult = null,
                    healthError = null,
                )
            }
            refreshMessLive(normalized)
            refreshLaundry(normalized, fresh = false)
        }
        if (baseChanged || machineChanged) {
            refreshCraveboxInventory(normalized, effectiveMachine, fresh = false)
        }
    }

    fun onCraveboxTokensCaptured(idToken: String, appCheckToken: String) {
        repo.saveCraveboxTokens(idToken, appCheckToken)
        refreshCraveboxInventory(activeBaseUrl, activeCraveboxId, fresh = true)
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

    fun refreshCraveboxInventory(baseUrl: String, machineId: String, fresh: Boolean = false) {
        val base = CampusToolsRepository.normalizeBaseUrl(baseUrl).orEmpty()
        val effectiveMachine = machineId.ifBlank { DEFAULT_CRAVEBOX_ID }
        activeCraveboxId = effectiveMachine
        viewModelScope.launch {
            _state.update {
                it.copy(
                    craveboxLoadingMachine = effectiveMachine,
                    craveboxErrorCode = null,
                    craveboxErrorMessage = null,
                )
            }
            repo.fetchCraveboxInventory(base, effectiveMachine, fresh = fresh).fold(
                onSuccess = { inv ->
                    _state.update {
                        it.copy(
                            craveboxInventories = it.craveboxInventories + (effectiveMachine to inv),
                            craveboxLoadingMachine = null,
                            craveboxErrorCode = null,
                            craveboxErrorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    val apiErr = err as? CampusApiException
                    _state.update {
                        it.copy(
                            craveboxLoadingMachine = null,
                            craveboxErrorCode = apiErr?.errorCode ?: "NETWORK_ERROR",
                            craveboxErrorMessage = apiErr?.message ?: (err.message ?: "Could not reach Cravebox."),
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

    fun clearLaundryTimer() {
        repo.saveLaundryTimer(null)
        _state.update { it.copy(laundryTimer = null) }
    }

    companion object {
        private const val DEFAULT_CRAVEBOX_ID = "mbh2"
    }
}
