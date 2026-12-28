package com.mangotini.warranty.domain

data class ChangelogSection(val heading: String, val lines: List<String>)

/** Reads the repo's CHANGELOG.md, which is bundled into the APK. */
object Changelog {
    fun parse(markdown: String): List<ChangelogSection> {
        val sections = mutableListOf<ChangelogSection>()
        var heading: String? = null
        val lines = mutableListOf<String>()

        fun flush() {
            val current = heading ?: return
            sections += ChangelogSection(current, lines.toList())
            lines.clear()
        }

        markdown.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("## ") -> {
                    flush()
                    heading = line.removePrefix("## ").trim()
                }
                heading != null && line.startsWith("### ") -> {
                    lines += line.removePrefix("### ").trim()
                }
                heading != null && line.isNotEmpty() -> {
                    lines += line
                }
            }
        }
        flush()
        return sections
    }
}
