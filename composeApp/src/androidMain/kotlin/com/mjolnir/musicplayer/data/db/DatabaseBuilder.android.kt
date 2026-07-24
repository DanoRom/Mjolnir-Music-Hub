package com.mjolnir.musicplayer.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Android Room builder. The shared [buildMjolnirDatabase] then attaches the
 * bundled SQLite driver and IO dispatcher.
 */
fun getDatabaseBuilder(context: Context): RoomDatabase.Builder<MjolnirDatabase> {
    val appContext = context.applicationContext
    val dbFile = appContext.getDatabasePath(MjolnirDatabase.NAME)
    return Room.databaseBuilder<MjolnirDatabase>(
        context = appContext,
        name = dbFile.absolutePath,
    )
}
