package com.farazjz.labassist.data

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.UUID

/**
 * Stores all protocols as a JSON file in app-private storage and exposes them
 * as a StateFlow for the UI. Simple, dependency-free and robust.
 */
class ProtocolRepository(app: Application) {

    private val file = File(app.filesDir, "protocols.json")

    private val _protocols = MutableStateFlow<List<Protocol>>(emptyList())
    val protocols: StateFlow<List<Protocol>> get() = _protocols

    init {
        val list = if (file.exists()) {
            try {
                JsonCodec.allFrom(file.readText())
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        if (list.isEmpty()) {
            _protocols.value = listOf(SampleProtocols.build())
            persist()
        } else {
            _protocols.value = list
        }
    }

    private fun persist() {
        try {
            file.writeText(JsonCodec.allTo(_protocols.value))
        } catch (_: Exception) {
            // Storage failures are non-fatal; the in-memory list stays usable.
        }
    }

    fun save(p: Protocol) {
        val cur = _protocols.value.toMutableList()
        val idx = cur.indexOfFirst { it.id == p.id }
        if (idx >= 0) cur[idx] = p else cur.add(p)
        _protocols.value = cur
        persist()
    }

    /**
     * Copies a protocol imported from the Open-Protocol library into the user's
     * own library as a NEW entry: fresh protocol and step ids and a fresh
     * creation time, so importing the same library entry twice is safe.
     */
    fun addImported(p: Protocol) {
        save(
            p.copy(
                id = UUID.randomUUID().toString(),
                createdAt = System.currentTimeMillis(),
                steps = p.steps.map { it.copy(id = UUID.randomUUID().toString()) }
            )
        )
    }

    fun delete(id: String) {
        _protocols.value = _protocols.value.filterNot { it.id == id }
        persist()
    }

    fun byId(id: String): Protocol? = _protocols.value.firstOrNull { it.id == id }

    fun export(): String = JsonCodec.allTo(_protocols.value)

    /** Returns the number of protocols imported, or 0 if the file was invalid. */
    fun import(text: String): Int {
        val list = JsonCodec.allFrom(text)
        return if (list.isEmpty()) {
            0
        } else {
            _protocols.value = list
            persist()
            list.size
        }
    }
}
