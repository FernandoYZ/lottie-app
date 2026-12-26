package com.fernandoyz.lottie.data.updates

import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.domain.AppVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class UpdateRepositoryTest {

    private val store = InMemoryDataStore()
    private var published = listOf("0.3.0")
    private var requests = 0
    private val scheduled = mutableListOf<Boolean>()

    private fun version(text: String) = AppVersion.parse(text)

    private fun repository(installed: String? = "0.3.0") = UpdateRepository(
        dataStore = store,
        installed = installed?.let(::version),
        source = { requests++; published.mapNotNull(::version) },
        onEnabledChanged = scheduled::add,
    )

    @Test
    fun `versions are compared by number, and other tags are ignored`() {
        assertTrue(version("v0.10.0")!! > version("0.9.9")!!)
        assertEquals("0.10.0", version("v0.10.0").toString())
        listOf("", "v0.4.0-beta", "0.4", "latest", "v99999999999.0.0").forEach { assertNull(it, version(it)) }
    }

    @Test
    fun `the reply gives every version, and the release notes cannot add one`() {
        val reply = """[{"tag_name":"v0.4.0","prerelease":true,"body":"See \"tag_name\":\"v9.9.9\""},{"tag_name": "v0.3.0"},{"tag_name":"site"}]"""
        assertEquals(listOf(version("0.4.0"), version("0.3.0")), parseReleaseVersions(reply))
        assertEquals(emptyList<AppVersion>(), parseReleaseVersions("[]"))
    }

    @Test
    fun `the download page is always the Lottie one`() {
        assertEquals("https://github.com/FernandoYZ/lottie-app/releases/tag/v0.4.0", releasePage(version("0.4.0")!!))
    }

    @Test
    fun `the newest version is offered and announced once`() = runTest {
        published = listOf("0.3.1", "0.10.0", "0.4.0")
        val repository = repository()

        assertEquals(version("0.10.0"), repository.check())
        assertEquals(version("0.10.0"), repository.available.first())
        // Not announced yet, for example without the notification permission: the next check returns it again.
        assertEquals(version("0.10.0"), repository.check())

        repository.markNotified(version("0.10.0")!!)
        assertNull(repository.check())
        assertEquals(version("0.10.0"), repository.available.first())

        published = listOf("0.11.0")
        assertEquals(version("0.11.0"), repository.check())
    }

    @Test
    fun `nothing is offered when the app is up to date, newer or of unknown version`() = runTest {
        listOf("0.3.0", "0.4.0", null).forEach { installed ->
            assertNull(repository(installed).check())
            assertNull(repository(installed).available.first())
        }
    }

    @Test
    fun `after updating, the version is no longer offered`() = runTest {
        published = listOf("0.4.0")
        repository().check()

        assertNull(repository(installed = "0.4.0").available.first())
    }

    @Test
    fun `a withdrawn version is no longer offered`() = runTest {
        published = listOf("0.4.0")
        repository().check()
        published = listOf("0.3.0")
        repository().check()

        assertNull(repository().available.first())
    }

    @Test
    fun `the check is on by default, and off it neither connects nor offers`() = runTest {
        published = listOf("0.4.0")
        val repository = repository()
        assertTrue(repository.enabled.first())
        repository.check()

        repository.setEnabled(false)

        assertFalse(repository.enabled.first())
        assertNull(repository.available.first())
        assertNull(repository.check())
        assertEquals(1, requests)
        repository.setEnabled(true)
        assertEquals(listOf(false, true), scheduled)
    }

    @Test
    fun `a failed connection keeps what was known`() = runTest {
        published = listOf("0.4.0")
        repository().check()
        val offline = UpdateRepository(store, version("0.3.0"), source = { throw IOException("offline") })

        assertTrue(runCatching { offline.check() }.exceptionOrNull() is IOException)
        assertEquals(version("0.4.0"), offline.available.first())
    }
}
