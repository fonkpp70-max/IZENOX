package com.example.context_engine

import com.example.core.model.*

data class ContextLayerBreakdown(
    val layerId: String,
    val title: String,
    val tokens: Int,
    val content: String
)

data class ContextWarning(
    val title: String,
    val detail: String
)

data class CompiledContext(
    val sessionTitle: String,
    val modelContextWindow: Int,
    val configuredContextLimit: Int,
    val totalEstimatedTokens: Int,
    val layers: List<ContextLayerBreakdown>,
    val selectedMemories: List<MemoryFact>,
    val selectedMessages: List<Message>,
    val compressedOlderMessagesSummary: String,
    val warnings: List<ContextWarning>,
    val compiledSystemBlock: String
)

class ContextEngine {

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        // Conservative estimate accounting for Cyrillic/Russian tokenization (~2.8-3.2 chars/token)
        return ((text.length / 2.9) + 4).toInt().coerceAtLeast(1)
    }

    fun compile(
        aggregate: SessionAggregate,
        latestUserInput: String,
        modelContextWindow: Int
    ): CompiledContext {
        val session = aggregate.session
        val maxAllowedInput = minOf(
            session.generationConfig.contextTokenLimit.coerceAtLeast(2048),
            (modelContextWindow * 0.85).toInt().coerceAtLeast(2048)
        )
        val outputReserve = session.generationConfig.maxOutputTokens.coerceAtMost(maxAllowedInput / 3)
        val inputBudget = (maxAllowedInput - outputReserve).coerceAtLeast(1024)

        // L6: User Instructions & Guardrails
        val l6Content = buildL6Instructions(session, aggregate.character)
        val l6Tokens = estimateTokens(l6Content)

        // L3: Main Character & Dynamic Custom Stats
        val l3Content = buildL3Character(aggregate.character, aggregate.customStats)
        val l3Tokens = estimateTokens(l3Content)

        // L4: World State, Locations, NPCs
        val l4Content = buildL4World(aggregate.worldState, aggregate.locations, aggregate.npcs)
        val l4Tokens = estimateTokens(l4Content)

        // L5: Events (CONFIRMED / BACKGROUND / RUMOR) & Timeline
        val l5Content = buildL5EventsAndTimeline(aggregate.events, aggregate.timeline)
        val l5Tokens = estimateTokens(l5Content)

        val fixedTokens = l6Tokens + l3Tokens + l4Tokens + l5Tokens
        val dynamicBudget = (inputBudget - fixedTokens).coerceAtLeast(512)

        // L2: Relevant & Important Memory Facts (35% of dynamic budget max)
        val memoryBudget = (dynamicBudget * 0.35).toInt().coerceAtLeast(200)
        val queryTokens = tokenizeKeywords(
            latestUserInput + " " + aggregate.messages.takeLast(3).joinToString(" ") { it.content }
        )
        val rankedMemories = aggregate.memories
            .map { mem ->
                val memWords = (mem.keywords + tokenizeKeywords(mem.fact)).map { it.lowercase() }.toSet()
                val overlap = queryTokens.count { it in memWords }
                val score = (if (mem.isPinned) 1000 else 0) + mem.importance + (overlap * 25)
                mem to score
            }
            .sortedByDescending { it.second }
            .map { it.first }

        val selectedMemories = mutableListOf<MemoryFact>()
        var usedMemTokens = 0
        for (mem in rankedMemories) {
            val line = "- [${mem.category}] (важность ${mem.importance}/100): ${mem.fact}"
            val cost = estimateTokens(line)
            if (usedMemTokens + cost <= memoryBudget || (mem.isPinned && selectedMemories.size < 4)) {
                selectedMemories.add(mem)
                usedMemTokens += cost
            }
        }
        val l2Content = if (selectedMemories.isEmpty()) {
            "Важные факты памяти пока отсутствуют."
        } else {
            selectedMemories.joinToString("\n") {
                val pinMark = if (it.isPinned) "★ " else ""
                "- $pinMark[${it.category} | ${it.importance}] ${it.fact}"
            }
        }
        val l2Tokens = estimateTokens(l2Content)

        // L1: Recent Messages + Compression of Older Turns
        val messageBudget = (dynamicBudget - l2Tokens).coerceAtLeast(300)
        val allMessages = aggregate.messages.sortedBy { it.sequenceOrder }
        val selectedMessages = mutableListOf<Message>()
        var usedMsgTokens = 0
        for (msg in allMessages.asReversed()) {
            val cost = estimateTokens(msg.content) + 12
            if (usedMsgTokens + cost <= messageBudget || selectedMessages.isEmpty()) {
                selectedMessages.add(0, msg)
                usedMsgTokens += cost
            } else {
                break
            }
        }

        val trimmedCount = allMessages.size - selectedMessages.size
        val compressedSummary = if (trimmedCount > 0) {
            val trimmed = allMessages.take(trimmedCount)
            buildCompressedHistory(trimmed, aggregate.worldState?.compressedHistorySummary.orEmpty())
        } else {
            aggregate.worldState?.compressedHistorySummary.orEmpty()
        }

        val l1Content = buildString {
            if (compressedSummary.isNotBlank()) {
                appendLine("[Сжатая сводка ранних сцен ($trimmedCount скрытых реплик)]:")
                appendLine(compressedSummary)
                appendLine()
            }
            appendLine("[Последние сообщения (${selectedMessages.size}/${allMessages.size})]:")
            selectedMessages.forEach { msg ->
                val who = when (msg.role) {
                    MessageRole.USER -> "Игрок"
                    MessageRole.MODEL -> aggregate.character?.name ?: "Хроника"
                    MessageRole.SYSTEM_NOTE -> "Примечание"
                }
                appendLine("$who: ${msg.content.take(300)}${if (msg.content.length > 300) "..." else ""}")
            }
        }
        val l1Tokens = estimateTokens(l1Content)

        val warnings = detectContradictions(aggregate.memories, aggregate.customStats, aggregate.events)

        val layers = listOf(
            ContextLayerBreakdown("L1", "L1 • Недавние сообщения и сжатие", l1Tokens, l1Content),
            ContextLayerBreakdown("L2", "L2 • Долговременная память (${selectedMemories.size})", l2Tokens, l2Content),
            ContextLayerBreakdown("L3", "L3 • Персонаж и характеристики", l3Tokens, l3Content),
            ContextLayerBreakdown("L4", "L4 • Состояние мира, NPC и локации", l4Tokens, l4Content),
            ContextLayerBreakdown("L5", "L5 • События и хронология", l5Tokens, l5Content),
            ContextLayerBreakdown("L6", "L6 • Инструкции и ограничения", l6Tokens, l6Content)
        )

        val compiledSystemBlock = buildString {
            appendLine("=== L6: ИНСТРУКЦИИ И ГРАНИЦЫ ===")
            appendLine(l6Content)
            appendLine("\n=== L3: ОСНОВНОЙ ПЕРСОНАЖ ===")
            appendLine(l3Content)
            appendLine("\n=== L4: СОСТОЯНИЕ МИРА ===")
            appendLine(l4Content)
            appendLine("\n=== L5: СОБЫТИЯ И ХРОНОЛОГИЯ ===")
            appendLine(l5Content)
            appendLine("\n=== L2: ВАЖНЫЕ ВОСПОМИНАНИЯ ===")
            appendLine(l2Content)
            if (compressedSummary.isNotBlank()) {
                appendLine("\n=== СЖАТАЯ ИСТОРИЯ ПРЕДЫДУЩИХ СЦЕН ===")
                appendLine(compressedSummary)
            }
        }

        val totalTokens = l1Tokens + l2Tokens + l3Tokens + l4Tokens + l5Tokens + l6Tokens

        return CompiledContext(
            sessionTitle = session.title,
            modelContextWindow = modelContextWindow,
            configuredContextLimit = maxAllowedInput,
            totalEstimatedTokens = totalTokens,
            layers = layers,
            selectedMemories = selectedMemories,
            selectedMessages = selectedMessages,
            compressedOlderMessagesSummary = compressedSummary,
            warnings = warnings,
            compiledSystemBlock = compiledSystemBlock
        )
    }

    private fun buildL6Instructions(session: Session, character: CharacterProfile?): String {
        return buildString {
            if (session.openingSituation.isNotBlank()) {
                appendLine("Исходная сюжетная ситуация: ${session.openingSituation}")
            }
            if (character != null) {
                if (character.extraInstructions.isNotBlank()) {
                    appendLine("Дополнительные инструкции: ${character.extraInstructions}")
                }
                if (character.behaviorRules.isNotBlank()) {
                    appendLine("Правила поведения: ${character.behaviorRules}")
                }
                if (character.restrictions.isNotBlank()) {
                    appendLine("Ограничения: ${character.restrictions}")
                }
            }
        }.ifBlank { "Специальные пользовательские инструкции не заданы." }
    }

    private fun buildL3Character(character: CharacterProfile?, stats: List<CustomStat>): String {
        if (character == null) return "Основной персонаж не задан."
        return buildString {
            appendLine("Имя: ${character.name}${if (character.age.isNotBlank()) ", возраст: ${character.age}" else ""}")
            if (character.appearance.isNotBlank()) appendLine("Внешность: ${character.appearance}")
            if (character.origin.isNotBlank()) appendLine("Происхождение: ${character.origin}")
            if (character.biography.isNotBlank()) appendLine("Биография: ${character.biography}")
            if (character.traits.isNotBlank()) appendLine("Характер: ${character.traits}")
            if (character.temperament.isNotBlank()) appendLine("Темперамент: ${character.temperament}")
            if (character.psychology.isNotBlank()) appendLine("Психология: ${character.psychology}")
            if (character.behavior.isNotBlank()) appendLine("Поведение: ${character.behavior}")
            if (character.emotionalTraits.isNotBlank()) appendLine("Эмоции: ${character.emotionalTraits}")
            if (character.speechStyle.isNotBlank()) appendLine("Манера речи: ${character.speechStyle}")
            if (character.attitudeToUser.isNotBlank()) appendLine("Отношение к пользователю: ${character.attitudeToUser}")
            if (character.trustSummary.isNotBlank()) appendLine("Доверие: ${character.trustSummary}")
            if (character.affectionSummary.isNotBlank()) appendLine("Привязанность: ${character.affectionSummary}")
            if (character.conflicts.isNotBlank()) appendLine("Конфликты: ${character.conflicts}")
            if (character.npcRelationsSummary.isNotBlank()) appendLine("Связи с NPC: ${character.npcRelationsSummary}")
            if (character.abilities.isNotBlank()) appendLine("Способности: ${character.abilities}")
            if (character.skills.isNotBlank()) appendLine("Навыки: ${character.skills}")
            if (character.strengths.isNotBlank()) appendLine("Сила и преимущества: ${character.strengths}")
            if (stats.isNotEmpty()) {
                appendLine("Текущие характеристики:")
                stats.forEach { s ->
                    appendLine("- ${s.name}: ${s.value} (диапазон ${s.min}..${s.max})")
                }
            }
        }.trim()
    }

    private fun buildL4World(
        world: WorldState?,
        locations: List<LocationInfo>,
        npcs: List<Npc>
    ): String {
        return buildString {
            if (world != null) {
                appendLine("Мир: ${world.worldName} | Время мира: ${world.worldTime}")
                if (world.overview.isNotBlank()) appendLine("Описание: ${world.overview}")
                if (world.atmosphere.isNotBlank()) appendLine("Атмосфера: ${world.atmosphere}")
                if (world.activePlotSummary.isNotBlank()) appendLine("Текущая обстановка: ${world.activePlotSummary}")
            }
            if (locations.isNotEmpty()) {
                appendLine("Локации:")
                locations.take(8).forEach { loc ->
                    val currentTag = if (loc.isCurrent) "[ТЕКУЩАЯ] " else ""
                    appendLine("- $currentTag${loc.name}: ${loc.currentState}. ${loc.description}")
                }
            }
            if (npcs.isNotEmpty()) {
                appendLine("Активные NPC:")
                npcs.take(10).forEach { npc ->
                    appendLine("- ${npc.name} (${npc.role}, статус: ${npc.status}, доверие: ${npc.trustLevel}/100): к игроку — ${npc.relationshipToUser}; к герою — ${npc.relationshipToHero}")
                }
            }
        }.ifBlank { "Сведения о мире ещё не заполнены." }.trim()
    }

    private fun buildL5EventsAndTimeline(
        events: List<WorldEvent>,
        timeline: List<TimelineEntry>
    ): String {
        return buildString {
            if (events.isNotEmpty()) {
                appendLine("Последние события мира:")
                events.take(12).forEach { ev ->
                    appendLine("- [${ev.type.name} | ${ev.worldDate}] ${ev.title}: ${ev.description} (источник: ${ev.source})")
                }
            }
            if (timeline.isNotEmpty()) {
                appendLine("Ключевая хронология:")
                timeline.takeLast(10).forEach { tl ->
                    appendLine("- ${tl.worldDate}: ${tl.title} — ${tl.summary}")
                }
            }
        }.ifBlank { "События и хронология ещё пусты." }.trim()
    }

    internal fun buildCompressedHistory(trimmedMessages: List<Message>, existingSummary: String): String {
        val snippets = trimmedMessages.takeLast(8).joinToString(" | ") { msg ->
            val tag = if (msg.role == MessageRole.USER) "Игрок" else "Сцена"
            val clean = msg.content.replace("\n", " ").trim().take(120)
            "$tag: $clean"
        }
        return if (existingSummary.isNotBlank()) {
            "$existingSummary\nРанее в сценах: $snippets"
        } else {
            "Ранее в сценах: $snippets"
        }.take(1200)
    }

    internal fun detectContradictions(
        memories: List<MemoryFact>,
        stats: List<CustomStat>,
        events: List<WorldEvent>
    ): List<ContextWarning> {
        val warnings = mutableListOf<ContextWarning>()
        stats.forEach { stat ->
            if (stat.value < stat.min || stat.value > stat.max) {
                warnings.add(
                    ContextWarning(
                        title = "Характеристика вне диапазона: ${stat.name}",
                        detail = "Текущее значение ${stat.value} выходит за пределы [${stat.min}..${stat.max}]."
                    )
                )
            }
        }
        // Check potential negation/polarity contradictions among memories sharing keywords
        val positiveMarkers = setOf("жив", "союзник", "доверяет", "открыт", "мир", "alive", "ally", "trusts")
        val negativeMarkers = setOf("мёртв", "погиб", "враг", "предал", "закрыт", "война", "dead", "enemy", "betrayed")
        for (i in memories.indices) {
            for (j in i + 1 until memories.size) {
                val a = memories[i]
                val b = memories[j]
                val wordsA = tokenizeKeywords(a.fact)
                val wordsB = tokenizeKeywords(b.fact)
                val shared = wordsA.intersect(wordsB).filter { it.length >= 4 }
                if (shared.isNotEmpty()) {
                    val aPos = wordsA.any { it in positiveMarkers }
                    val aNeg = wordsA.any { it in negativeMarkers }
                    val bPos = wordsB.any { it in positiveMarkers }
                    val bNeg = wordsB.any { it in negativeMarkers }
                    if ((aPos && bNeg) || (aNeg && bPos)) {
                        warnings.add(
                            ContextWarning(
                                title = "Возможный конфликт фактов памяти",
                                detail = "«${a.fact.take(60)}» и «${b.fact.take(60)}» содержат противоположные маркеры (${shared.take(2).joinToString()})."
                            )
                        )
                    }
                }
            }
        }
        if (events.count { !it.isResolved && it.type == WorldEventType.RUMOR } >= 6) {
            warnings.add(
                ContextWarning(
                    title = "Много неподтверждённых слухов",
                    detail = "В панели мира накопилось 6+ активных слухов — рассмотрите архивирование или подтверждение ключевых."
                )
            )
        }
        return warnings.distinctBy { it.title + it.detail }
    }

    private fun tokenizeKeywords(text: String): Set<String> {
        return text.lowercase()
            .split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.length >= 3 }
            .toSet()
    }
}
