/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptEntitiesTest {
    private fun marked(text: String, entities: List<String>) = TranscriptEntities.ranges(text, entities).map { text.substring(it) }

    @Test
    fun `marks a phrase where it appears`() {
        assertEquals(listOf("John Smith", "555-0100"), marked("My name is John Smith and my number is 555-0100.", listOf("555-0100", "John Smith")))
    }

    @Test
    fun `returns ranges in text order`() {
        assertEquals(listOf(11..20, 39..46), TranscriptEntities.ranges("My name is John Smith and my number is 555-0100.", listOf("555-0100", "John Smith")))
    }

    @Test
    fun `matches case-insensitively`() {
        assertEquals(listOf("john smith"), marked("call john smith now", listOf("John Smith")))
    }

    @Test
    fun `gives a repeated entity its next occurrence`() {
        assertEquals(listOf(4..6, 9..11), TranscriptEntities.ranges("Ask Bob, Bob and Bob", listOf("Bob", "Bob")))
    }

    @Test
    fun `marks an entity word by word when the phrase is not in the text`() {
        assertEquals(listOf("Jane", "Doe"), marked("Jane, I think, Doe was there", listOf("Jane Doe")))
    }

    @Test
    fun `marks redaction tags`() {
        assertEquals(listOf("[NAME]", "[PHONE]"), marked("I am [NAME], call [PHONE].", listOf("[NAME]", "[PHONE]")))
    }

    @Test
    fun `ignores entities that are blank or absent`() {
        assertEquals(emptyList<IntRange>(), TranscriptEntities.ranges("hello there", listOf("", " ", "Seattle")))
    }
}
