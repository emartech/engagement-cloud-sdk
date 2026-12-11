package com.sap.ec.api.push

import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.event.PushEvent

internal interface PushEventFactoryApi {
    suspend fun create(event: PushApiEvent): Result<PushEvent>
}
