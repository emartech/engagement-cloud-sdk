package com.sap.ec.mobileengage.config

import com.sap.ec.api.SdkState
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.mobileengage.session.SessionApi

internal class FollowUpChangeAppCodeOrganizer(
    override val followUpChangeAppCodeStateMachine: StateMachineApi,
    override val resetSdkContextStateMachine: StateMachineApi,
    override val sdkContext: SdkContextApi,
    private val ecSdkSession: SessionApi,
    val logger: Logger
) : FollowUpChangeAppCodeOrganizerApi {

    override suspend fun organize() {
        sdkContext.setSdkState(SdkState.OnHold)
        followUpChangeAppCodeStateMachine.activate()
            .onFailure {
                logger.error("Failed to activate ChangeAppCodeStateMachine during app code change", it)
                sdkContext.setSdkState(SdkState.Initialized)
                resetSdkContextStateMachine.activate()
                    .onFailure { exception ->
                        logger.info("ResetSdkContextStateMachine activation failed: ${exception.message}")
                    }
            }.getOrThrow()
        sdkContext.setSdkState(SdkState.Active)
        ecSdkSession.restartSession()
    }
}