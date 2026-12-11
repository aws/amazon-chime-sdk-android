/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

/** Where a transcript's identified entities, such as personal information, appear in its text. */
object TranscriptEntities {
    private val whitespace = Regex("\\s+")

    /**
     * Character ranges of [entities] in [text], sorted and not overlapping. Each entity takes its first free occurrence;
     * one that does not appear as a whole is marked word by word.
     */
    fun ranges(text: String, entities: List<String>): List<IntRange> {
        val found = mutableListOf<IntRange>()
        fun mark(part: String) {
            var from = 0
            while (true) {
                val start = text.indexOf(part, from, ignoreCase = true)
                if (start < 0) return
                val range = start until start + part.length
                if (found.none { it.first <= range.last && range.first <= it.last }) {
                    found += range
                    return
                }
                from = start + 1
            }
        }
        for (entity in entities) {
            val phrase = entity.trim()
            if (phrase.isEmpty()) continue
            if (text.contains(phrase, ignoreCase = true)) mark(phrase) else phrase.split(whitespace).forEach(::mark)
        }
        return found.sortedBy { it.first }
    }
}
