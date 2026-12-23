package com.pulsedeck.app

/** One block of a legal document, ready to draw. */
sealed interface LegalBlock {
    val text: String

    data class Title(override val text: String) : LegalBlock
    data class Heading(override val text: String) : LegalBlock
    data class Bullet(override val text: String) : LegalBlock
    data class Paragraph(override val text: String) : LegalBlock
}

/**
 * Reads the small part of Markdown the files in assets/legal use: "# ", "## ", "- " and one paragraph
 * per line. scripts/build_legal_pages.py makes the web copies from the same files with the same rules.
 */
fun parseLegalText(source: String): List<LegalBlock> = source.lines().map(String::trim).filter(String::isNotEmpty).map { line ->
    when {
        line.startsWith("# ") -> LegalBlock.Title(line.removePrefix("# "))
        line.startsWith("## ") -> LegalBlock.Heading(line.removePrefix("## "))
        line.startsWith("- ") -> LegalBlock.Bullet(line.removePrefix("- "))
        else -> LegalBlock.Paragraph(line)
    }
}
