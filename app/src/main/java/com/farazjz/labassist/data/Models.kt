package com.farazjz.labassist.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LabStep(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val detail: String = "",
    val seconds: Int
)

data class Protocol(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val steps: List<LabStep> = emptyList(),
    /** Free-text materials the user should have ready before starting. */
    val materials: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalSeconds: Int get() = steps.sumOf { it.seconds }
}

/** One voice note captured during a run, anchored to the step it was said in. */
data class NoteRecord(
    val text: String,
    val stepIndex: Int,
    val stepTitle: String,
    val at: Long = System.currentTimeMillis()
)

/** Run status stored in the history. */
object RunStatus {
    const val COMPLETED = "Completed"
    const val STOPPED = "Stopped"
}

/**
 * A finished protocol run. The protocol NAME is snapshotted on purpose: the
 * protocol may be edited or deleted later, and the history must still show
 * what was actually run that day.
 */
data class RunRecord(
    val id: String = UUID.randomUUID().toString(),
    val protocolId: String,
    val protocolName: String,
    val startedAt: Long,
    val endedAt: Long,
    val status: String,
    val plannedSeconds: Int,
    /** Active run time — pauses are excluded. */
    val actualSeconds: Int,
    val stepsTotal: Int,
    val stepsCompleted: Int,
    val skippedSteps: List<String> = emptyList(),
    val notes: List<NoteRecord> = emptyList()
)

fun LabStep.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("detail", detail)
    put("seconds", seconds)
}

fun Protocol.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("createdAt", createdAt)
    if (materials.isNotEmpty()) {
        put("materials", JSONArray().apply { materials.forEach { put(it) } })
    }
    put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
}

fun NoteRecord.toJson(): JSONObject = JSONObject().apply {
    put("text", text)
    put("stepIndex", stepIndex)
    put("stepTitle", stepTitle)
    put("at", at)
}

fun RunRecord.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("protocolId", protocolId)
    put("protocolName", protocolName)
    put("startedAt", startedAt)
    put("endedAt", endedAt)
    put("status", status)
    put("plannedSeconds", plannedSeconds)
    put("actualSeconds", actualSeconds)
    put("stepsTotal", stepsTotal)
    put("stepsCompleted", stepsCompleted)
    put("skippedSteps", JSONArray().apply { skippedSteps.forEach { put(it) } })
    put("notes", JSONArray().apply { notes.forEach { put(it.toJson()) } })
}

object JsonCodec {

    fun stepFrom(o: JSONObject): LabStep = LabStep(
        id = o.optString("id", UUID.randomUUID().toString()),
        title = o.optString("title", "Untitled step"),
        detail = o.optString("detail", ""),
        seconds = o.optInt("seconds", 60).coerceAtLeast(0)
    )

    fun materialsFrom(o: JSONObject): List<String> {
        val arr = o.optJSONArray("materials") ?: return emptyList()
        val list = (0 until arr.length()).mapNotNull { i ->
            arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
        }
        return list
    }

    fun protocolFrom(o: JSONObject): Protocol = Protocol(
        id = o.optString("id", UUID.randomUUID().toString()),
        name = o.optString("name", "Untitled protocol"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        materials = materialsFrom(o),
        steps = run {
            val arr = o.optJSONArray("steps")
            (0 until (arr?.length() ?: 0)).map { stepFrom(arr!!.getJSONObject(it)) }
        }
    )

    fun noteFrom(o: JSONObject): NoteRecord = NoteRecord(
        text = o.optString("text", ""),
        stepIndex = o.optInt("stepIndex", 0),
        stepTitle = o.optString("stepTitle", ""),
        at = o.optLong("at", System.currentTimeMillis())
    )

    fun runFrom(o: JSONObject): RunRecord = RunRecord(
        id = o.optString("id", UUID.randomUUID().toString()),
        protocolId = o.optString("protocolId", ""),
        protocolName = o.optString("protocolName", "Protocol"),
        startedAt = o.optLong("startedAt", 0L),
        endedAt = o.optLong("endedAt", 0L),
        status = o.optString("status", RunStatus.STOPPED),
        plannedSeconds = o.optInt("plannedSeconds", 0),
        actualSeconds = o.optInt("actualSeconds", 0),
        stepsTotal = o.optInt("stepsTotal", 0),
        stepsCompleted = o.optInt("stepsCompleted", 0),
        skippedSteps = run {
            val arr = o.optJSONArray("skippedSteps")
            (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                arr!!.optString(i, "").takeIf { it.isNotEmpty() }
            }
        },
        notes = run {
            val arr = o.optJSONArray("notes")
            (0 until (arr?.length() ?: 0)).map { noteFrom(arr!!.getJSONObject(it)) }
        }
    )

    fun allFrom(text: String): List<Protocol> = try {
        val root = JSONObject(text)
        val arr = root.optJSONArray("protocols") ?: JSONArray()
        (0 until arr.length()).map { protocolFrom(arr.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    fun allTo(protocols: List<Protocol>): String = JSONObject().apply {
        put("version", 1)
        put("exportedAt", System.currentTimeMillis())
        put("protocols", JSONArray().apply { protocols.forEach { put(it.toJson()) } })
    }.toString(2)

    fun runsFrom(text: String): List<RunRecord> = try {
        val root = JSONObject(text)
        val arr = root.optJSONArray("runs") ?: JSONArray()
        (0 until arr.length()).map { runFrom(arr.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    fun runsTo(runs: List<RunRecord>): String = JSONObject().apply {
        put("version", 1)
        put("runs", JSONArray().apply { runs.forEach { put(it.toJson()) } })
    }.toString(2)
}
