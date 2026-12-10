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
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalSeconds: Int get() = steps.sumOf { it.seconds }
}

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
    put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
}

object JsonCodec {

    fun stepFrom(o: JSONObject): LabStep = LabStep(
        id = o.optString("id", UUID.randomUUID().toString()),
        title = o.optString("title", "Untitled step"),
        detail = o.optString("detail", ""),
        seconds = o.optInt("seconds", 60).coerceAtLeast(0)
    )

    fun protocolFrom(o: JSONObject): Protocol {
        val arr = o.optJSONArray("steps")
        val steps = (0 until (arr?.length() ?: 0)).map { stepFrom(arr!!.getJSONObject(it)) }
        return Protocol(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name", "Untitled protocol"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            steps = steps
        )
    }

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
}
