package com.remoteappmanager.data

enum class AppType {
    USER,
    SYSTEM
}

enum class AppFilter(val label: String) {
    ALL("All"),
    USER("User"),
    SYSTEM("System")
}

data class InstalledApp(
    val packageName: String,
    val type: AppType,
    val apkPath: String? = null
) {
    val displayName: String
        get() = packageName
            .substringAfterLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .replaceFirstChar { it.uppercaseChar() }
}

data class DeviceInfo(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: String,
    val host: String,
    val port: Int
)

data class UninstallOutcome(
    val packageName: String,
    val success: Boolean,
    val message: String
)
