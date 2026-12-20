package com.remoteappmanager.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.remoteappmanager.data.AdbRepository
import com.remoteappmanager.data.AppFilter
import com.remoteappmanager.data.DeviceInfo
import com.remoteappmanager.data.InstalledApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val host: String = "",
    val portText: String = "5555",
    val recentHosts: List<String> = emptyList(),
    val isConnecting: Boolean = false,
    val isLoadingApps: Boolean = false,
    val isUninstalling: Boolean = false,
    val connectedDevice: DeviceInfo? = null,
    val apps: List<InstalledApp> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: AppFilter = AppFilter.USER,
    val selectedPackages: Set<String> = emptySet(),
    val keepDataOnUninstall: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredApps: List<InstalledApp>
        get() = apps.filter { app ->
            val matchesFilter = when (selectedFilter) {
                AppFilter.ALL -> true
                AppFilter.USER -> app.type == com.remoteappmanager.data.AppType.USER
                AppFilter.SYSTEM -> app.type == com.remoteappmanager.data.AppType.SYSTEM
            }
            val query = searchQuery.trim()
            val matchesQuery = query.isEmpty() ||
                app.packageName.contains(query, ignoreCase = true) ||
                app.displayName.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AdbRepository(application)
    private val prefs = application.getSharedPreferences("remote_adb_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        MainUiState(
            host = prefs.getString(KEY_LAST_HOST, "") ?: "",
            portText = prefs.getString(KEY_LAST_PORT, "5555") ?: "5555",
            recentHosts = loadRecentHosts()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun updateHost(value: String) {
        _uiState.update { it.copy(host = value, errorMessage = null) }
    }

    fun updatePort(value: String) {
        val cleaned = value.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(portText = cleaned, errorMessage = null) }
    }

    fun selectRecentHost(hostPort: String) {
        val parts = hostPort.split(":")
        _uiState.update {
            it.copy(
                host = parts.getOrNull(0).orEmpty(),
                portText = parts.getOrNull(1) ?: "5555",
                errorMessage = null
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectFilter(filter: AppFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun toggleKeepData(keep: Boolean) {
        _uiState.update { it.copy(keepDataOnUninstall = keep) }
    }

    fun toggleSelection(packageName: String) {
        _uiState.update { state ->
            val updated = state.selectedPackages.toMutableSet()
            if (!updated.add(packageName)) updated.remove(packageName)
            state.copy(selectedPackages = updated)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPackages = emptySet()) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun connect() {
        val current = _uiState.value
        val host = current.host.trim()
        val port = current.portText.toIntOrNull()

        if (host.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter the target phone's IP address.") }
            return
        }
        if (port == null || port !in 1..65535) {
            _uiState.update { it.copy(errorMessage = "Enter a valid port (1–65535).") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null, statusMessage = null) }
            val result = repository.connect(host, port)
            result.onSuccess { info ->
                saveRecentHost(host, port)
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectedDevice = info,
                        recentHosts = loadRecentHosts(),
                        selectedPackages = emptySet(),
                        statusMessage = "Connected to ${info.model}"
                    )
                }
                refreshApps()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        errorMessage = formatConnectError(err.message)
                    )
                }
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            repository.disconnect()
            _uiState.update {
                it.copy(
                    connectedDevice = null,
                    apps = emptyList(),
                    selectedPackages = emptySet(),
                    statusMessage = "Disconnected"
                )
            }
        }
    }

    fun refreshApps() {
        if (_uiState.value.connectedDevice == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true, errorMessage = null) }
            val result = repository.listInstalledApps()
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        isLoadingApps = false,
                        apps = list,
                        selectedPackages = it.selectedPackages.intersect(list.map { a -> a.packageName }.toSet())
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingApps = false,
                        errorMessage = err.message ?: "Failed to load installed apps."
                    )
                }
            }
        }
    }

    fun uninstallSelected() {
        val current = _uiState.value
        val targets = current.apps.filter { it.packageName in current.selectedPackages }
        if (targets.isEmpty()) return
        uninstallApps(targets)
    }

    fun uninstallSingle(app: InstalledApp) {
        uninstallApps(listOf(app))
    }

    private fun uninstallApps(targets: List<InstalledApp>) {
        val keepData = _uiState.value.keepDataOnUninstall
        viewModelScope.launch {
            _uiState.update { it.copy(isUninstalling = true, errorMessage = null, statusMessage = null) }
            var successCount = 0
            val failures = mutableListOf<String>()

            for (app in targets) {
                val outcome = repository.uninstallApp(
                    packageName = app.packageName,
                    appType = app.type,
                    keepData = keepData
                )
                if (outcome.success) {
                    successCount++
                } else {
                    failures.add("${app.packageName}: ${outcome.message}")
                }
            }

            _uiState.update { state ->
                val summary = buildString {
                    append("Removed $successCount of ${targets.size}")
                    if (failures.isNotEmpty()) append(" • ${failures.size} failed")
                }
                state.copy(
                    isUninstalling = false,
                    selectedPackages = emptySet(),
                    statusMessage = summary,
                    errorMessage = failures.firstOrNull()
                )
            }
            refreshApps()
        }
    }

    private fun saveRecentHost(host: String, port: Int) {
        val entry = "$host:$port"
        val updated = (listOf(entry) + loadRecentHosts().filterNot { it == entry }).take(5)
        prefs.edit()
            .putString(KEY_LAST_HOST, host)
            .putString(KEY_LAST_PORT, port.toString())
            .putString(KEY_RECENT_HOSTS, updated.joinToString(","))
            .apply()
    }

    private fun loadRecentHosts(): List<String> {
        val raw = prefs.getString(KEY_RECENT_HOSTS, "").orEmpty()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun formatConnectError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("ECONNREFUSED", ignoreCase = true) ->
                "Connection refused. Verify ADB over TCP/IP is active on the target phone and the port matches."
            msg.contains("timeout", ignoreCase = true) ->
                "Timed out. Make sure both phones are on the same Wi-Fi network."
            msg.contains("auth", ignoreCase = true) ->
                "Authorization rejected. Approve the RSA debugging prompt on the target phone and try again."
            else -> msg.ifEmpty { "Could not connect to target phone." }
        }
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch { repository.disconnect() }
    }

    companion object {
        private const val KEY_LAST_HOST = "last_host"
        private const val KEY_LAST_PORT = "last_port"
        private const val KEY_RECENT_HOSTS = "recent_hosts"
    }
}
