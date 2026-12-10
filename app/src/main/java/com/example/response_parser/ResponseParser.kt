package com.example.response_parser

import com.example.core.model.WorldEventType
import org.json.JSONArray
import org.json.JSONObject

data class ProposedEvent(
    val type: WorldEventType,
    val title: String,
    val description: String,
    val worldDate: String,
    val source: String,
    val relatedEntities: List<String>
)

data class ProposedNpcUpdate(
    val name: String,
    val role: String,
    val status: String,
    val relationshipToUser: String,
    val relationshipToHero: String,
    val notes: String,
    val trustDelta: Int
)

data class ProposedLocationUpdate(
    val name: String,
    val description: String,
    val currentState: String,
    val activeEventsNote: String,
    val isCurrent: Boolean
)

data class ProposedTimelineEntry(
    val worldDate: String,
    val title: String,
    val summary: String,
    val relatedEntities: List<String>
)

data class ProposedMemoryFact(
    val category: String,
    val fact: String,
    val importance: Int,
    val keywords: List<String>
)

data class ProposedStatChange(
    val name: String,
    val delta: Int,
    val reason: String
)

data class WorldUpdatePatch(
    val worldTime: String = "",
    val overviewDelta: String = "",
    val newEvents: List<ProposedEvent> = emptyList(),
    val npcUpdates: List<ProposedNpcUpdate> = emptyList(),
    val locationUpdates: List<ProposedLocationUpdate> = emptyList(),
    val timelineEntries: List<ProposedTimelineEntry> = emptyList(),
    val memoryFacts: List<ProposedMemoryFact> = emptyList(),
    val statChanges: List<ProposedStatChange> = emptyList()
) {
    fun isEmpty(): Boolean =
        worldTime.isBlank() &&
            overviewDelta.isBlank() &&
            newEvents.isEmpty() &&
            npcUpdates.isEmpty() &&
            locationUpdates.isEmpty() &&
            timelineEntries.isEmpty() &&
            memoryFacts.isEmpty() &&
            statChanges.isEmpty()
}

data class ParsedAIResponse(
    val narrative: String,
    val worldUpdates: WorldUpdatePatch,
    val isStructuredJsonValid: Boolean
)

class ResponseParser {

    fun parse(rawText: String): ParsedAIResponse {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ParsedAIResponse("", WorldUpdatePatch(), isStructuredJsonValid = false)
        }

        val jsonCandidate = extractJsonObjectString(trimmed)
        if (jsonCandidate != null) {
            val parsed = runCatching {
                val root = JSONObject(jsonCandidate)
                val narrative = root.optString("narrative", "").trim()
                val updatesObj = root.optJSONObject("worldUpdates")
                val patch = if (updatesObj != null) parseWorldUpdates(updatesObj) else WorldUpdatePatch()
                if (narrative.isNotBlank()) {
                    ParsedAIResponse(
                        narrative = narrative,
                        worldUpdates = patch,
                        isStructuredJsonValid = true
                    )
                } else null
            }.getOrNull()

            if (parsed != null) return parsed
        }

        // Recover clean narrative even if JSON was truncated mid-stream (e.g. maxOutputTokens)
        if (trimmed.startsWith("{") || trimmed.startsWith("```")) {
            val recovered = extractStreamingNarrative(trimmed).trim()
            if (recovered.isNotBlank()) {
                return ParsedAIResponse(
                    narrative = recovered,
                    worldUpdates = WorldUpdatePatch(),
                    isStructuredJsonValid = false
                )
            }
        }

