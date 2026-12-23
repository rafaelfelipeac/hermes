package com.rafaelfelipeac.hermes.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.rafaelfelipeac.hermes.core.database.HermesDatabase.Companion.DATABASE_VERSION
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionDao
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionEntity
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryDao
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryEntity
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeDao
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeEntity
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeProgressEntryEntity
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteDao
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteEntity
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordDao
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordEntryEntity
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordFamilyEntity
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutDao
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutEntity

@Database(
    entities = [
        WorkoutEntity::class,
        UserActionEntity::class,
        CategoryEntity::class,
        ChallengeEntity::class,
        ChallengeProgressEntryEntity::class,
        PersonalRecordFamilyEntity::class,
        PersonalRecordEntryEntity::class,
        KnowledgeNoteEntity::class,
    ],
    version = DATABASE_VERSION,
)
@TypeConverters(LocalDateConverters::class)
abstract class HermesDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao

    abstract fun userActionDao(): UserActionDao

    abstract fun categoryDao(): CategoryDao

    abstract fun challengeDao(): ChallengeDao

    abstract fun personalRecordDao(): PersonalRecordDao

    abstract fun knowledgeNoteDao(): KnowledgeNoteDao

    companion object {
        private const val DATABASE_VERSION = 10
    }
}
