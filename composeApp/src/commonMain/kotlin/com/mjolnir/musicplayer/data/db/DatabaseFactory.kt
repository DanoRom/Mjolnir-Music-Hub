package com.mjolnir.musicplayer.data.db

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

/**
 * Finishes building the database from a platform-provided [RoomDatabase.Builder].
 * Each platform supplies the builder (Android needs a `Context`; desktop needs a
 * file path); this shared step wires the bundled SQLite driver and the IO
 * coroutine dispatcher so queries never block the UI thread.
 */
fun buildMjolnirDatabase(builder: RoomDatabase.Builder<MjolnirDatabase>): MjolnirDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
