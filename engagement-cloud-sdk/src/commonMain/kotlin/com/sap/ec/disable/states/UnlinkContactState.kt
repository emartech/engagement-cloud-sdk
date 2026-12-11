package com.sap.ec.disable.states

import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.OperationalEventDistributorApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.context.RequestContextApi
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.state.State
import com.sap.ec.event.ContactEvent
import com.sap.ec.response.mapToUnitOrFailure

internal class UnlinkContactState(
    private val operationalEventDistributor: OperationalEventDistributorApi,
    private val requestContext: RequestContextApi,
    private val sdkContext: SdkContextApi,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider,
    private val sdkLogger: Logger
) : State {
    override val name = "unlinkContactState"

    override fun prepare() {}

    override suspend fun active(): Result<Unit> {
        sdkLogger.debug("Register UnlinkContact event.")
        return if (requestContext.isContactLinked ?: false) {
            operationalEventDistributor.registerEvent(ContactEvent.UnlinkContact(
                    id = uuidProvider.provide(),
                    timestamp = timestampProvider.provide(),
                    applicationCode = sdkContext.getSdkConfig()?.applicationCode
                ))
                .await<Response>().mapToUnitOrFailure()
        } else {
            Result.success(Unit)
        }
    }

    override fun relax() {}
}