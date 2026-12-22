package com.mjolnir.musicplayer.data.db

import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

fun getDatabaseBuilder(dir: File): RoomDatabase.Builder<MjolnirDatabase> {
    dir.mkdirs()
    return Room.databaseBuilder<MjolnirDatabase>(name = File(dir, MjolnirDatabase.NAME).absolutePath)
}
