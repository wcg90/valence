package com.valence.app.data.ai

object ReflectionNoteFormatter {
    /**
     * Appends an optional Q:/A: reflection block cleanly into `CheckIn.note` so it stays
     * searchable in History and compatible with SAF JSON backups and Baseline's bridge.
     */
    fun appendReflection(
        existingNote: String?,
        question: String,
        answer: String
    ): String {
        val cleanExisting = existingNote?.trim().orEmpty()
        val cleanQuestion = question.trim()
        val cleanAnswer = answer.trim()
        if (cleanAnswer.isEmpty()) return cleanExisting
        val block = if (cleanQuestion.isNotEmpty()) {
            "Q: $cleanQuestion\nA: $cleanAnswer"
        } else {
            cleanAnswer
        }
        return if (cleanExisting.isEmpty()) block else "$cleanExisting\n\n$block"
    }
}
