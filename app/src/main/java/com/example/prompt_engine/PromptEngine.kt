package com.example.prompt_engine

import com.example.ai.AIGenerationRequest
import com.example.ai.AITurn
import com.example.context_engine.CompiledContext
import com.example.core.model.AppLanguage
import com.example.core.model.MessageRole
import com.example.core.model.ResponseLength
import com.example.core.model.Session

enum class GenerationMode {
    NORMAL,
    REGENERATE,
    CONTINUE
}

class PromptEngine {

    fun buildRequest(
        session: Session,
        apiKey: String,
        compiledContext: CompiledContext,
        userInput: String,
        language: AppLanguage,
        mode: GenerationMode = GenerationMode.NORMAL
    ): AIGenerationRequest {
        val lengthInstruction = when (session.generationConfig.responseLength) {
            ResponseLength.SHORT -> "Длина ответа: КОРОТКАЯ (1–2 ёмких литературных абзаца, ~120–220 слов)."
            ResponseLength.MEDIUM -> "Длина ответа: СРЕДНЯЯ (3–5 детальных литературных абзацев, ~250–450 слов)."
            ResponseLength.LONG -> "Длина ответа: ДЛИННАЯ (развёрнутая глубокая сцена, 6+ абзацев, ~500–900 слов)."
            ResponseLength.ADAPTIVE -> "Длина ответа: АДАПТИВНАЯ (соразмерна драматическому темпу и масштабу хода пользователя)."
        }

        val languageRule = when (language) {
            AppLanguage.RU -> "Язык повествования: русский (если пользователь сам не пишет на другом языке)."
            AppLanguage.EN -> "Narrative language: English (unless the user writes in another language)."
        }

        val systemPrompt = buildString {
            appendLine("Ты — литературный движок интерактивного ролевого повествования CHRONICLE (формат NOVEL).")
            appendLine(languageRule)
            appendLine(lengthInstruction)
            appendLine()
            appendLine("КРИТИЧЕСКИЕ ПРАВИЛА ПОВЕСТВОВАНИЯ:")
            appendLine("1. Пиши богатой, атмосферной художественной прозой с живыми диалогами, микроэмоциями и деталями окружения.")
            appendLine("2. Строго сохраняй характер персонажа, преемственность сцен, логику мира и последствия прошлых событий.")
            appendLine("3. НИКОГДА не повторяй дословно прошлые описания и клише.")
            appendLine("4. АБСОЛЮТНЫЙ ЗАПРЕТ на управление персонажем пользователя (no godmodding): не описывай мысли, решения, слова или действия игрока, кроме прямой реакции мира и персонажей на уже совершённый игроком ход.")
            appendLine("5. Помещай художественный текст ТОЛЬКО в поле \"narrative\", а структурные сдвиги мира — в \"worldUpdates\".")
            appendLine()
            appendLine(compiledContext.compiledSystemBlock)
            appendLine()
            appendLine("ФОРМАТ ОТВЕТА (СТРОГО ОДИН JSON-ОБЪЕКТ БЕЗ ПОЯСНЕНИЙ ВНЕ JSON):")
            appendLine(
                """
                {
                  "narrative": "Художественный литературный ответ от лица сцены и персонажа...",
                  "worldUpdates": {
                    "worldTime": "Актуальное время мира (если сдвинулось, иначе пусто)",
                    "overviewDelta": "Краткое обновление общей обстановки (если изменилась)",
                    "newEvents": [
                      {
                        "type": "CONFIRMED | BACKGROUND | RUMOR",
                        "title": "Краткий заголовок",
                        "description": "Что произошло",
                        "worldDate": "Игровая дата/время",
                        "source": "Источник сведений",
                        "relatedEntities": ["Имя или локация"]
                      }
                    ],
                    "npcUpdates": [
                      {
                        "name": "Имя NPC",
                        "role": "Роль",
                        "status": "Состояние",
                        "relationshipToUser": "Отношение к игроку",
                        "relationshipToHero": "Отношение к герою",
                        "notes": "Заметки",
                        "trustDelta": 0
                      }
                    ],
                    "locationUpdates": [
                      {
                        "name": "Название локации",
                        "description": "Описание",
                        "currentState": "Текущее состояние",
                        "activeEventsNote": "Что происходит сейчас",
                        "isCurrent": true
                      }
                    ],
                    "timelineEntries": [
                      {
                        "worldDate": "Дата/время мира",
                        "title": "Веха сюжета",
                        "summary": "Суть произошедшего",
                        "relatedEntities": []
                      }
                    ],
                    "memoryFacts": [
                      {
                        "category": "Факт / Обещание / Тайна / Событие",
                        "fact": "Чёткая формулировка важного факта",
                        "importance": 75,
                        "keywords": ["ключевое_слово"]
                      }
                    ],
                    "statChanges": [
                      {
                        "name": "Точное название существующей характеристики",
                        "delta": 5,
                        "reason": "Причина изменения"
                      }
                    ]
                  }
                }
                """.trimIndent()
            )
        }

        val turns = mutableListOf<AITurn>()
        compiledContext.selectedMessages.forEach { msg ->
            when (msg.role) {
                MessageRole.USER -> turns.add(AITurn("user", msg.content))
                MessageRole.MODEL -> turns.add(AITurn("model", msg.content))
                MessageRole.SYSTEM_NOTE -> turns.add(AITurn("user", "[Примечание мастера]: ${msg.content}"))
            }
        }

        when (mode) {
            GenerationMode.NORMAL -> {
                if (userInput.isNotBlank()) {
                    turns.add(AITurn("user", userInput.trim()))
                } else if (turns.isEmpty()) {
                    turns.add(
                        AITurn(
                            "user",
                            "Начни первую литературную сцену истории, опираясь на исходную ситуацию мира и образ персонажа."
                        )
                    )
                }
            }
            GenerationMode.REGENERATE -> {
                if (turns.isEmpty()) {
                    turns.add(AITurn("user", "Начни первую сцену истории."))
                }
            }
            GenerationMode.CONTINUE -> {
                turns.add(
                    AITurn(
                        "user",
                        "[Продолжи сцену естественно с того места, где оборвалось повествование, не пересказывая уже написанное.]"
                    )
                )
            }
        }

        return AIGenerationRequest(
            apiKey = apiKey,
            modelId = session.generationConfig.modelId,
            systemInstruction = systemPrompt,
            turns = turns,
            temperature = session.generationConfig.temperature,
            topP = session.generationConfig.topP,
            maxOutputTokens = session.generationConfig.maxOutputTokens,
            useStructuredJson = session.generationConfig.useStructuredJson
        )
    }
}
