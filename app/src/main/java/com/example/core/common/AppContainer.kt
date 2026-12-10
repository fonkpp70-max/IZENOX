package com.example.core.common

import android.content.Context
import com.example.ai.AIProviderRegistry
import com.example.context_engine.ContextEngine
import com.example.core.prefs.AppPreferences
import com.example.core.security.AndroidKeystoreApiKeyVault
import com.example.core.security.ApiKeyVault
import com.example.database.ChronicleDatabase
import com.example.database.ChronicleRepository
import com.example.prompt_engine.PromptEngine
import com.example.response_parser.ResponseParser
import com.example.storage.ChronicleStorageManager
import com.example.storage.SnapshotManager
import com.example.world_engine.WorldEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences = AppPreferences(appContext)
    val apiKeyVault: ApiKeyVault = AndroidKeystoreApiKeyVault(appContext)
    val database = ChronicleDatabase.getInstance(appContext)
    val repository = ChronicleRepository(database.chronicleDao(), apiKeyVault)

    val providerRegistry = AIProviderRegistry()
    val contextEngine = ContextEngine()
    val promptEngine = PromptEngine()
    val responseParser = ResponseParser()
    val worldEngine = WorldEngine(repository)

    val snapshotManager = SnapshotManager(repository)
    val storageManager = ChronicleStorageManager(appContext, repository)
    val networkMonitor = NetworkMonitor(appContext)
}
