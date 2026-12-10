package com.example

import com.example.context_engine.ContextEngine
import com.example.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ContextEngineTest {

    private val engine = ContextEngine()

    @Test
    fun `compile respects token budget, compresses older messages, and detects contradictions`() {
        val longText = "А".repeat(1400)
        val messages = (1..12).map { idx ->
            Message(
                id = "m$idx",
                sessionId = "s1",
                role = if (idx % 2 == 1) MessageRole.USER else MessageRole.MODEL,
                content = "Сцена $idx: $longText",
                sequenceOrder = idx
            )
        }
        val memories = listOf(
            MemoryFact("mem1", "s1", "Статус", "Капитан Алрик жив и скрывается в порту.", importance = 85, isPinned = true, keywords = listOf("алрик", "порт")),
            MemoryFact("mem2", "s1", "Слух", "Капитан Алрик мёртв после осады башни.", importance = 70, isPinned = false, keywords = listOf("алрик", "башня"))
        )
        val stats = listOf(
            CustomStat("st1", "s1", "Trust", value = 120, min = 0, max = 100) // Out of bounds test
        )
        val session = Session(
            id = "s1",
            title = "Ночной порт",
            worldName = "Элдория",
            worldSummary = "Мрачный портовый город.",
            openingSituation = "Встреча на причале.",
            generationConfig = GenerationConfig(contextTokenLimit = 4096, maxOutputTokens = 1024)
        )
        val character = CharacterProfile(
            id = "c1",
            sessionId = "s1",
            name = "Лира",
            traits = "Осторожная",
            extraInstructions = "Не раскрывать тайну печати раньше времени."
        )
        val aggregate = SessionAggregate(
            session = session,
            character = character,
            customStats = stats,
            messages = messages,
            worldState = WorldState("s1", "Элдория", "Мрачный город", "День 2, Ночь"),
            events = emptyList(),
            npcs = emptyList(),
            locations = emptyList(),
            timeline = emptyList(),
            memories = memories,
            changeRecords = emptyList(),
            snapshots = emptyList()
        )

        val compiled = engine.compile(aggregate, "Что известно про Алрик в порту?", modelContextWindow = 32768)

        assertEquals(6, compiled.layers.size)
        assertTrue(compiled.selectedMessages.size < messages.size)
        assertTrue(compiled.compressedOlderMessagesSummary.isNotBlank())
        assertTrue(compiled.selectedMemories.any { it.id == "mem1" })
        assertTrue(compiled.warnings.any { it.title.contains("диапазона") })
        assertTrue(compiled.warnings.any { it.title.contains("конфликт") })
        assertTrue(compiled.compiledSystemBlock.contains("Лира"))
    }
}
