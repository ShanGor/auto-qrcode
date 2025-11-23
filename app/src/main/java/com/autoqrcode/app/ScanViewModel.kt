package com.autoqrcode.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Locale

data class ScanUiState(
    val partsCaptured: Int = 0,
    val duplicates: Int = 0,
    val lastMessage: String = "",
    val lastPartIndex: Int = 0,
    val outputPath: String,
    val delayMillis: Long = 1000L,
    val isPausedForDelay: Boolean = false
)

data class ScanPayload(
    val partIndex: Int,
    val payload: String
)

class ScanViewModel(private val storageRoot: File) : ViewModel() {

    private val seenHashes = ArrayDeque<String>()
    private val maxHashes = 32
    private val vmScope = CoroutineScope(Dispatchers.Main + Job())

    private val _state = MutableStateFlow(
        ScanUiState(outputPath = File(storageRoot, "parts").absolutePath)
    )
    val state: StateFlow<ScanUiState> = _state

    fun handleRawPayload(rawValue: String) {
        if (_state.value.isPausedForDelay) return

        val payload = parsePayload(rawValue) ?: run {
            _state.update { it.copy(lastMessage = "Ignored unreadable payload") }
            return
        }

        val hash = sha256(rawValue)
        if (seenHashes.contains(hash)) {
            _state.update { it.copy(duplicates = it.duplicates + 1, lastMessage = "Duplicate frame ignored") }
            return
        }
        if (seenHashes.size >= maxHashes) {
            seenHashes.removeFirst()
        }
        seenHashes.addLast(hash)

        persistPayload(payload)

        _state.update {
            it.copy(
                partsCaptured = it.partsCaptured + 1,
                lastMessage = "Captured part ${payload.partIndex}",
                lastPartIndex = payload.partIndex,
                isPausedForDelay = true
            )
        }
        vmScope.launch {
            delay(_state.value.delayMillis)
            _state.update { it.copy(isPausedForDelay = false) }
        }
    }

    fun clearAll() {
        storageRoot.deleteRecursively()
        seenHashes.clear()
        _state.update {
            it.copy(
                partsCaptured = 0,
                duplicates = 0,
                lastMessage = "Cleared stored parts",
                lastPartIndex = 0,
                outputPath = File(storageRoot, "parts").absolutePath,
                isPausedForDelay = false
            )
        }
    }

    fun updateDelayMillis(value: Long) {
        _state.update { it.copy(delayMillis = value.coerceIn(0, 5000)) }
    }

    private fun persistPayload(payload: ScanPayload) {
        val partsDir = File(storageRoot, "parts").apply { mkdirs() }
        val partFile = File(partsDir, "%05d.txt".format(payload.partIndex))
        if (!partFile.exists()) {
            partFile.writeText(payload.payload)
        }
        val aggregateFile = File(storageRoot, "assembled.txt")
        aggregateFile.appendText(payload.payload + "\n")
    }

    private fun parsePayload(rawValue: String): ScanPayload? {
        val sepIndex = rawValue.indexOf(':')
        if (sepIndex <= 0) return null
        val partIndex = rawValue.substring(0, sepIndex).toIntOrNull() ?: return null
        if (partIndex <= 0) return null
        val payload = rawValue.substring(sepIndex + 1)
        return ScanPayload(partIndex, payload)
    }

    companion object {
        fun factory(storageRoot: File): ViewModelProvider.Factory = viewModelFactory {
            initializer { ScanViewModel(storageRoot) }
        }

        private fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return digest.joinToString("") { "%02x".format(Locale.US, it) }
        }
    }
}
