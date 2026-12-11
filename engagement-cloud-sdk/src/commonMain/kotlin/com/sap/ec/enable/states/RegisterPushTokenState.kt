package com.sap.ec.enable.states

import com.sap.ec.api.push.PushConstants
import com.sap.ec.api.push.PushEventFactoryApi
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.state.State
import com.sap.ec.core.storage.StringStorageApi

internal class RegisterPushTokenState(
    private val storage: StringStorageApi,
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val pushEventFactory: PushEventFactoryApi
) : State {
    override val name: String
        get() = "registerPushToken"

    override fun prepare() {
    }

    override suspend fun active(): Result<Unit> {
        val pushToken = storage.get(PushConstants.PUSH_TOKEN_STORAGE_KEY)
        val lastSentPushToken = storage.get(PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY)

        return if (pushToken != null && pushToken != lastSentPushToken) {
            pushEventFactory.create(PushApiEvent.RegisterPushToken(pushToken))
                .mapCatching { sdkEventDistributor.registerEvent(it) }
                .mapCatching { it.await<Response>().result.getOrThrow() }
                .mapCatching {
                    storage.put(PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY, pushToken)
                }
        } else {
            Result.success(Unit)
        }
    }

    override fun relax() {
    }
}