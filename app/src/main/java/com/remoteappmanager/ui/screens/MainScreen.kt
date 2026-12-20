package com.remoteappmanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remoteappmanager.data.AppFilter
import com.remoteappmanager.data.AppType
import com.remoteappmanager.data.InstalledApp
import com.remoteappmanager.ui.MainUiState
import com.remoteappmanager.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingUninstall by remember { mutableStateOf<List<InstalledApp>?>(null) }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val message = state.errorMessage ?: state.statusMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (state.connectedDevice == null) "Remote App Manager" else state.connectedDevice!!.model,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        state.connectedDevice?.let { dev ->
                            Text(
                                text = "Android ${dev.androidVersion} • ${dev.host}:${dev.port}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (state.connectedDevice != null) {
                        IconButton(onClick = { viewModel.refreshApps() }, enabled = !state.isLoadingApps) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh apps")
                        }
                        IconButton(onClick = { viewModel.disconnect() }) {
                            Icon(Icons.Default.LinkOff, contentDescription = "Disconnect")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.connectedDevice != null && state.selectedPackages.isNotEmpty()) {
                BatchUninstallBar(
                    selectedCount = state.selectedPackages.size,
                    isUninstalling = state.isUninstalling,
                    onClear = { viewModel.clearSelection() },
                    onUninstall = {
                        pendingUninstall = state.apps.filter { it.packageName in state.selectedPackages }
                    }
                )
            }
        }
    ) { padding ->
        if (state.connectedDevice == null) {
            ConnectionPane(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onHostChange = viewModel::updateHost,
                onPortChange = viewModel::updatePort,
                onSelectRecent = viewModel::selectRecentHost,
                onConnect = viewModel::connect
            )
        } else {
            AppManagerPane(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onSearchChange = viewModel::updateSearchQuery,
                onFilterChange = viewModel::selectFilter,
                onKeepDataToggle = viewModel::toggleKeepData,
                onToggleSelect = viewModel::toggleSelection,
                onUninstallSingle = { app -> pendingUninstall = listOf(app) }
            )
        }
    }

    pendingUninstall?.let { targets ->
        ConfirmUninstallDialog(
            targets = targets,
            keepData = state.keepDataOnUninstall,
            onDismiss = { pendingUninstall = null },
            onConfirm = {
                pendingUninstall = null
                if (targets.size == 1) {
                    viewModel.uninstallSingle(targets.first())
                } else {
                    viewModel.uninstallSelected()
                }
            }
        )
    }
}

@Composable
private fun ConnectionPane(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onSelectRecent: (String) -> Unit,
    onConnect: () -> Unit
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Connect via ADB over Wi-Fi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = state.host,
                    onValueChange = onHostChange,
                    label = { Text("Target Phone IP Address") },
                    placeholder = { Text("e.g. 192.168.1.42") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.portText,
                    onValueChange = onPortChange,
                    label = { Text("Port") },
                    placeholder = { Text("5555") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = onConnect,
                    enabled = !state.isConnecting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting...")
                    } else {
                        Text("Connect to Phone")
                    }
                }
            }
        }

        if (state.recentHosts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Recent devices",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.recentHosts.take(3).forEach { entry ->
                        AssistChip(
                            onClick = { onSelectRecent(entry) },
                            label = { Text(entry) }
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "One-time setup on the target Android phone",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "1. Enable Developer Options & USB Debugging.\n" +
                        "2. Enable ADB over TCP/IP (from a computer run: adb tcpip 5555).\n" +
                        "3. Put both phones on the same Wi-Fi network.\n" +
                        "4. Tap Connect, then tap Allow on the target phone's RSA key prompt.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun AppManagerPane(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onSearchChange: (String) -> Unit,
    onFilterChange: (AppFilter) -> Unit,
    onKeepDataToggle: (Boolean) -> Unit,
    onToggleSelect: (String) -> Unit,
    onUninstallSingle: (InstalledApp) -> Unit
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search apps or package name...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = state.selectedFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Keep data",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = state.keepDataOnUninstall,
                        onCheckedChange = onKeepDataToggle
                    )
                }
            }

            Text(
                text = "${state.filteredApps.size} apps shown",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.isLoadingApps || state.isUninstalling) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(if (state.isUninstalling) "Uninstalling..." else "Loading packages...")
                }
            }
        } else if (state.filteredApps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching apps found.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.filteredApps, key = { it.packageName }) { app ->
                    AppRow(
                        app = app,
                        selected = app.packageName in state.selectedPackages,
                        onToggleSelect = { onToggleSelect(app.packageName) },
                        onUninstall = { onUninstallSingle(app) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onUninstall: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (app.type == AppType.SYSTEM) "System (user 0 removal)" else "User app",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (app.type == AppType.SYSTEM) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            IconButton(onClick = onUninstall) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Uninstall ${app.packageName}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun BatchUninstallBar(
    selectedCount: Int,
    isUninstalling: Boolean,
    onClear: () -> Unit,
    onUninstall: () -> Unit
) {
    Surface(tonalElevation = 6.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClear, enabled = !isUninstalling) {
                    Text("Clear")
                }
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onUninstall,
                enabled = !isUninstalling,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Uninstall")
            }
        }
    }
}

@Composable
private fun ConfirmUninstallDialog(
    targets: List<InstalledApp>,
    keepData: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val hasSystemApp = targets.any { it.type == AppType.SYSTEM }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (targets.size == 1) "Uninstall ${targets.first().displayName}?"
                else "Uninstall ${targets.size} apps?"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (targets.size == 1) targets.first().packageName
                    else targets.take(5).joinToString("\n") { it.packageName } +
                        if (targets.size > 5) "\n...and ${targets.size - 5} more" else ""
                )
                if (hasSystemApp) {
                    Text(
                        text = "System apps are removed only for user 0 (pm uninstall --user 0) and can be restored via adb shell cmd package install-existing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (keepData) {
                    Text(
                        text = "App data and cache will be kept (-k).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Uninstall")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
