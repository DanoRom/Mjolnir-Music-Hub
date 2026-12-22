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
import com.mjolnir.musicplayer.library.ftsQuery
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
