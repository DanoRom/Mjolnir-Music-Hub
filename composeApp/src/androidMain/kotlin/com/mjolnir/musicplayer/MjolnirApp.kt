package com.mjolnir.musicplayer

import android.app.Application
import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.audio.EqAudioProcessor
import com.mjolnir.musicplayer.data.albumart.ArtWorker
import com.mjolnir.musicplayer.data.albumart.MusicBrainzClient
import com.mjolnir.musicplayer.data.db.buildMjolnirDatabase
import com.mjolnir.musicplayer.data.db.getDatabaseBuilder
import com.mjolnir.musicplayer.data.metadata.AndroidMediaSource
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.platform.AndroidArt
import com.mjolnir.musicplayer.platform.AndroidSettings
import com.mjolnir.musicplayer.player.AndroidPlayer
import com.mjolnir.musicplayer.ui.components.ArtLoader
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Owns the objects shared by the activity and the playback service. */
class MjolnirApp : Application() {

    private val equalizer = BiquadEqualizer()
    val eqProcessor = EqAudioProcessor(equalizer)
    val player by lazy { AndroidPlayer(this) }
    val settings by lazy { AndroidSettings(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        val preferences = Preferences(settings)
        val db = buildMjolnirDatabase(getDatabaseBuilder(this))
        val art = AndroidArt(this)
        graph = AppGraph(
            library = Library(
                db, AndroidMediaSource(this),
                ArtWorker(db.libraryDao(), art, MusicBrainzClient(HttpClient(OkHttp))),
                scope,
                fetchCovers = { preferences.onlineCovers },
            ),
            engine = player,
            db = db,
            art = ArtLoader(art::decode),
            // Created here, not with the screen, so saved EQ settings also
            // apply when only the playback service is running.
            equalizer = equalizer,
            settings = settings,
            preferences = preferences,
            scope = scope,
        )
    }
}