        // Fallback if model returned plain literary prose without JSON wrapper
        val cleanedFallback = trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return ParsedAIResponse(
            narrative = cleanedFallback,
            worldUpdates = WorldUpdatePatch(),
            isStructuredJsonValid = false
        )
    }

    /**
     * Incrementally extracts the literary "narrative" value from partially streamed JSON
     * so users read live streaming prose instead of raw JSON braces.
     */
    fun extractStreamingNarrative(accumulated: String): String {
        val trimmed = accumulated.trimStart()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("```")) {
            return accumulated
        }
        val marker = "\"narrative\""
        val keyIdx = trimmed.indexOf(marker)
        if (keyIdx == -1) return ""
        val colonIdx = trimmed.indexOf(':', keyIdx + marker.length)
        if (colonIdx == -1) return ""
        val quoteStart = trimmed.indexOf('"', colonIdx + 1)
        if (quoteStart == -1) return ""

        val out = StringBuilder()
        var i = quoteStart + 1
        var escaped = false
        while (i < trimmed.length) {
            val ch = trimmed[i]
            if (escaped) {
                when (ch) {
                    'n' -> out.append('\n')
                    'r' -> {}
                    't' -> out.append('\t')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    'u' -> {
                        if (i + 4 < trimmed.length) {
                            val hex = trimmed.substring(i + 1, i + 5)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
                                i += 4
                            }
                        }
                    }
                    else -> out.append(ch)
                }
                escaped = false
            } else {
                when (ch) {
                    '\\' -> escaped = true
                    '"' -> return out.toString()
                    else -> out.append(ch)
                }
            }
            i++
        }
        return out.toString()
    }

    private fun extractJsonObjectString(text: String): String? {
        val cleaned = text
            .replace(Regex("^```(?:json)?\\s*"), "")
            .replace(Regex("\\s*```$"), "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }

    private fun parseWorldUpdates(obj: JSONObject): WorldUpdatePatch {
        return WorldUpdatePatch(
            worldTime = obj.optString("worldTime", "").trim(),
            overviewDelta = obj.optString("overviewDelta", "").trim(),
            newEvents = parseEvents(obj.optJSONArray("newEvents")),
            npcUpdates = parseNpcs(obj.optJSONArray("npcUpdates")),
            locationUpdates = parseLocations(obj.optJSONArray("locationUpdates")),
            timelineEntries = parseTimeline(obj.optJSONArray("timelineEntries")),
            memoryFacts = parseMemories(obj.optJSONArray("memoryFacts")),
            statChanges = parseStatChanges(obj.optJSONArray("statChanges"))
        )
    }

    private fun parseEvents(arr: JSONArray?): List<ProposedEvent> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                val desc = item.optString("description", "").trim()
                if (title.isBlank() && desc.isBlank()) continue
                val rawType = item.optString("type", "CONFIRMED").uppercase()
                val type = when {
                    rawType.contains("RUMOR") -> WorldEventType.RUMOR
                    rawType.contains("BACKGROUND") -> WorldEventType.BACKGROUND
                    else -> WorldEventType.CONFIRMED
                }
                add(
                    ProposedEvent(
                        type = type,
                        title = title.ifBlank { desc.take(40) },
                        description = desc.ifBlank { title },
                        worldDate = item.optString("worldDate", "").trim(),
                        source = item.optString("source", "Сцена").trim(),
                        relatedEntities = parseStringArray(item.optJSONArray("relatedEntities"))
                    )
                )
            }
        }
    }

    private fun parseNpcs(arr: JSONArray?): List<ProposedNpcUpdate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isBlank()) continue
                add(
                    ProposedNpcUpdate(
                        name = name,
                        role = item.optString("role", "").trim(),
                        status = item.optString("status", "").trim(),
                        relationshipToUser = item.optString("relationshipToUser", "").trim(),
                        relationshipToHero = item.optString("relationshipToHero", "").trim(),
                        notes = item.optString("notes", "").trim(),
                        trustDelta = item.optInt("trustDelta", 0)
                    )
                )
            }
        }
    }

    private fun parseLocations(arr: JSONArray?): List<ProposedLocationUpdate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isBlank()) continue
                add(
                    ProposedLocationUpdate(
                        name = name,
                        description = item.optString("description", "").trim(),
                        currentState = item.optString("currentState", "").trim(),
                        activeEventsNote = item.optString("activeEventsNote", "").trim(),
                        isCurrent = item.optBoolean("isCurrent", false)
                    )
                )
            }
        }
    }

    private fun parseTimeline(arr: JSONArray?): List<ProposedTimelineEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                val summary = item.optString("summary", "").trim()
                if (title.isBlank() && summary.isBlank()) continue
                add(
                    ProposedTimelineEntry(
                        worldDate = item.optString("worldDate", "").trim(),
                        title = title.ifBlank { summary.take(40) },
                        summary = summary.ifBlank { title },
                        relatedEntities = parseStringArray(item.optJSONArray("relatedEntities"))
                    )
                )
            }
        }
    }

    private fun parseMemories(arr: JSONArray?): List<ProposedMemoryFact> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val fact = item.optString("fact", "").trim()
                if (fact.isBlank()) continue
                add(
                    ProposedMemoryFact(
                        category = item.optString("category", "Факт").trim().ifBlank { "Факт" },
                        fact = fact,
                        importance = item.optInt("importance", 70).coerceIn(1, 100),
                        keywords = parseStringArray(item.optJSONArray("keywords"))
                    )
                )
            }
        }
    }

    private fun parseStatChanges(arr: JSONArray?): List<ProposedStatChange> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                val delta = item.optInt("delta", 0)
                if (name.isBlank() || delta == 0) continue
                add(
                    ProposedStatChange(
                        name = name,
                        delta = delta,
                        reason = item.optString("reason", "").trim()
                    )
                )
            }
        }
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i, "").trim()
                if (v.isNotEmpty()) add(v)
            }
        }
    }
}
