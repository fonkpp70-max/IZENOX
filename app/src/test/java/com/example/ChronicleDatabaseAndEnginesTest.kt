package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.*
import com.example.core.security.ApiKeyVault
import com.example.database.ChronicleDatabase
import com.example.database.ChronicleRepository
import com.example.response_parser.*
import com.example.storage.ChronicleStorageManager
import com.example.storage.SnapshotManager
import com.example.world_engine.WorldEngine
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChronicleDatabaseAndEnginesTest {

    private class FakeApiKeyVault : ApiKeyVault {
        private val keys = mutableMapOf<String, String>()
        override fun saveApiKey(sessionId: String, rawApiKey: String) {
            if (rawApiKey.isBlank()) keys.remove(sessionId) else keys[sessionId] = rawApiKey
        }
        override fun getApiKey(sessionId: String): String? = keys[sessionId]
        override fun hasApiKey(sessionId: String): Boolean = keys.containsKey(sessionId)
        override fun getMaskedApiKey(sessionId: String): String? = keys[sessionId]?.let { ApiKeyVault.maskKey(it) }
        override fun deleteApiKey(sessionId: String) { keys.remove(sessionId) }
        override fun duplicateApiKey(fromSessionId: String, toSessionId: String) {
            keys[fromSessionId]?.let { keys[toSessionId] = it }
        }
    }

    private lateinit var db: ChronicleDatabase
    private lateinit var vault: FakeApiKeyVault
    private lateinit var repository: ChronicleRepository
    private lateinit var worldEngine: WorldEngine
    private lateinit var snapshotManager: SnapshotManager
    private lateinit var storageManager: ChronicleStorageManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChronicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vault = FakeApiKeyVault()
        repository = ChronicleRepository(db.chronicleDao(), vault)
        worldEngine = WorldEngine(repository)
        snapshotManager = SnapshotManager(repository)
        storageManager = ChronicleStorageManager(context, repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deleting one session preserves other sessions and exports never leak API key`() = runTest {
        val s1 = Session("s1", "Хроника 1", "Мир А", "Описание А", "Старт А")
        val s2 = Session("s2", "Хроника 2", "Мир Б", "Описание Б", "Старт Б")
        repository.createSession(s1, CharacterProfile("c1", "s1", "Герой 1"), emptyList(), "SECRET_KEY_ONE_9999")
        repository.createSession(s2, CharacterProfile("c2", "s2", "Герой 2"), emptyList(), "SECRET_KEY_TWO_8888")

        repository.appendMessage(Message("m1", "s1", "main", MessageRole.USER, "Привет", 1))
        val txtResult = storageManager.exportChatTxt("s1").getOrThrow()
        assertFalse(txtResult.contains("SECRET_KEY_ONE_9999"))

        repository.deleteSession("s1")
        assertNull(repository.getSessionOnce("s1"))
        assertFalse(vault.hasApiKey("s1"))
        assertNotNull(repository.getSessionOnce("s2"))
        assertTrue(vault.hasApiKey("s2"))
    }

    @Test
    fun `worldEngine clamps stats, rejects unknown stats, and undo reverts state`() = runTest {
        val s1 = Session("s1", "Цитадель", "Аркадия", "Тёмное фэнтези", "У ворот")
        val stats = listOf(CustomStat("st1", "s1", "Trust", value = 35, min = 0, max = 100))
        repository.createSession(s1, CharacterProfile("c1", "s1", "Рем"), stats, "KEY")

        val patch = WorldUpdatePatch(
            worldTime = "День 1, Полночь",
            newEvents = listOf(
                ProposedEvent(WorldEventType.CONFIRMED, "Открытие ворот", "Стража пропустила путников", "День 1", "Сцена", listOf("Рем"))
            ),
            statChanges = listOf(
                ProposedStatChange("Trust", 999, "Огромное доверие"),
                ProposedStatChange("UnknownStat", 10, "Несуществующая")
            ),
            memoryFacts = listOf(
                ProposedMemoryFact("Обещание", "Рем поклялась защищать путника.", 95, listOf("клятва"))
            )
        )

        val outcome = worldEngine.applyPatch("s1", "msg1", patch)
        assertNotNull(outcome.changeRecord)
        assertTrue(outcome.rejectedNotes.any { it.contains("UnknownStat") })

        val updatedStat = repository.getCustomStatsOnce("s1").first()
        assertEquals(100, updatedStat.value) // Clamped to max=100
        assertEquals(1, repository.getWorldEventsOnce("s1").size)
        assertEquals(1, repository.getMemoriesOnce("s1").size)

        // Undo must restore Trust back to 35 and remove added event/memory
        worldEngine.undoChangeRecord(outcome.changeRecord!!.id).getOrThrow()
        assertEquals(35, repository.getCustomStatsOnce("s1").first().value)
        assertTrue(repository.getWorldEventsOnce("s1").isEmpty())
        assertTrue(repository.getMemoriesOnce("s1").isEmpty())
    }

    @Test
    fun `snapshot creates non-destructive branch and preserves original branch`() = runTest {
        val s1 = Session("s1", "Выбор", "Мир", "Описание", "Старт")
        repository.createSession(s1, CharacterProfile("c1", "s1", "Герой"), emptyList(), "KEY")
        repository.appendMessage(Message("m1", "s1", "main", MessageRole.USER, "Сообщение 1", 1))
        repository.appendMessage(Message("m2", "s1", "main", MessageRole.MODEL, "Ответ 1", 2))

        val snap = snapshotManager.createSnapshot("s1", "Точка развилки")!!
        // Continue original branch further
        repository.appendMessage(Message("m3", "s1", "main", MessageRole.USER, "Сообщение 2 в main", 3))
        assertEquals(3, repository.getMessagesOnce("s1", "main").size)

        // Restore snapshot into new branch
        val newBranchId = snapshotManager.restoreAsNewBranch(snap.id, "Альтернатива").getOrThrow()
        assertNotEquals("main", newBranchId)
        assertEquals(2, repository.getMessagesOnce("s1", newBranchId).size)
        // Original branch remains intact!
        assertEquals(3, repository.getMessagesOnce("s1", "main").size)
    }
}
