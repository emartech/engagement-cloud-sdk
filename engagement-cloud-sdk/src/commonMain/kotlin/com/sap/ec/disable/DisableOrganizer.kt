package com.sap.ec.disable

import com.sap.ec.api.SdkState
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.exceptions.SdkException.SdkAlreadyDisabledException
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.mobileengage.session.SessionApi
import com.sap.ec.response.mapToUnitOrFailure

internal class DisableOrganizer(
    override val mobileEngageDisableStateMachine: StateMachineApi,
    override val sdkContext: SdkContextApi,
    private val ecSdkSession: SessionApi,
    private val sdkLogger: Logger
) : DisableOrganizerApi {

    override suspend fun disable() {
        ecSdkSession.endSession()
            .await<Response>().mapToUnitOrFailure()
            .onFailure {
                sdkLogger.info("Disabling SDK failed during endSession. Failed with exception: ${it.message}")
            }.getOrThrow()
        sdkContext.setSdkState(SdkState.Initialized)
        mobileEngageDisableStateMachine.activate()
            .onFailure {
                sdkContext.setSdkState(SdkState.Active)
                sdkLogger.info("Disabling SDK failed during MobileEngageDisableStateMachine activation. Failed with exception: ${it.message}")
            }.getOrThrow()
        sdkLogger.debug("SDK disabled")
    }

    override suspend fun disableWithValidation() {
        if (!sdkContext.isEnabledState()) {
            sdkLogger.debug("SDK already disabled")
            throw SdkAlreadyDisabledException("SAP Engagement Cloud SDK was already disabled!")
        }
        disable()
    }
}