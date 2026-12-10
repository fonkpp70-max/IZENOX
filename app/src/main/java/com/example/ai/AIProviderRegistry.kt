package com.example.ai

import com.example.ai.providers.GeminiProvider

class AIProviderRegistry(
    providers: List<AIProvider> = listOf(GeminiProvider())
) {
    private val map = providers.associateBy { it.id }

    fun getAllProviders(): List<AIProvider> = map.values.toList()

    fun getProvider(providerId: String): AIProvider =
        map[providerId] ?: map.values.first()
}
