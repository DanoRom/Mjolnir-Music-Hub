# Keep Room entity/DAO metadata.
-keep class com.mjolnir.musicplayer.data.db.** { *; }

# Moshi reflective adapters for the cover-art API models.
-keep class com.mjolnir.musicplayer.data.albumart.** { *; }
-keepclassmembers class kotlin.Metadata { *; }

# Media3 / ExoPlayer.
-dontwarn androidx.media3.**
