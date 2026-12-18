package com.meth.music.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class MoodOrderTest {
    private fun moods(vararg titles: String) = titles.map { HomeMood(it, "p:$it") }

    @Test
    fun draggedOrderFirstThenNewMoods() {
        val shown = moods("Energize", "Relax", "Workout", "Focus").inOrder(listOf("focus", "relax"))
        assertEquals(listOf("Focus", "Relax", "Energize", "Workout"), shown.map { it.title })
    }

    @Test
    fun noOrderKeepsServicesOrder() {
        assertEquals(listOf("A", "B"), moods("A", "B").inOrder(emptyList()).map { it.title })
    }
}
