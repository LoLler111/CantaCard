package dev.cantacard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateFeedTest {

    // Come github.com/LoLler111/CantaCard/releases.atom: un <entry> per release, la più recente prima.
    private fun feed(vararg tags: String) = """<?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:media="http://search.yahoo.com/mrss/" xml:lang="en-US">
          <id>tag:github.com,2008:https://github.com/LoLler111/CantaCard/releases</id>
          <link type="text/html" rel="alternate" href="https://github.com/LoLler111/CantaCard/releases"/>
          <title>Release notes from CantaCard</title>
        """ + tags.joinToString("") { tag ->
        """<entry>
            <id>tag:github.com,2008:Repository/1455679420/$tag</id>
            <updated>2026-11-27T18:47:42Z</updated>
            <link rel="alternate" type="text/html" href="https://github.com/LoLler111/CantaCard/releases/tag/$tag"/>
            <title>CantaCard ${tag.removePrefix("v")}</title>
            <content type="html">&lt;h2&gt;Novità&lt;/h2&gt;&lt;p&gt;Vedi /releases/tag/ nel testo&lt;/p&gt;</content>
          </entry>"""
    } + "</feed>"

    @Test
    fun newerVersionsFromHighest() {
        assertEquals(listOf("0.3.0", "0.2.1"), UpdateFeed.newerVersions(feed("v0.3.0", "v0.2.1", "v0.2.0", "v0.1.6"), "0.2.0"))
    }

    @Test
    fun orderInFeedDoesNotMatter() {
        assertEquals(listOf("0.10.0", "0.2.0"), UpdateFeed.newerVersions(feed("v0.2.0", "v0.10.0"), "0.1.0"))
    }

    @Test
    fun nothingWhenUpToDate() {
        assertEquals(emptyList<String>(), UpdateFeed.newerVersions(feed("v0.1.1"), "0.1.1"))
        assertEquals(emptyList<String>(), UpdateFeed.newerVersions(feed("v0.1.1"), "0.2.0"))
    }

    @Test
    fun ignoresBadInput() {
        assertEquals(emptyList<String>(), UpdateFeed.newerVersions(feed("nightly"), "0.1.0"))
        assertEquals(emptyList<String>(), UpdateFeed.newerVersions(feed(), "0.1.0"))
        assertEquals(emptyList<String>(), UpdateFeed.newerVersions("not a feed", "0.1.0"))
    }

    @Test
    fun comparesVersions() {
        assertEquals(0, UpdateFeed.compare("1.0", "1.0.0"))
        assertTrue(UpdateFeed.compare("0.10.0", "0.9.9")!! > 0)
        assertTrue(UpdateFeed.compare("1.0.0-beta", "1.0.0")!! < 0)
        assertTrue(UpdateFeed.compare("1.0.0", "1.0.0-rc1")!! > 0)
        assertNull(UpdateFeed.compare("abc", "1.0"))
        assertNull(UpdateFeed.compare("", "1.0"))
    }
}
