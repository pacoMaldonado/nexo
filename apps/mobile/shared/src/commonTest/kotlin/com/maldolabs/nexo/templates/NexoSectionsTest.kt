package com.maldolabs.nexo.templates

import com.allient.folio.NotebookTemplateCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NexoSectionsTest {
    @Test
    fun everyDesignAndColourRoundTrips() {
        NexoPaper.colours.forEach { colour -> NexoSections.designs.forEach { design ->
            assertEquals(design to colour.id, NexoSections.parse(NexoSections.id(design, colour.id))?.let { it.first to it.second.id })
        } }
    }

    @Test
    fun dividersAndNexoPagesDoNotMistakeEachOther() {
        assertNull(NexoPaper.parts(NexoSections.id("band", "blue")))
        assertFalse(NexoSections.isSection(NexoPaper.id("lined", "blue")))
        assertFalse(NexoSections.isSection("meeting"))
        assertTrue(NexoSections.isSection("nexo-section-meeting-teal"))
    }

    @Test
    fun recolouringKeepsTheDesign() {
        assertEquals("nexo-section-tab-red", NexoSections.recoloured("nexo-section-tab-blue", "red"))
        assertNull(NexoSections.recoloured("lined", "red"))
    }

    @Test
    fun theCatalogueHasEveryDividerOnItsShelf() {
        assertEquals(6, NexoSections.shelf("green").size)
        assertEquals(NexoSections.catalog.size, NotebookTemplateCatalog.all.count { it.category == NexoSections.SHELF })
    }
}
