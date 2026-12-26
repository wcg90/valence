package com.valence.app

import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.Quadrant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmotionCatalogTest {

    @Test
    fun catalogHasExactly36UniqueEmotionsCovering6x6Grid() {
        val all = EmotionCatalog.allEmotions
        assertEquals(36, all.size)
        assertEquals(36, all.map { it.name }.toSet().size)
        assertEquals(36, all.map { it.pleasantness to it.energy }.toSet().size)

        for (p in 1..6) {
            for (e in 1..6) {
                val emotion = EmotionCatalog.at(p, e)
                assertNotNull("Missing emotion at ($p, $e)", emotion)
            }
        }
    }

    @Test
    fun quadrantCoordinatesMatchSpecification() {
        assertEquals("Enraged", EmotionCatalog.at(1, 6)?.name)
        assertEquals(Quadrant.HIGH_UNPLEASANT, EmotionCatalog.at(1, 6)?.quadrant)

        assertEquals("Excited", EmotionCatalog.at(6, 6)?.name)
        assertEquals(Quadrant.HIGH_PLEASANT, EmotionCatalog.at(6, 6)?.quadrant)

        assertEquals("Burned Out", EmotionCatalog.at(1, 1)?.name)
        assertEquals(Quadrant.LOW_UNPLEASANT, EmotionCatalog.at(1, 1)?.quadrant)

        assertEquals("Peaceful", EmotionCatalog.at(6, 1)?.name)
        assertEquals(Quadrant.LOW_PLEASANT, EmotionCatalog.at(6, 1)?.quadrant)

        assertEquals(9, EmotionCatalog.forQuadrant(Quadrant.HIGH_UNPLEASANT).size)
        assertEquals(9, EmotionCatalog.forQuadrant(Quadrant.HIGH_PLEASANT).size)
        assertEquals(9, EmotionCatalog.forQuadrant(Quadrant.LOW_UNPLEASANT).size)
        assertEquals(9, EmotionCatalog.forQuadrant(Quadrant.LOW_PLEASANT).size)
    }

    @Test
    fun unifiedGridRowsOrderedTopToBottomLeftToRight() {
        val rows = EmotionCatalog.unifiedGridRows
        assertEquals(6, rows.size)
        assertEquals(6, rows.first().size)
        // Top-left is (1, 6) Enraged, bottom-right is (6, 1) Peaceful
        assertEquals("Enraged", rows[0][0].name)
        assertEquals("Excited", rows[0][5].name)
        assertEquals("Burned Out", rows[5][0].name)
        assertEquals("Peaceful", rows[5][5].name)
    }

    @Test
    fun allEmotionsHaveNonBlankDescriptions() {
        for (emotion in EmotionCatalog.allEmotions) {
            assertTrue(
                "Emotion ${emotion.name} should have a non-blank description",
                emotion.description.isNotBlank()
            )
        }
    }
}
