package com.rafaelfelipeac.hermes.core.di

import android.content.Context
import androidx.room.Room
import com.rafaelfelipeac.hermes.core.database.ALL_MIGRATIONS
import com.rafaelfelipeac.hermes.core.database.HermesDatabase
import com.rafaelfelipeac.hermes.core.useraction.data.local.UserActionDao
import com.rafaelfelipeac.hermes.features.categories.data.local.CategoryDao
import com.rafaelfelipeac.hermes.features.challenges.data.local.ChallengeDao
import com.rafaelfelipeac.hermes.features.knowledge.data.local.KnowledgeNoteDao
import com.rafaelfelipeac.hermes.features.personalrecords.data.local.PersonalRecordDao
import com.rafaelfelipeac.hermes.features.weeklytraining.data.local.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): HermesDatabase {
        val builder =
            Room.databaseBuilder(
                context,
                HermesDatabase::class.java,
                DATABASE_NAME,
            )

        ALL_MIGRATIONS.forEach { migration ->
            builder.addMigrations(migration)
        }

        return builder.build()
    }

    @Provides
    fun provideWorkoutDao(database: HermesDatabase): WorkoutDao {
        return database.workoutDao()
    }

    @Provides
    fun provideKnowledgeNoteDao(database: HermesDatabase): KnowledgeNoteDao = database.knowledgeNoteDao()

    @Provides
    fun provideUserActionDao(database: HermesDatabase): UserActionDao {
        return database.userActionDao()
    }

    @Provides
    fun provideCategoryDao(database: HermesDatabase): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    fun provideChallengeDao(database: HermesDatabase): ChallengeDao {
        return database.challengeDao()
    }

    @Provides
    fun providePersonalRecordDao(database: HermesDatabase): PersonalRecordDao {
        return database.personalRecordDao()
    }
}

private const val DATABASE_NAME = "hermes.db"
