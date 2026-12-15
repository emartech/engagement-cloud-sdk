package com.sap.ec.util

import kotlinx.coroutines.CancellationException


internal suspend inline fun <R> runCatchingWithoutCancellation(block: suspend () -> R): Result<R> = try {
    val result: R = block()
    Result.success(result)
} catch (cancellationException: CancellationException) {
    throw cancellationException
} catch (throwable: Throwable) {
    Result.failure(throwable)
}
