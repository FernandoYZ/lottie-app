package com.fernandoyz.lottie.data.repository

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.domain.PredictionAdjustments
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Smooth UI S3: every setting lives in one store, so a write to any key made every settings flow emit
 * again and every screen recompute its estimate. Each flow now emits only when its own value changes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsFlowsDistinctTest {

    private val store = InMemoryDataStore()
    private val setup = SetupRepository(store)
    private val privacy = PrivacyRepository(store)

    @Test
    fun `cycle settings do not emit again when an unrelated setting changes`() = runTest {
        val manual = mutableListOf<Int?>()
        val adjustments = mutableListOf<PredictionAdjustments>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { setup.manualCycleLengthDays.toList(manual) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { setup.predictionAdjustments.toList(adjustments) }

        privacy.setHideSexualContent(true)
        privacy.setAppLockEnabled(true)
        setup.setManualCycleLength(30)

        assertEquals(listOf(null, 30), manual)
        assertEquals(listOf(PredictionAdjustments()), adjustments)
    }

    @Test
    fun `privacy settings do not emit again when a cycle setting changes`() = runTest {
        val hidden = mutableListOf<Boolean>()
        val locked = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { privacy.hideSexualContent.toList(hidden) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { privacy.appLockEnabled.toList(locked) }

        setup.setManualCycleLength(30)
        privacy.setHideSexualContent(true)

        assertEquals(listOf(false, true), hidden)
        assertEquals(listOf(false), locked)
    }
}
