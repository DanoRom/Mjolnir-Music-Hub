package com.mjolnir.musicplayer.di

import android.content.Context
import androidx.room.Room
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.metadata.LibraryScanner
import com.mjolnir.musicplayer.data.metadata.MetadataParser
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MjolnirDatabase =
        Room.databaseBuilder(context, MjolnirDatabase::class.java, MjolnirDatabase.NAME)
            // WAL + async queries keep the UI responsive during large scans.
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    @Singleton
    fun provideMetadataParser(@ApplicationContext context: Context): MetadataParser =
        MetadataParser(context)

    @Provides
    @Singleton
    fun provideLibraryScanner(
        @ApplicationContext context: Context,
        db: MjolnirDatabase,
        parser: MetadataParser,
    ): LibraryScanner = LibraryScanner(context, db, parser)
}
