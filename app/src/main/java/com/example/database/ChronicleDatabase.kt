package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SessionEntity::class,
        CharacterEntity::class,
        CustomStatEntity::class,
        MessageEntity::class,
        WorldStateEntity::class,
        WorldEventEntity::class,
        NpcEntity::class,
        LocationEntity::class,
        TimelineEntryEntity::class,
        MemoryFactEntity::class,
        WorldChangeRecordEntity::class,
        SessionSnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChronicleDatabase : RoomDatabase() {
    abstract fun chronicleDao(): ChronicleDao

    companion object {
        @Volatile
        private var INSTANCE: ChronicleDatabase? = null

        fun getInstance(context: Context): ChronicleDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChronicleDatabase::class.java,
                    "chronicle_engine.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
