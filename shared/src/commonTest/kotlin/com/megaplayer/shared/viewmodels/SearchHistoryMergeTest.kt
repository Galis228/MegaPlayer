package com.megaplayer.shared.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchHistoryMergeTest {
    @Test
    fun twoHistoriesTakeTurnsWithoutRepeats() {
        assertEquals(
            listOf("кино", "рамен", "ддт", "котики"),
            mergedSearchHistory(listOf("кино", "ддт"), listOf("рамен", "Кино", "котики")),
        )
        assertEquals(10, mergedSearchHistory(List(10) { "a$it" }, List(12) { "b$it" }).size)
    }
}
