package com.farazjz.labassist.data

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persists every finished protocol run as a JSON file in app-private storage
 * and exposes the list (newest first) as a StateFlow. History is kept forever
 * until the user clears it — see the v1.4.0 decision D1.
 */
class RunsRepository(app: Application) {

    private val file = File(app.filesDir, "runs.json")

    private val _runs = MutableStateFlow<List<RunRecord>>(emptyList())
    val runs: StateFlow<List<RunRecord>> get() = _runs

    init {
        val list = if (file.exists()) {
            try {
                JsonCodec.runsFrom(file.readText())
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        _runs.value = list.sortedByDescending { it.startedAt }
    }

    private fun persist() {
        try {
            file.writeText(JsonCodec.runsTo(_runs.value))
        } catch (_: Exception) {
            // Storage failures are non-fatal; the in-memory list stays usable.
        }
    }

    /** Adds a finished run at the top of the history. */
    fun add(record: RunRecord) {
        _runs.value = listOf(record) + _runs.value
        persist()
    }

    fun delete(id: String) {
        _runs.value = _runs.value.filterNot { it.id == id }
        persist()
    }

    /** Removes the entire history (user-initiated "Clear all"). */
    fun clearAll() {
        _runs.value = emptyList()
        persist()
    }

    /**
     * Builds the CSV export: date,protocol,status,planned_min,actual_min,notes.
     * Notes are joined per run and CSV-escaped, so the file opens cleanly in
     * Excel, Sheets or R.
     */
    fun csv(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val header = "date,protocol,status,planned_min,actual_min,notes"
        val lines = mutableListOf(header)
        for (r in _runs.value) {
            val date = fmt.format(Date(r.startedAt))
            val notes = r.notes.joinToString("; ") { n ->
                val step = if (n.stepTitle.isNotBlank()) "[${n.stepTitle}] " else ""
                step + n.text
            }
            lines.add(
                listOf(
                    esc(date),
                    esc(r.protocolName),
                    esc(r.status),
                    fmtMinutes(r.plannedSeconds),
                    fmtMinutes(r.actualSeconds),
                    esc(notes)
                ).joinToString(",")
            )
        }
        return lines.joinToString("\r\n") + "\r\n"
    }

    /** Minutes with one decimal, e.g. 12 or 7.5 — never a bare ".0". */
    private fun fmtMinutes(seconds: Int): String {
        val v = seconds / 60.0
        val rounded = (Math.round(v * 10.0) / 10.0)
        return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
        else rounded.toString()
    }

    private fun esc(s: String): String {
        val needsQuotes = s.contains(',') || s.contains('"') ||
            s.contains('\n') || s.contains('\r')
        return if (needsQuotes) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }
}
