package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A persisted equalizer configuration. Ships with the curated genre presets and
 * also stores any user-created custom curves.
 *
 * [band_gains_millibels] is a comma-separated list of per-band gains in
 * millibels (Android's `AudioEffect` unit), ordered low → high frequency.
 */
@Entity(
    tableName = "eq_presets",
    indices = [Index(value = ["name"], unique = true)],
)
data class EqPresetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val band_gains_millibels: String,
    val bass_boost_strength: Int = 0,   // 0..1000 (AudioEffect strength scale)
    val is_builtin: Boolean = false,
)
