package com.sap.ec.api.push

import com.sap.ec.api.push.model.PushCall.ClearPushToken
import com.sap.ec.api.push.model.PushCall.RegisterPushToken
import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.PushConstants.PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.api.push.model.PushCall
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.util.runCatchingWithoutCancellation

internal open class PushInternal(
    private val storage: StringStorageApi,
    private val threadSafePersistentStore: ThreadSafePersistentStoreApi<PushCall>,
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val pushEventFactory: PushEventFactoryApi,
    private val sdkLogger: Logger
) : PushInstance {

    override suspend fun registerPushToken(pushToken: String) {
        storage.put(PUSH_TOKEN_STORAGE_KEY, pushToken)
        val lastSentPushToken = storage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY)
        if (lastSentPushToken != pushToken) {
            val event = pushEventFactory.create(PushApiEvent.RegisterPushToken(pushToken)).getOrThrow()
            sdkEventDistributor.registerEvent(event)
                .await<Response>()
                .result
                .fold(
                    onSuccess = {
                        storage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, pushToken)
                    },
                    onFailure = {
                        sdkLogger.error("Register push token failed", it)
                    }
                )
        } else {
            sdkLogger.debug("Push token hasn't changed")
        }
    }

    override suspend fun clearPushToken() {
        val event = pushEventFactory.create(PushApiEvent.ClearPushToken).getOrThrow()
        sdkEventDistributor.registerEvent(event)
        storage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null)
    }

    override suspend fun getPushToken(): String? {
        return storage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY)
    }

    override suspend fun activate() {
        threadSafePersistentStore.dequeue { call ->
            when (call) {
                is RegisterPushToken -> runCatchingWithoutCancellation {
                    registerPushToken(call.pushToken)
                }.onFailure { sdkLogger.error("Replay of register push token failed", it) }

                is ClearPushToken -> runCatchingWithoutCancellation {
                    clearPushToken()
                }.onFailure { sdkLogger.error("Replay of clear push token failed", it) }

                is PushCall.HandleSilentMessageWithUserInfo -> {
                    sdkLogger.debug(
                        "Common PushInternal: shouldn't handle silent message with user info: $call"
                    )
                }

                PushCall.Subscribe -> {}
                PushCall.Unsubscribe -> {}
            }
        }
    }
}
