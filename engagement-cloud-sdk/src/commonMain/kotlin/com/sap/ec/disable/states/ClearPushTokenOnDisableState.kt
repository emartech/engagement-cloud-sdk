package com.sap.ec.disable.states

import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.PushEventFactoryApi
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.state.State
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.response.mapToUnitOrFailure

internal class ClearPushTokenOnDisableState(
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val pushEventFactory: PushEventFactoryApi,
    private val storage: StringStorageApi
) : State {
    override val name: String = "clearPushTokenOnDisableState"

    override fun prepare() {
    }

    override suspend fun active(): Result<Unit> {
        if (storage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) == null) {
            return Result.success(Unit)
        }
        return pushEventFactory.create(PushApiEvent.ClearPushToken)
            .mapCatching { sdkEventDistributor.registerEvent(it).await<Response>() }
            .mapCatching { it.mapToUnitOrFailure().getOrThrow() }
    }

    override fun relax() {
    }
}