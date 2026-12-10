package com.example

import com.example.core.model.WorldEventType
import com.example.response_parser.ResponseParser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponseParserTest {

    private val parser = ResponseParser()

    @Test
    fun `parse extracts narrative and structured worldUpdates from fenced JSON`() {
        val raw = """
            ```json
            {
              "narrative": "Дождь усилился, и фонари отражались в тёмной мостовой.",
              "worldUpdates": {
                "worldTime": "День 2, Полночь",
                "newEvents": [
                  {
                    "type": "RUMOR",
                    "title": "Пропажа стражи",
                    "description": "Говорят, у южных ворот исчез патруль.",
                    "worldDate": "День 2",
                    "source": "Трактирщик",
                    "relatedEntities": ["Южные ворота"]
                  }
                ],
                "statChanges": [
                  { "name": "Trust", "delta": 10, "reason": "Честный ответ" }
                ]
              }
            }
            ```
        """.trimIndent()

        val parsed = parser.parse(raw)
        assertTrue(parsed.isStructuredJsonValid)
        assertEquals("Дождь усилился, и фонари отражались в тёмной мостовой.", parsed.narrative)
        assertEquals("День 2, Полночь", parsed.worldUpdates.worldTime)
        assertEquals(1, parsed.worldUpdates.newEvents.size)
        assertEquals(WorldEventType.RUMOR, parsed.worldUpdates.newEvents.first().type)
        assertEquals(10, parsed.worldUpdates.statChanges.first().delta)
    }

    @Test
    fun `parse falls back safely when response is plain text`() {
        val raw = "Она тихо приоткрыла дверь и выглянула в коридор."
        val parsed = parser.parse(raw)
        assertFalse(parsed.isStructuredJsonValid)
        assertEquals(raw, parsed.narrative)
        assertTrue(parsed.worldUpdates.isEmpty())
    }

    @Test
    fun `extractStreamingNarrative extracts partial prose without JSON syntax`() {
        val partial = """{"narrative": "Первая строка\n\"Цитата\" и продолжение"""
        val extracted = parser.extractStreamingNarrative(partial)
        assertEquals("Первая строка\n\"Цитата\" и продолжение", extracted)
    }

    @Test
    fun `parse recovers clean narrative from truncated JSON response`() {
        val truncated = """
            ```json
            {
              "narrative": "Ветер принес запах озона и далёких колоколов.\n— Держись ближе, — прошептала она.",
              "worldUpdates": {
                "worldTime": "День 2
        """.trimIndent()

        val parsed = parser.parse(truncated)
        assertFalse(parsed.isStructuredJsonValid)
        assertEquals(
            "Ветер принес запах озона и далёких колоколов.\n— Держись ближе, — прошептала она.",
            parsed.narrative
        )
        assertTrue(parsed.worldUpdates.isEmpty())
    }
}
