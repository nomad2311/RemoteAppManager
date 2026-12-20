package com.remoteappmanager.data

import android.content.Context
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AdbRepository(context: Context) {
    private val keyManager = AdbKeyManager(context.applicationContext)
    private var activeClient: Dadb? = null

    val isConnected: Boolean
        get() = activeClient != null

    suspend fun connect(host: String, port: Int): Result<DeviceInfo> = withContext(Dispatchers.IO) {
        runCatching {
            disconnect()
            val keyPair: AdbKeyPair = keyManager.getOrCreateKeyPair()
            val client = Dadb.create(
                host = host.trim(),
                port = port,
                keyPair = keyPair,
                connectTimeout = 8_000,
                socketTimeout = 15_000
            )
            // Verify handshake and pull basic device info
            val model = client.shell("getprop ro.product.model").output.trim().ifEmpty { "Android Device" }
            val manufacturer = client.shell("getprop ro.product.manufacturer").output.trim()
            val version = client.shell("getprop ro.build.version.release").output.trim().ifEmpty { "?" }
            val sdk = client.shell("getprop ro.build.version.sdk").output.trim().ifEmpty { "?" }

            activeClient = client
            DeviceInfo(
                model = model,
                manufacturer = manufacturer,
                androidVersion = version,
                sdkInt = sdk,
                host = host.trim(),
                port = port
            )
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        runCatching { activeClient?.close() }
        activeClient = null
    }

    suspend fun listInstalledApps(): Result<List<InstalledApp>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = requireNotNull(activeClient) { "Not connected to any device." }

            val userResponse = client.shell("pm list packages -3 -f")
            val systemResponse = client.shell("pm list packages -s -f")

            val userApps = parsePackageList(userResponse.output, AppType.USER)
            val systemApps = parsePackageList(systemResponse.output, AppType.SYSTEM)

            (userApps + systemApps)
                .distinctBy { it.packageName }
                .sortedWith(compareBy<InstalledApp> { it.type != AppType.USER }.thenBy { it.packageName })
        }
    }

    suspend fun uninstallApp(
        packageName: String,
        appType: AppType,
        keepData: Boolean = false
    ): UninstallOutcome = withContext(Dispatchers.IO) {
        val client = activeClient ?: return@withContext UninstallOutcome(
            packageName = packageName,
            success = false,
            message = "Not connected to a device."
        )

        runCatching {
            val flags = buildList {
                if (keepData) add("-k")
                if (appType == AppType.SYSTEM) {
                    add("--user")
                    add("0")
                }
            }.joinToString(" ")

            val command = if (flags.isNotEmpty()) {
                "pm uninstall $flags $packageName"
            } else {
                "pm uninstall $packageName"
            }

            val response = client.shell(command)
            val output = response.allOutput.trim()
            val ok = response.exitCode == 0 && output.contains("Success", ignoreCase = true)

            UninstallOutcome(
                packageName = packageName,
                success = ok,
                message = if (ok) {
                    if (appType == AppType.SYSTEM) "Removed for user 0" else "Uninstalled"
                } else {
                    output.ifEmpty { "Failed (exit ${response.exitCode})" }
                }
            )
        }.getOrElse { error ->
            UninstallOutcome(
                packageName = packageName,
                success = false,
                message = error.message ?: "Unexpected error"
            )
        }
    }

    suspend fun resetSavedKeys() = withContext(Dispatchers.IO) {
        disconnect()
        keyManager.resetKeys()
    }

    private fun parsePackageList(raw: String, type: AppType): List<InstalledApp> {
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .mapNotNull { line ->
                val payload = line.removePrefix("package:")
                val eqIndex = payload.lastIndexOf('=')
                if (eqIndex > 0) {
                    val path = payload.substring(0, eqIndex)
                    val pkg = payload.substring(eqIndex + 1).trim()
                    if (pkg.isNotEmpty()) InstalledApp(pkg, type, path) else null
                } else {
                    if (payload.isNotEmpty()) InstalledApp(payload.trim(), type) else null
                }
            }
            .toList()
    }
}
