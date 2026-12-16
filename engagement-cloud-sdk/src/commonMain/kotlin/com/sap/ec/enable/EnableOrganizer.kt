package com.sap.ec.enable

import com.sap.ec.api.SdkState
import com.sap.ec.config.SdkConfig
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.exceptions.SdkException.SdkAlreadyEnabledException
import com.sap.ec.core.log.Logger
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.mobileengage.session.SessionApi

internal class EnableOrganizer(
    override val mobileEngageEnableStateMachine: StateMachineApi,
    override val resetRemoteConfigStateMachine: StateMachineApi,
    override val sdkContext: SdkContextApi,
    private val ecSdkSession: SessionApi,
    private val sdkLogger: Logger
) : EnableOrganizerApi {

    override suspend fun enableWithValidation(config: SdkConfig) {
        if (sdkContext.isEnabledState()) {
            sdkLogger.debug("SDK already enabled")
            throw SdkAlreadyEnabledException("SAP Engagement Cloud SDK was already enabled!")
        }
        enable(config)
    }

    override suspend fun enable(config: SdkConfig) {
        sdkContext.setSdkState(SdkState.OnHold)
        sdkContext.setSdkConfig(config)
        mobileEngageEnableStateMachine.activate()
            .onFailure {
                sdkContext.setSdkConfig(null)
                sdkContext.setSdkState(SdkState.Initialized)
                sdkLogger.info("Enabling SDK failed during MobileEngageEnableStateMachine activation. Failed with exception: ${it.message}")
                resetRemoteConfigStateMachine.activate()
                    .onFailure { exception ->
                        sdkLogger.info("ResetRemoteConfigStateMachine activation failed: ${exception.message}")
                    }
            }.getOrThrow()
        sdkContext.setSdkState(SdkState.Active)
        ecSdkSession.startSession()
        sdkLogger.debug("Enabling SDK Completed")
    }
}