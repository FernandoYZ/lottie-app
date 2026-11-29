package com.fernandoyz.lottie.data.repository

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.domain.PredictionAdjustments
import com.fernandoyz.lottie.domain.PredictionDelay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** PREDICTIONS §5.3: stored in the settings, next to the manual cycle length. */
class PredictionAdjustmentsStoreTest {

    private val repository = SetupRepository(InMemoryDataStore())

    @Test
    fun `nothing is adjusted by default`() = runTest {
        assertEquals(PredictionAdjustments(), repository.predictionAdjustments.first())
    }

    @Test
    fun `cycles are excluded and included again by record id`() = runTest {
        repository.setCycleExcluded(3, excluded = true)
        repository.setCycleExcluded(7, excluded = true)
        repository.setCycleExcluded(3, excluded = false)

        assertEquals(setOf(7L), repository.predictionAdjustments.first().excludedRecordIds)
    }

    @Test
    fun `a delay is stored with the latest start and replaced by the next one`() = runTest {
        val latest = LocalDate.of(2026, 7, 6)
        repository.delayEstimate(latest, LocalDate.of(2026, 8, 10))
        repository.delayEstimate(latest, LocalDate.of(2026, 8, 11))

        assertEquals(PredictionDelay(latest, LocalDate.of(2026, 8, 11)), repository.predictionAdjustments.first().delay)
    }

    @Test
    fun `manual menstruation and luteal lengths are stored and can be cleared`() = runTest {
        repository.setManualPeriodLengths(periodDays = 7, lutealDays = 12)
        assertEquals(7, repository.predictionAdjustments.first().periodDays)
        assertEquals(12, repository.predictionAdjustments.first().lutealDays)

        repository.setManualPeriodLengths(periodDays = null, lutealDays = null)

        assertEquals(PredictionAdjustments(), repository.predictionAdjustments.first())
    }
}
