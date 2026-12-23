package com.mjolnir.musicplayer

import com.mjolnir.musicplayer.data.albumart.MusicBrainzClient
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.buildMjolnirDatabase
import com.mjolnir.musicplayer.data.db.getDatabaseBuilder
import com.mjolnir.musicplayer.data.metadata.DesktopMediaSource
import com.mjolnir.musicplayer.data.metadata.GenreClassifier
import com.mjolnir.musicplayer.data.metadata.LibraryScanner
import com.mjolnir.musicplayer.data.metadata.MediaFileRef
import com.mjolnir.musicplayer.data.metadata.MediaSource
import com.mjolnir.musicplayer.data.metadata.ParsedTrack
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.library.Sort
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.library.ftsQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryTest {

    private fun withDatabase(test: suspend (MjolnirDatabase, File) -> Unit) {
        val dir = Files.createTempDirectory("mjolnir").toFile()
        val db = buildMjolnirDatabase(getDatabaseBuilder(File(dir, "db")))
        try { runBlocking { test(db, dir) } } finally { db.close(); dir.deleteRecursively() }
    }

    @Test fun scansUpdatesAndRemovesRealFiles() = withDatabase { db, dir ->
        val music = File(dir, "music")
        fixtures.copyRecursively(music)
        val dao = db.libraryDao()
        val scanner = LibraryScanner(db, DesktopMediaSource { listOf(music) })

        assertEquals(4, scanner.scan())
        assertEquals(listOf("Ándale Thunder", "Blue Rain", "Hammer Song", "untagged").sorted(), dao.tracks(10, 0).map { it.title }.sorted())
        val forged = dao.albums().single { it.title == "Forged" }
        assertEquals(2, forged.trackCount)
        assertEquals(listOf("Ándale Thunder", "Hammer Song"), dao.tracksOfAlbum(forged.id, 10, 0).map { it.title })
        assertEquals(setOf("Hard Rock", "Soul", "Blues", "Unknown"), dao.genres().map { it.name }.toSet())
        assertTrue(dao.tracks(10, 0).single { it.title == "Ándale Thunder" }.isLossless)

        for (text in listOf("hamm", "asgard ham", "FORGED song", "\"hammer*")) {
            assertEquals(listOf("Hammer Song"), dao.search(ftsQuery(text)!!, 10, 0).map { it.title }, text)
        }
        assertEquals(1, dao.searchCount(ftsQuery("andale")!!))

        assertEquals(0, scanner.scan(), "nothing changed")
        File(music, "rain.ogg").delete()
        File(music, "hammer.mp3").setLastModified(1_000_000_000_000)
        assertEquals(1, scanner.scan(), "one file changed")
        assertEquals(3, dao.trackCount())
        assertEquals(0, dao.searchCount(ftsQuery("rain")!!))
        assertEquals(1, dao.searchCount(ftsQuery("hammer")!!))
        assertTrue(dao.albums().none { it.title == "Vanir" })

        music.deleteRecursively()
        scanner.scan()
        assertEquals(3, dao.trackCount(), "an unplugged drive must not empty the library")
    }

    @Test fun keepsWhatTheUserDidWithTheirMusic() = withDatabase { db, dir ->
        val music = File(dir, "music")
        fixtures.copyRecursively(music)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val library = Library(db, DesktopMediaSource { listOf(music) }, null, scope)
        val scanner = LibraryScanner(db, DesktopMediaSource { listOf(music) })
        scanner.scan()
        val songs = library.page(TrackList.All(), 0, 10).associateBy { it.title }
        val hammer = songs.getValue("Hammer Song").trackId
        val rain = songs.getValue("Blue Rain").trackId

        library.recordPlay(rain)
        Thread.sleep(5) // two plays never end in the same millisecond
        repeat(2) { library.recordPlay(hammer) }
        db.libraryDao().setRating(hammer, 5)
        val id = library.createPlaylist("Road trip", listOf(rain, hammer))
        assertEquals(0, library.addToPlaylist(id, listOf(rain)), "no duplicates")

        // Editing the file's tags must not cost the user anything.
        File(music, "hammer.mp3").setLastModified(1_000_000_000_000)
        assertEquals(1, scanner.scan())

        suspend fun titles(list: TrackList) = library.page(list, 0, 10).map { it.title }
        assertEquals(listOf("Hammer Song", "Blue Rain"), titles(TrackList.MostPlayed))
        assertEquals("Hammer Song", titles(TrackList.RecentlyPlayed).first())
        assertEquals(listOf("Hammer Song"), titles(TrackList.Favorites))
        assertEquals(listOf("Blue Rain", "Hammer Song"), titles(TrackList.Playlist(id)))
        assertEquals(2, db.libraryDao().playlists().single().trackCount)
        for (sort in Sort.entries) assertEquals(4, titles(TrackList.All(sort)).size, sort.name)
        assertEquals(listOf(rain, hammer), library.tracks(listOf(rain, 9999, hammer)).map { it.trackId })

        library.removeFromPlaylist(id, rain)
        assertEquals(1, library.count(TrackList.Playlist(id)))
        library.deletePlaylist(id)
        assertEquals(4, library.count(TrackList.All()))
        scope.cancel()
    }

    @Test fun staysFastWith100kTracks() = withDatabase { db, _ ->
        val source = object : MediaSource {
            override fun isAvailable() = true
            override fun enumerate() = (0 until 100_000).asSequence().map { i ->
                MediaFileRef("file:///$i.mp3", 1, 1) {
                    ParsedTrack("Track ${i * 7919 % 100_000}", "Artist ${i / 100}", null, "Album ${i / 10}", "Rock")
                }
            }
        }
        val dao = db.libraryDao()
        val scanner = LibraryScanner(db, source)
        val times = linkedMapOf<String, Long>()
        times["first scan"] = measureTimeMillis { assertEquals(100_000, scanner.scan()) }
        times["re-scan"] = measureTimeMillis { assertEquals(0, scanner.scan()) }
        times["first page"] = measureTimeMillis { assertEquals(100, dao.tracks(100, 0).size) }
        times["last page"] = measureTimeMillis { assertEquals(100, dao.tracks(100, 99_900).size) }
        for (sort in Sort.entries) times["page sorted by ${sort.name}"] = measureTimeMillis {
            val library = Library(db, source, null, CoroutineScope(Dispatchers.Default))
            assertEquals(100, library.page(TrackList.All(sort), 50_000, 100).size)
        }
        times["search"] = measureTimeMillis { assertEquals(10, dao.search(ftsQuery("album 1234")!!, 100, 0).count { it.albumTitle == "Album 1234" }) }
        times["albums"] = measureTimeMillis { assertEquals(10_000, dao.albums().size) }
        println("TIMING 100k tracks: " + times.entries.joinToString { "${it.key} ${it.value} ms" })
        assertTrue(times.getValue("last page") < 1000 && times.getValue("search") < 1000, times.toString())
    }

    @Test fun genresLandInTheirBuckets() {
        val expected = mapOf(
            "Hard-Rock" to "Hard Rock", "hardrock" to "Hard Rock", "Rock/Metal" to "Rock", "Heavy Metal" to "Metal",
            "R&B" to "Soul", "Rhythm & Blues" to "Soul", "Delta Blues" to "Blues", "Classic Rock" to "Classic Rock",
            "Alt. Rock" to "Rock", "Hip-Hop" to "Hip-Hop", "" to "Unknown", "Polka" to "Unknown",
        )
        for ((tag, bucket) in expected) assertEquals(bucket, GenreClassifier.classify(tag), tag)
    }

    @Test fun onlyConfidentCoverMatchesAreUsed() {
        fun body(score: Int) = """{"count":1,"release-groups":[{"id":"abc","score":$score,"title":"X","extra":{}}]}"""
        assertEquals("abc", MusicBrainzClient.parseBestMatch(body(100)))
        assertNull(MusicBrainzClient.parseBestMatch(body(40)))
        assertNull(MusicBrainzClient.parseBestMatch("""{"release-groups":[]}"""))
    }
}
