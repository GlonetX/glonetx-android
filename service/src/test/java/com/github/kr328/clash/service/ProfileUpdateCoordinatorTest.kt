package com.github.kr328.clash.service

import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileUpdateCoordinatorTest {
    @Test fun requestCompletesOnlyWhenMatchingWorkerFinishes() = runTest {
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val first = ProfileUpdateCoordinator.register(firstId)
        val second = ProfileUpdateCoordinator.register(secondId)
        val firstWaiter = launch { first.await() }
        val secondWaiter = launch { second.await() }

        runCurrent()
        assertFalse(firstWaiter.isCompleted)
        assertFalse(secondWaiter.isCompleted)

        ProfileUpdateCoordinator.complete(firstId)
        advanceUntilIdle()

        assertTrue(firstWaiter.isCompleted)
        assertFalse(secondWaiter.isCompleted)

        ProfileUpdateCoordinator.complete(secondId)
        advanceUntilIdle()
        assertTrue(secondWaiter.isCompleted)
    }

    @Test fun workerFailureCompletesRequestExceptionally() = runTest {
        val requestId = UUID.randomUUID()
        val request = ProfileUpdateCoordinator.register(requestId)
        val waiter = async { runCatching { request.await() } }
        val failure = IllegalStateException("download failed")

        ProfileUpdateCoordinator.fail(requestId, failure)
        advanceUntilIdle()

        assertTrue(waiter.isCompleted)
        assertEquals(failure.message, waiter.await().exceptionOrNull()?.message)
    }

    @Test fun cancelledCallerDoesNotLeaveRequestRegistered() = runTest {
        val requestId = UUID.randomUUID()
        val request = ProfileUpdateCoordinator.register(requestId)
        val waiter = launch { request.await() }

        ProfileUpdateCoordinator.cancel(requestId)
        advanceUntilIdle()

        assertTrue(waiter.isCancelled)
        assertTrue(request.isCancelled)
    }
}
