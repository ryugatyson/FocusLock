package com.focuslock.di

import android.content.Context
import androidx.room.Room
import com.focuslock.data.local.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): FocusDatabase =
        Room.databaseBuilder(context, FocusDatabase::class.java, "focuslock.db")
            .addMigrations(MIGRATION_1_2)
            .addCallback(LockTriggers)
            .build()

    @Provides fun sessionDao(db: FocusDatabase): SessionDao = db.sessionDao()
}
