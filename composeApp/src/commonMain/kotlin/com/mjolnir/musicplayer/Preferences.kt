package com.mjolnir.musicplayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mjolnir.musicplayer.library.Sort
import com.mjolnir.musicplayer.ui.Tab
import com.mjolnir.musicplayer.ui.theme.Accent
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

enum class GridSize(val label: String, val minWidthDp: Int) { SMALL("Small", 105), MEDIUM("Medium", 150), LARGE("Large", 230) }

/** What the user can customize. Every change is stored right away. */
class Preferences(private val store: SettingsStore) {

    var accent by mutableStateOf(read("accent", Accent.FERRARI))
        private set
    var gridSize by mutableStateOf(read("gridSize", GridSize.MEDIUM))
        private set
    var sort by mutableStateOf(read("sort", Sort.TITLE))
        private set
    var compactRows by mutableStateOf(store.get("compactRows") == "true")
        private set
    var spectrum by mutableStateOf(store.get("spectrum") != "false")
        private set
    var coverColors by mutableStateOf(store.get("coverColors") != "false")
        private set
    /** Whether missing covers may be looked up on the internet. */
    var onlineCovers by mutableStateOf(store.get("onlineCovers") != "false")
        private set
    /** Visible tabs in the user's order. Never empty. */
    var tabs by mutableStateOf(
        store.get("tabs")?.split(',')?.mapNotNull { name -> Tab.entries.find { it.name == name } }
            ?.distinct()?.ifEmpty { null } ?: Tab.DEFAULT
    )
        private set

    init { MjolnirPalette.accent = accent }

    fun chooseAccent(value: Accent) { accent = value; MjolnirPalette.accent = value; store.put("accent", value.name) }
    fun chooseGridSize(value: GridSize) { gridSize = value; store.put("gridSize", value.name) }
    fun chooseSort(value: Sort) { sort = value; store.put("sort", value.name) }
    fun useCompactRows(on: Boolean) { compactRows = on; store.put("compactRows", on.toString()) }
    fun showSpectrum(on: Boolean) { spectrum = on; store.put("spectrum", on.toString()) }
    fun useCoverColors(on: Boolean) { coverColors = on; store.put("coverColors", on.toString()) }
    fun allowOnlineCovers(on: Boolean) { onlineCovers = on; store.put("onlineCovers", on.toString()) }

    fun showTab(tab: Tab, visible: Boolean) = saveTabs(if (visible) (tabs + tab).distinct() else tabs - tab)

    fun moveTab(tab: Tab, by: Int) {
        val from = tabs.indexOf(tab)
        val to = from + by
        if (from < 0 || to !in tabs.indices) return
        saveTabs(tabs.toMutableList().apply { add(to, removeAt(from)) })
    }

    private fun saveTabs(value: List<Tab>) {
        if (value.isEmpty()) return
        tabs = value
        store.put("tabs", value.joinToString(",") { it.name })
    }

    private inline fun <reified T : Enum<T>> read(key: String, default: T): T =
        enumValues<T>().find { it.name == store.get(key) } ?: default
}
