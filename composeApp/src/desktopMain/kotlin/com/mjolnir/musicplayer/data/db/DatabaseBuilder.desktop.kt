package com.mjolnir.musicplayer.data.db

import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

/**
 * Desktop Room builder. The database lives under the user's home in a
 * per-app data directory (e.g. `~/.mjolnir/mjolnir.db`). The shared
 * [buildMjolnirDatabase] then attaches the bundled SQLite driver.
 */
fun getDatabaseBuilder(): RoomDatabase.Builder<MjolnirDatabase> {
    val dataDir = File(System.getProperty("user.home"), ".mjolnir").apply { mkdirs() }
    val dbFile = File(dataDir, MjolnirDatabase.NAME)
    return Room.databaseBuilder<MjolnirDatabase>(name = dbFile.absolutePath)
}
