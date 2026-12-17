package com.sap.ec.reregistration.states

import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.core.storage.StringStorageApi
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verify
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class ClearLastSentPushTokenStateTests {

    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var clearLastSentPushTokenState: ClearLastSentPushTokenState

    @BeforeTest
    fun setUp() {
        mockStringStorage = mock()

        clearLastSentPushTokenState = ClearLastSentPushTokenState(mockStringStorage)
    }

    @Test
    fun active_shouldClearLastSentPushToken() = runTest {
        everySuspend { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) } returns Unit

        clearLastSentPushTokenState.active() shouldBe Result.success(Unit)

        verify { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) }
    }
}