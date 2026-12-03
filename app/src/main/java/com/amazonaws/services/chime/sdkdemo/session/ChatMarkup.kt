/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

/**
 * Chat formatting: `code`, http(s) links, **bold**, *italic* or _italic_ (an intraword `_` stays literal) and line
 * breaks. Nothing else is treated as markup.
 */
object ChatMarkup {
    data class Span(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val link: String? = null
    )

    private class Literal(val isCode: Boolean, val text: String)

    private const val WORD = "A-Za-z0-9_\\u00C0-\\u024F"
    private const val OPEN = '\uE000'
    private const val CLOSE = '\uE001'
    private val literalRegex = Regex("(`[^`\\n]+`)|(https?://[^\\s<>()]+[^\\s<>().,;:!?'\"*_])")
    private val inlineRegex = Regex("(\\*\\*.+?\\*\\*(?!\\*))|(^|[^$WORD])(\\*[^*\\n]+\\*|_[^_\\n]+_)(?![$WORD])")
    private val placeholderRegex = Regex("$OPEN(\\d+)$CLOSE")

    fun parse(text: String): List<Span> {
        val out = mutableListOf<Span>()
        text.replace("\r\n", "\n").split("\n").forEachIndexed { index, line ->
            if (index > 0) out += Span("\n")
            appendLine(line, out)
        }
        return merged(out)
    }

    // Code and links are swapped for placeholders first, so emphasis markers inside them stay literal.
    private fun appendLine(line: String, out: MutableList<Span>) {
        val cleaned = line.replace(OPEN.toString(), "").replace(CLOSE.toString(), "")
        val literals = mutableListOf<Literal>()
        val masked = StringBuilder()
        var last = 0
        for (match in literalRegex.findAll(cleaned)) {
            masked.append(cleaned, last, match.range.first)
            val code = match.groups[1]?.value
            literals += if (code != null) Literal(true, code.substring(1, code.length - 1)) else Literal(false, match.value)
            masked.append(OPEN).append(literals.size - 1).append(CLOSE)
            last = match.range.last + 1
        }
        masked.append(cleaned, last, cleaned.length)
        appendInline(masked.toString(), literals, bold = false, italic = false, out = out)
    }

    private fun appendInline(text: String, literals: List<Literal>, bold: Boolean, italic: Boolean, out: MutableList<Span>) {
        var last = 0
        for (match in inlineRegex.findAll(text)) {
            val start = match.range.first + (match.groups[2]?.value?.length ?: 0)
            appendLiterals(text.substring(last, start), literals, bold, italic, out)
            val strong = match.groups[1]?.value
            if (strong != null) {
                appendInline(strong.substring(2, strong.length - 2), literals, true, italic, out)
            } else {
                val emphasis = match.groups[3]?.value.orEmpty()
                appendInline(emphasis.substring(1, emphasis.length - 1), literals, bold, true, out)
            }
            last = match.range.last + 1
        }
        appendLiterals(text.substring(last), literals, bold, italic, out)
    }

    private fun appendLiterals(text: String, literals: List<Literal>, bold: Boolean, italic: Boolean, out: MutableList<Span>) {
        var last = 0
        for (match in placeholderRegex.findAll(text)) {
            val plain = text.substring(last, match.range.first)
            if (plain.isNotEmpty()) out += Span(plain, bold, italic)
            literals.getOrNull(match.groupValues[1].toIntOrNull() ?: -1)?.let { literal ->
                out += if (literal.isCode) Span(literal.text, bold, italic, code = true) else Span(literal.text, bold, italic, link = literal.text)
            }
            last = match.range.last + 1
        }
        val rest = text.substring(last)
        if (rest.isNotEmpty()) out += Span(rest, bold, italic)
    }

    private fun merged(spans: List<Span>): List<Span> {
        val out = mutableListOf<Span>()
        for (span in spans) {
            val previous = out.lastOrNull()
            if (previous != null && previous.bold == span.bold && previous.italic == span.italic &&
                !previous.code && !span.code && previous.link == null && span.link == null
            ) {
                out[out.size - 1] = previous.copy(text = previous.text + span.text)
            } else {
                out += span
            }
        }
        return out
    }
}
