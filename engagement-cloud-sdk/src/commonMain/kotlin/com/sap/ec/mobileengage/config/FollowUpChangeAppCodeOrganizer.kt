package com.sap.ec.mobileengage.config

import com.sap.ec.api.SdkState
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.mobileengage.session.SessionApi

internal class FollowUpChangeAppCodeOrganizer(
    override val followUpChangeAppCodeStateMachine: StateMachineApi,
    override val resetRemoteConfigStateMachine: StateMachineApi,
    override val sdkContext: SdkContextApi,
    private val ecSdkSession: SessionApi,
    val logger: Logger
) : FollowUpChangeAppCodeOrganizerApi {

    override suspend fun organize() {
        sdkContext.setSdkState(SdkState.OnHold)
        followUpChangeAppCodeStateMachine.activate()
            .onFailure {
                sdkContext.setSdkConfig(null)
                sdkContext.setSdkState(SdkState.Initialized)
                logger.error(
                    "Failed to activate ChangeAppCodeStateMachine during app code change",
                    it
                )
                resetRemoteConfigStateMachine.activate()
                    .onFailure { exception ->
                        logger.info("ResetRemoteConfigStateMachine activation failed: ${exception.message}")
                    }
            }.getOrThrow()
        sdkContext.setSdkState(SdkState.Active)
        ecSdkSession.restartSession()
    }
}