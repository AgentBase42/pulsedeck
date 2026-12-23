package com.pulsedeck.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegalTextTest {

    @Test
    fun `parses headings, bullets and paragraphs`() {
        assertEquals(
            listOf(
                LegalBlock.Title("Terms"),
                LegalBlock.Heading("Refunds"),
                LegalBlock.Paragraph("Ask first."),
                LegalBlock.Bullet("Within 48 hours"),
            ),
            parseLegalText("# Terms\n\n## Refunds\nAsk first.\n\n- Within 48 hours\n"),
        )
    }

    @Test
    fun `every legal document ships with the app`() {
        LegalDoc.entries.forEach { doc ->
            val blocks = parseLegalText(File("src/main/assets/${doc.asset}").readText())
            assertEquals(LegalBlock.Title(doc.title), blocks.first())
            assertTrue(blocks.count { it is LegalBlock.Heading } >= 3, "${doc.asset} looks cut short")
        }
    }
}
