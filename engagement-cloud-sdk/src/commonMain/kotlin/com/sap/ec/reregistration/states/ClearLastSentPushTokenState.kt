package com.sap.ec.reregistration.states

import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.core.state.State
import com.sap.ec.core.storage.StringStorageApi

internal class ClearLastSentPushTokenState(
    private val storage: StringStorageApi
) : State {

    override val name = "clearLastSentPushTokenState"

    override fun prepare() {}

    override suspend fun active(): Result<Unit> {
        storage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null)
        return Result.success(Unit)
    }

    override fun relax() {}

}