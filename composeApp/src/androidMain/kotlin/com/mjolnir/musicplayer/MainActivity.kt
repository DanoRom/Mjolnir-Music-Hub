package com.mjolnir.musicplayer

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mjolnir.musicplayer.platform.audioPermission
import com.mjolnir.musicplayer.ui.App
import com.mjolnir.musicplayer.ui.library.LibraryAccess

class MainActivity : ComponentActivity() {

    private val app get() = application as MjolnirApp
    private var granted by mutableStateOf(false)

    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        // Once refused for good, Android no longer asks; only its settings can help.
        if (!ok && !shouldShowRequestPermissionRationale(audioPermission)) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.player.whenReady { if (app.graph.player.state.value.queue.isEmpty()) app.graph.player.restoreSession(app.graph.library) }
        val transparent = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(transparent, transparent)
        setContent {
            val navigator = app.graph.navigator
            BackHandler(enabled = navigator.canGoBack) { navigator.back() }
            App(
                app.graph,
                LibraryAccess(
                    granted = granted,
                    message = if (granted) "No music found on this phone. Copy some songs to it, then search again."
                    else "Allow access to your music so Mjolnir can play it.",
                    actionLabel = if (granted) "Search again" else "Allow access",
                    onAction = { if (granted) app.graph.library.refresh() else askPermission.launch(audioPermission) },
                ),
                Modifier.safeDrawingPadding(),
            )
        }
    }

    override fun onStart() {
        super.onStart()
        app.player.connect()
        granted = checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) app.graph.library.refresh() // picks up songs added meanwhile
    }

    override fun onResume() {
        super.onResume()
        // The permission dialog pauses the activity without stopping it.
        if (!granted && checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED) {
            granted = true
            app.graph.library.refresh()
        }
    }

    override fun onDestroy() {
        app.player.disconnect()
        super.onDestroy()
    }
}
