package com.sap.ec.mobileengage.config

import com.sap.ec.api.SdkState
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.mobileengage.session.SessionApi
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.assertions.throwables.shouldThrow
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class FollowUpChangeAppCodeOrganizerTests {
    private lateinit var followUpChangeAppCodeStateMachine: StateMachineApi
    private lateinit var resetRemoteConfigStateMachine: StateMachineApi
    private lateinit var sdkContext: SdkContextApi
    private lateinit var session: SessionApi
    private lateinit var logger: Logger
    private lateinit var followUpChangeAppCodeOrganizer: FollowUpChangeAppCodeOrganizer

    @BeforeTest
    fun setUp() {
        followUpChangeAppCodeStateMachine = mock(MockMode.autofill)
        resetRemoteConfigStateMachine = mock(MockMode.autofill)
        everySuspend { resetRemoteConfigStateMachine.activate() } returns Result.success(Unit)
        sdkContext = mock(MockMode.autofill)
        session = mock(MockMode.autofill)
        logger = mock(MockMode.autofill)
        followUpChangeAppCodeOrganizer = FollowUpChangeAppCodeOrganizer(
            followUpChangeAppCodeStateMachine,
            resetRemoteConfigStateMachine,
            sdkContext,
            session,
            logger
        )
    }

    @Test
    fun testOrganize_should_setSdkToOnHold_active_ChangeAppCodeStateMachine_thenReactivateSdk() = runTest {
        everySuspend {
            followUpChangeAppCodeStateMachine.activate()
        } returns Result.success(Unit)

        followUpChangeAppCodeOrganizer.organize()

        verifySuspend(VerifyMode.order) {
            sdkContext.setSdkState(SdkState.OnHold)
            followUpChangeAppCodeStateMachine.activate()
            sdkContext.setSdkState(SdkState.Active)
            session.restartSession()
        }
    }

    @Test
    fun testOrganize_should_setSdkToOnHold_active_ChangeAppCodeStateMachine_thenRollbackStateToInitializedAndLogFailure() = runTest {
        val exception = Exception("Activation failed")
        everySuspend {
            followUpChangeAppCodeStateMachine.activate()
        } returns Result.failure(exception)

        shouldThrow<Exception> { followUpChangeAppCodeOrganizer.organize() }

        verifySuspend(VerifyMode.order) {
            sdkContext.setSdkState(SdkState.OnHold)
            followUpChangeAppCodeStateMachine.activate()
            sdkContext.setSdkConfig(null)
            sdkContext.setSdkState(SdkState.Initialized)
            logger.error("Failed to activate ChangeAppCodeStateMachine during app code change", exception)
            resetRemoteConfigStateMachine.activate()
        }
    }


}