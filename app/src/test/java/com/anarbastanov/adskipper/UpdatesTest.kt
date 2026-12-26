package com.anarbastanov.adskipper

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {

    private val history = FakeHistory()
    private val notified = mutableListOf<Version>()
    private var notificationsAllowed = true
    private var findLatest: suspend () -> Version = { INSTALLED }
    private var updates = newUpdates()

    private fun newUpdates(installed: Version = INSTALLED) = Updates(
        installed = installed,
        history = history,
        findLatest = { findLatest() },
        notifyUser = { version -> notificationsAllowed.also { if (it) notified += version } },
    )

    private fun check(automatic: Boolean) = runBlocking { updates.check(automatic) }

    @Test
    fun `finds nothing new when the latest version is installed`() {
        assertTrue(check(automatic = true))

        assertNull(updates.status.value.newVersion)
        assertNotNull(updates.status.value.lastCheck)
        assertEquals(emptyList<Version>(), notified)
    }

    @Test
    fun `announces a version with new features once`() {
        findLatest = { MINOR }
        repeat(3) { check(automatic = true) }

        assertEquals(listOf(MINOR), notified)
        assertEquals(MINOR, updates.status.value.newVersion)
    }

    @Test
    fun `announces the version after an announced one`() {
        findLatest = { MINOR }
        check(automatic = true)
        findLatest = { MAJOR }
        check(automatic = true)

        assertEquals(listOf(MINOR, MAJOR), notified)
    }

    @Test
    fun `shows a patch without announcing it`() {
        findLatest = { PATCH }
        check(automatic = true)

        assertEquals(PATCH, updates.status.value.newVersion)
        assertEquals(emptyList<Version>(), notified)
    }

    @Test
    fun `does not announce what the user already found`() {
        findLatest = { MINOR }
        check(automatic = false)
        check(automatic = true)

        assertEquals(MINOR, updates.status.value.newVersion)
        assertEquals(emptyList<Version>(), notified)
    }

    @Test
    fun `announces later when notifications were blocked`() {
        findLatest = { MINOR }
        notificationsAllowed = false
        check(automatic = true)
        notificationsAllowed = true
        check(automatic = true)

        assertEquals(listOf(MINOR), notified)
    }

    @Test
    fun `remembers everything after a restart`() {
        findLatest = { MINOR }
        check(automatic = true)
        updates = newUpdates()
        assertEquals(MINOR, updates.status.value.newVersion)

        check(automatic = true)
        assertEquals(listOf(MINOR), notified)
    }

    @Test
    fun `forgets the new version once it is installed`() {
        findLatest = { MINOR }
        check(automatic = true)
        updates = newUpdates(installed = MINOR)

        assertNull(updates.status.value.newVersion)
    }

    @Test
    fun `shows why a check by the user failed until one works`() {
        findLatest = { throw UpdateException(UpdateError.OFFLINE) }
        assertFalse(check(automatic = false))
        assertEquals(UpdateError.OFFLINE, updates.status.value.error)
        assertNull(updates.status.value.lastCheck)

        findLatest = { INSTALLED }
        assertTrue(check(automatic = false))
        assertNull(updates.status.value.error)
    }

    @Test
    fun `keeps quiet when an automatic check fails`() {
        findLatest = { MINOR }
        check(automatic = true)
        findLatest = { throw UpdateException(UpdateError.OFFLINE) }

        assertFalse(check(automatic = true))
        assertNull(updates.status.value.error)
        assertEquals(MINOR, updates.status.value.newVersion)
    }

    @Test
    fun `runs one check at a time`() = runBlocking {
        val answer = CompletableDeferred<Version>()
        val running = launchAutomaticCheck(answer)

        assertFalse(updates.check(automatic = true))
        assertTrue(updates.status.value.isChecking)

        answer.complete(MINOR)
        running.join()
        assertEquals(listOf(MINOR), notified)
    }

    @Test
    fun `reports a running automatic check to a user who asks for one`() = runBlocking {
        val failure = CompletableDeferred<Version>()
        val failing = launchAutomaticCheck(failure)
        updates.check(automatic = false)
        failure.completeExceptionally(UpdateException(UpdateError.OFFLINE))
        failing.join()
        assertEquals(UpdateError.OFFLINE, updates.status.value.error)

        val answer = CompletableDeferred<Version>()
        val succeeding = launchAutomaticCheck(answer)
        updates.check(automatic = false)
        answer.complete(MINOR)
        succeeding.join()
        assertEquals(MINOR, updates.status.value.newVersion)
        assertEquals(emptyList<Version>(), notified)
    }

    @Test
    fun `keeps quiet again after a check by the user`() {
        check(automatic = false)
        findLatest = { throw UpdateException(UpdateError.OFFLINE) }
        check(automatic = true)
        assertNull(updates.status.value.error)

        findLatest = { MINOR }
        check(automatic = true)
        assertEquals(listOf(MINOR), notified)
    }

    @Test
    fun `recovers from a cancelled check`() = runBlocking {
        launchAutomaticCheck(CompletableDeferred()).cancelAndJoin()

        assertFalse(updates.status.value.isChecking)
    }

    private suspend fun CoroutineScope.launchAutomaticCheck(answer: Deferred<Version>): Job {
        findLatest = { answer.await() }
        val check = launch { updates.check(automatic = true) }
        updates.status.first { it.isChecking }
        return check
    }

    private companion object {
        val INSTALLED = Version(2, 1, 0)
        val PATCH = Version(2, 1, 1)
        val MINOR = Version(2, 2, 0)
        val MAJOR = Version(3, 0, 0)
    }
}

private class FakeHistory : UpdateHistory {
    override var latestVersion: Version? = null
    override var lastUpdateCheck: Long? = null
    override var announcedVersion: Version? = null
}
