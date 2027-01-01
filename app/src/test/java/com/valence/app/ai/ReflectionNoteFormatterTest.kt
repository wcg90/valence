package com.valence.app.ai

import com.valence.app.data.ai.ReflectionNoteFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class ReflectionNoteFormatterTest {

    @Test
    fun appendsReflectionToEmptyNote() {
        val out = ReflectionNoteFormatter.appendReflection(
            existingNote = "",
            question = "What shifted your mood?",
            answer = "  A quick walk outside.  "
        )
        assertEquals("Q: What shifted your mood?\nA: A quick walk outside.", out)
    }

    @Test
    fun appendsReflectionSeparatedByBlankLine() {
        val out = ReflectionNoteFormatter.appendReflection(
            existingNote = "Long afternoon of calls.",
            question = "Was it the pace or the topic?",
            answer = "Mostly the pace."
        )
        assertEquals("Long afternoon of calls.\n\nQ: Was it the pace or the topic?\nA: Mostly the pace.", out)
    }

    @Test
    fun ignoresBlankAnswerAndKeepsExistingNote() {
        val out = ReflectionNoteFormatter.appendReflection(
            existingNote = "  Feeling steady. ",
            question = "Why?",
            answer = "   "
        )
        assertEquals("Feeling steady.", out)
    }
}
