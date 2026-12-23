package com.bocchifan.app

import com.bocchifan.app.data.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdaterTest {
    @Test
    fun comparesVersionsNumberByNumber() {
        assertTrue(AppUpdater.isNewer("1.2.1", "1.2.0"))
        assertTrue(AppUpdater.isNewer("1.3", "1.2.9"))
        assertTrue(AppUpdater.isNewer("1.2.10", "1.2.9"))
        assertTrue(AppUpdater.isNewer("2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewer("1.2.0", "1.2.0"))
        assertFalse(AppUpdater.isNewer("1.2", "1.2.0"))
        assertFalse(AppUpdater.isNewer("1.1.0", "1.2.0"))
    }

    @Test
    fun findsApkAmongReleaseFiles() {
        val html = """<a href="/u/r/archive/refs/tags/v1.3.0.zip"> <a href="/u/r/releases/download/v1.3.0/BocchiFan-1.3.0.apk" rel="nofollow">"""
        assertEquals("/u/r/releases/download/v1.3.0/BocchiFan-1.3.0.apk", AppUpdater.parseApkPath(html))
        assertNull(AppUpdater.parseApkPath("""<a href="/u/r/archive/refs/tags/v1.3.0.zip">"""))
    }

    @Test
    fun readsNotesOfTheRightRelease() {
        fun entry(tag: String, content: String) =
            """<entry><link href="https://github.com/u/r/releases/tag/$tag"/><content type="html">$content</content></entry>"""
        val atom = "<feed>" + entry("v1.3.0", "&lt;p&gt;Combo &amp;amp; m&#225;s&lt;/p&gt;") + entry("v1.2.0", "No content.") + "</feed>"
        assertEquals("Combo & más", AppUpdater.parseNotes(atom, "v1.3.0"))
        assertEquals("", AppUpdater.parseNotes(atom, "v1.2.0"))
        assertEquals("", AppUpdater.parseNotes(atom, "v9"))
    }

    /** Prueba contra GitHub de verdad; solo si se pide con BOCCHI_ONLINE=1. */
    @Test
    fun findsRealRelease() {
        assumeTrue(System.getenv("BOCCHI_ONLINE") == "1")
        val r = AppUpdater.fetchLatest("1.0.0")!!
        println("Encontrada ${r.version}, ${r.sizeMb} MB, ${r.apkUrl}, novedades: '${r.notes}'")
        assertTrue(r.apkUrl.endsWith(".apk"))
        assertTrue(r.sizeMb > 10)
        assertNull(AppUpdater.fetchLatest(r.version))
    }
}
