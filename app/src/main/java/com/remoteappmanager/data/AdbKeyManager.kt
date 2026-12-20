package com.remoteappmanager.data

import android.content.Context
import dadb.AdbKeyPair
import java.io.File

/**
 * Generates and persists a local ADB RSA key pair inside app-private storage.
 * The target phone prompts the user to trust this key on first connection.
 */
class AdbKeyManager(private val context: Context) {
    private val keyDir: File
        get() = File(context.filesDir, "adb").apply { mkdirs() }

    private val privateKeyFile: File
        get() = File(keyDir, "adbkey")

    private val publicKeyFile: File
        get() = File(keyDir, "adbkey.pub")

    fun getOrCreateKeyPair(): AdbKeyPair {
        if (!privateKeyFile.exists() || !publicKeyFile.exists()) {
            AdbKeyPair.generate(privateKeyFile, publicKeyFile)
        }
        return AdbKeyPair.read(privateKeyFile, publicKeyFile)
    }

    fun resetKeys() {
        privateKeyFile.delete()
        publicKeyFile.delete()
    }
}
