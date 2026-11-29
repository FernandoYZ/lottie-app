package com.fernandoyz.lottie.data.dailylog

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** DAILY_LOG §9.6-§9.7. */
class LogLayoutRepositoryTest {

    private val repository = LogLayoutRepository(InMemoryDataStore())

    @Test
    fun `without a saved layout every card is visible in the usual order`() = runTest {
        assertEquals(LogLayout.DEFAULT, repository.layout.first())
    }

    @Test
    fun `a saved layout is read back with its order and hidden cards`() = runTest {
        val layout = LogLayout.DEFAULT.hide(LogCategory.Water).moveUp(LogCategory.Mood)

        repository.save(layout)

        assertEquals(layout, repository.layout.first())
    }
}
