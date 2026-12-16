package com.sap.ec.mobileengage.session

import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.watchdog.lifecycle.LifecycleWatchDog

internal interface SessionApi {
    suspend fun subscribe(lifecycleWatchDog: LifecycleWatchDog)
    suspend fun startSession()
    suspend fun endSession(): SdkEventWaiterApi
    suspend fun restartSession()
}