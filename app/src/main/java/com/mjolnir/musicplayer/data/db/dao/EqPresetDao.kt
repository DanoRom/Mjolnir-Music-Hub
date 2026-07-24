package com.mjolnir.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mjolnir.musicplayer.data.db.entity.EqPresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EqPresetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: EqPresetEntity): Long

    @Query("SELECT * FROM eq_presets ORDER BY is_builtin DESC, name")
    fun observeAll(): Flow<List<EqPresetEntity>>

    @Query("SELECT COUNT(*) FROM eq_presets WHERE is_builtin = 1")
    suspend fun builtinCount(): Int
}
