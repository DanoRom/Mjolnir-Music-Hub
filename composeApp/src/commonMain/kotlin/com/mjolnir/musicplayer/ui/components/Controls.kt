package com.mjolnir.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.audio.SpectrumTap
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FilledAction(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(MjolnirPalette.Highlight, MjolnirPalette.JetBlack),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun QuietAction(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MjolnirPalette.TextPrimary),
        border = androidx.compose.foundation.BorderStroke(1.dp, MjolnirPalette.HighlightDark),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun IconAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    IconButton(onClick, modifier) {
        Icon(icon, label, Modifier.size(size), if (active) MjolnirPalette.Highlight else MjolnirPalette.TextPrimary)
    }
}

/** One of several choices, or a switchable option. */
@Composable
fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) MjolnirPalette.Highlight else MjolnirPalette.MidnightBlue)
            .border(1.dp, if (selected) MjolnirPalette.Highlight else MjolnirPalette.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = if (selected) MjolnirPalette.JetBlack else MjolnirPalette.TextPrimary,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), MjolnirPalette.TextPrimary, 19.sp, fontWeight = FontWeight.Bold)
        if (action != null) {
            Text(
                action, Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(8.dp),
                MjolnirPalette.Highlight, 13.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Centred explanation for an empty screen, with a way forward. */
@Composable
fun Message(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MjolnirMark(Modifier.size(96.dp))
        Spacer(Modifier.height(20.dp))
        Text(text, color = MjolnirPalette.TextPrimary, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            FilledAction(action, onClick = onAction)
        }
    }
}

@Composable
fun TextInput(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    /** Ready to type as soon as it appears. */
    focus: Boolean = false,
    onDone: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MjolnirPalette.MidnightBlue)
            .border(1.dp, MjolnirPalette.Divider, shape)
            .padding(start = 14.dp, end = 4.dp)
            .height(50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), MjolnirPalette.TextSecondary)
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = MjolnirPalette.TextSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().focusRequester(focusRequester),
                singleLine = true,
                textStyle = TextStyle(color = MjolnirPalette.TextPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(MjolnirPalette.Highlight),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
            )
        }
        if (value.isNotEmpty()) IconAction(MjolnirIcons.Close, "Clear", size = 18.dp) { onChange("") }
    }
}

/**
 * A handle at the right edge for getting through long lists quickly. Place it in
 * the same box as the list. Hidden while everything fits on a few screens.
 */
@Composable
fun FastScroller(state: LazyListState, count: Int, modifier: Modifier = Modifier) {
    if (count < 60) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }

    fun jump(y: Float, height: Int) {
        val index = (y / height * count).toInt().coerceIn(0, count - 1)
        scope.launch { state.scrollToItem(index) }
    }
    Canvas(
        modifier
            .fillMaxHeight()
            .width(28.dp)
            .pointerInput(count) { detectTapGestures { jump(it.y, size.height) } }
            .pointerInput(count) {
                detectVerticalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    change.consume()
                    jump(change.position.y, size.height)
                }
            }
    ) {
        val visible = state.layoutInfo.visibleItemsInfo.size
        val fraction = state.firstVisibleItemIndex.toFloat() / (count - visible).coerceAtLeast(1)
        val handle = 52.dp.toPx()
        val width = (if (dragging) 6.dp else 4.dp).toPx()
        drawRoundRect(
            color = if (dragging) MjolnirPalette.Highlight else MjolnirPalette.HighlightDark,
            topLeft = Offset(size.width - width - 4.dp.toPx(), fraction.coerceIn(0f, 1f) * (size.height - handle)),
            size = Size(width, handle),
            cornerRadius = CornerRadius(width / 2),
        )
    }
}

/** Live bars of what is playing; they fall back to nothing when it is paused. */
@Composable
fun Spectrum(tap: SpectrumTap, playing: Boolean, modifier: Modifier = Modifier, bars: Int = 36, color: Color = MjolnirPalette.Highlight) {
    var levels by remember { mutableStateOf(FloatArray(bars)) }
    LaunchedEffect(playing) {
        while (true) {
            val target = if (playing) tap.bars(bars) else FloatArray(bars)
            // Up at once, down slowly: easier on the eye than raw values.
            levels = FloatArray(bars) { maxOf(target[it], levels[it] * 0.86f) }
            if (!playing && levels.all { it < 0.01f }) break
            delay(33)
        }
    }
    Canvas(modifier) {
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (bars - 1)) / bars
        val brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.25f)))
        levels.forEachIndexed { i, level ->
            val height = maxOf(2.dp.toPx(), level * size.height)
            drawRoundRect(brush, Offset(i * (width + gap), size.height - height), Size(width, height), CornerRadius(width / 3))
        }
    }
}
