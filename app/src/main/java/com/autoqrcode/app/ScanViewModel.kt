package com.autoqrcode.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.ArrayDeque
import java.util.Locale

data class ScanUiState(
    val sessionId: String,
    val partsCaptured: Int = 0,
    val duplicates: Int = 0,
    val lastMessage: String = "",
    val lastChecksum: String = "",
    val outputPath: String
)

data class ScanPayload(
    val sessionId: String,
    val partIndex: Int,
    val totalParts: Int?,
    val payload: String,
    val checksum: String?
)

class ScanViewModel(private val sessionRoot: File) : ViewModel() {

    private val seenHashes = ArrayDeque<String>()
    private val maxHashes = 32

    private val _state = MutableStateFlow(
        ScanUiState(
            sessionId = defaultSessionId(),
            outputPath = File(sessionRoot, defaultSessionId()).absolutePath
        )
    )
    val state: StateFlow<ScanUiState> = _state

    fun setSessionId(value: String) {
        val safeValue = value.trim().ifEmpty { defaultSessionId() }
        _state.update {
            it.copy(
                sessionId = safeValue,
                outputPath = File(sessionRoot, safeValue).absolutePath
            )
        }
    }

    fun handleRawPayload(rawValue: String) {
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
                lastMessage = "Captured part ${payload.partIndex}${payload.totalParts?.let { total -> "/$total" } ?: ""}",
                lastChecksum = payload.checksum.orEmpty()
            )
        }
    }

    private fun persistPayload(payload: ScanPayload) {
        val sessionDir = File(sessionRoot, payload.sessionId).apply { mkdirs() }
        val partsDir = File(sessionDir, "parts").apply { mkdirs() }
        val partFile = File(partsDir, "%05d.txt".format(payload.partIndex))
        if (!partFile.exists()) {
            partFile.writeText(payload.payload)
        }
        val aggregateFile = File(sessionDir, "${payload.sessionId}.txt")
        aggregateFile.appendText(payload.payload + "\n")
    }

    private fun parsePayload(rawValue: String): ScanPayload? {
        val trimmed = rawValue.trim()
        if (trimmed.startsWith("aqr:", ignoreCase = true)) {
            val pieces = trimmed.removePrefix("aqr:").split(":", limit = 4)
            if (pieces.size == 4) {
                val sessionId = pieces[0]
                val countParts = pieces[1].split("/")
                val partIndex = countParts.getOrNull(0)?.toIntOrNull()
                val totalParts = countParts.getOrNull(1)?.toIntOrNull()
                val checksum = pieces[2]
                val payload = pieces[3]
                if (sessionId.isNotBlank() && partIndex != null) {
                    return ScanPayload(sessionId, partIndex, totalParts, payload, checksum)
                }
            }
        }

        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            runCatching {
                val json = JSONObject(trimmed)
                return ScanPayload(
                    sessionId = json.optString("sessionId", defaultSessionId()),
                    partIndex = json.optInt("partIndex", 0),
                    totalParts = json.optInt("totalParts").let { if (it == 0) null else it },
                    payload = json.optString("payload"),
                    checksum = json.optString("checksum")
                )
            }.onFailure {
                return null
            }
        }

        val fallbackSession = _state.value.sessionId
        val nextIndex = _state.value.partsCaptured + 1
        return ScanPayload(
            sessionId = fallbackSession,
            partIndex = nextIndex,
            totalParts = null,
            payload = trimmed,
            checksum = null
        )
    }

    companion object {
        fun factory(sessionRoot: File): ViewModelProvider.Factory = viewModelFactory {
            initializer { ScanViewModel(sessionRoot) }
        }

        private fun defaultSessionId(): String {
            return "session-${Instant.now().epochSecond}"
        }

        private fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return digest.joinToString("") { "%02x".format(Locale.US, it) }
        }
    }
}
