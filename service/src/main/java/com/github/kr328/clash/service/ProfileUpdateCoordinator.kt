package com.github.kr328.clash.service

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

/** Connects a manual update request to the Worker execution that fulfills it. */
internal object ProfileUpdateCoordinator {
    private val requests = ConcurrentHashMap<UUID, CompletableDeferred<Unit>>()

    fun register(requestId: UUID): CompletableDeferred<Unit> {
        val created = CompletableDeferred<Unit>()
        return requests.putIfAbsent(requestId, created) ?: created
    }

    fun complete(requestId: UUID?) {
        requestId ?: return
        requests.remove(requestId)?.complete(Unit)
    }

    fun fail(requestId: UUID?, cause: Throwable) {
        requestId ?: return
        requests.remove(requestId)?.completeExceptionally(cause)
    }

    fun cancel(requestId: UUID?) {
        requestId ?: return
        requests.remove(requestId)?.cancel()
    }
}
