package com.mjolnir.musicplayer.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/**
 * Minimal transport bar: pick a local audio file (Storage Access Framework —
 * no runtime permission needed) and play/pause it. Sits above the equalizer
 * so the DSP has real audio to act on.
 */
@Composable
fun PlayerBar(controller: PlayerController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val nowPlaying by controller.nowPlaying.collectAsStateWithLifecycle()
    val isPlaying by controller.isPlaying.collectAsStateWithLifecycle()

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val name = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "Track"
        controller.play(uri, name)
    }

    Row(
        modifier = modifier
            .background(MjolnirPalette.MidnightBlue)
            .border(BorderStroke(1.dp, MjolnirPalette.BurgundyRed))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = nowPlaying ?: "No track loaded",
                color = MjolnirPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = { controller.togglePlayPause() },
            enabled = nowPlaying != null,
            colors = ButtonDefaults.buttonColors(containerColor = MjolnirPalette.BurgundyRed),
        ) {
            Text(if (isPlaying) "Pause" else "Play")
        }
        Button(
            onClick = { pickLauncher.launch(arrayOf("audio/*")) },
            colors = ButtonDefaults.buttonColors(containerColor = MjolnirPalette.FerrariRed),
            modifier = Modifier.padding(start = 8.dp),
        ) {
            Text("Choose Song")
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
    }
    return null
}
