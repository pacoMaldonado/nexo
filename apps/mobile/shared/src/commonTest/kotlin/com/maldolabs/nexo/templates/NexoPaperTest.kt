package com.maldolabs.nexo.templates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NexoPaperTest {
    @Test
    fun pagesMadeBeforeHeadersKeepTheirTitleHeader() {
        val parts = NexoPaper.parts("nexo-lined-blue")!!
        assertEquals("lined", parts.body)
        assertEquals(NexoPaper.TITLE, parts.header)
        assertEquals("blue", parts.colour.id)
        assertEquals("nexo-lined-blue", NexoPaper.id("lined", "blue"))
    }

    @Test
    fun everyBodyHeaderAndColourRoundTrips() {
        NexoPaper.colours.forEach { colour -> NexoPaper.headers.forEach { header -> NexoPaper.bodies.forEach { body ->
            val parts = NexoPaper.parts(NexoPaper.id(body, colour.id, header))!!
            assertEquals(body, parts.body); assertEquals(header, parts.header); assertEquals(colour.id, parts.colour.id)
        } } }
    }

    @Test
    fun theFineGridIsNotReadAsAHeader() {
        val parts = NexoPaper.parts("nexo-grid-small-date-green")!!
        assertEquals("grid-small", parts.body)
        assertEquals(NexoPaper.DATE, parts.header)
    }

    @Test
    fun recolouringAndChangingTheHeaderKeepTheRest() {
        assertEquals("nexo-grid-open-red", NexoPaper.recoloured("nexo-grid-open-white", "red"))
        assertEquals("nexo-grid-date-white", NexoPaper.withHeader("nexo-grid-white", NexoPaper.DATE))
        assertEquals("nexo-grid-white", NexoPaper.withHeader("nexo-grid-open-white", NexoPaper.TITLE))
        assertNull(NexoPaper.withHeader("lined", NexoPaper.OPEN))
    }

    @Test
    fun otherTemplatesAreNotNexo() {
        assertNull(NexoPaper.parts("lined"))
        assertNull(NexoPaper.parts("nexo-lined-date"))
        assertNull(NexoPaper.parts("nexo-wavy-blue"))
    }

    @Test
    fun theShelfShowsTheFourBodiesForAHeader() {
        val shelf = NexoPaper.shelf("teal", NexoPaper.OPEN)
        assertEquals(4, shelf.size)
        assertTrue(shelf.all { NexoPaper.parts(it.id)!!.header == NexoPaper.OPEN })
        assertEquals(NexoPaper.colours.size * NexoPaper.headers.size * NexoPaper.bodies.size, NexoPaper.catalog.size)
    }
}
