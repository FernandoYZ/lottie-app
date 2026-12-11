package com.fernandoyz.lottie.presentation.start

import androidx.datastore.preferences.core.edit
import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.FailingDataStore
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.model.InitialSetup
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class StartViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `fresh install needs onboarding`() {
        val vm = StartViewModel(SetupRepository(InMemoryDataStore()))

        assertEquals(StartState.NeedsOnboarding, vm.startState.value)
    }

    @Test
    fun `completed setup skips onboarding`() = runTest {
        val repository = SetupRepository(InMemoryDataStore())
        repository.save(InitialSetup(LocalDate.of(2026, 11, 2)))

        val vm = StartViewModel(repository)

        assertEquals(StartState.SetupCompleted, vm.startState.value)
    }

    // SECURITY §2: erasing everything right after the first setup still restarts from the welcome
    // screen; the state alone does not change (NeedsOnboarding before and after), the session does.
    @Test
    fun `erasing the data starts a new session that needs onboarding`() = runTest {
        val dataStore = InMemoryDataStore()
        val repository = SetupRepository(dataStore)
        val vm = StartViewModel(repository)
        repository.save(InitialSetup(LocalDate.of(2026, 11, 2)))
        val session = vm.session.value

        dataStore.edit { it.clear() }
        vm.onDataErased()

        assertEquals(StartState.NeedsOnboarding, vm.startState.value)
        assertEquals(session + 1, vm.session.value)
    }

    @Test
    fun `read failure is reported as error`() {
        val vm = StartViewModel(SetupRepository(FailingDataStore(failReads = true)))

        assertEquals(StartState.Error, vm.startState.value)
    }
}
