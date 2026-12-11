package com.sap.ec.core.db.events

import com.sap.ec.core.db.ECIndexedDbObjectStoreApi
import com.sap.ec.event.SdkEvent
import com.sap.ec.event.TrackingEvent
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant

class JSEventsDaoTest {
    private lateinit var jsEventsDao: JSEventsDao
    private lateinit var mockECIndexedDbObjectStore: ECIndexedDbObjectStoreApi<SdkEvent>
    private val testTimeStamp = Instant.fromEpochMilliseconds(0)
    private val testEvent = TrackingEvent.Custom("testId", "testName", timestamp = testTimeStamp)

    @BeforeTest
    fun setup() {
        mockECIndexedDbObjectStore = mock(mode = MockMode.autofill)
        jsEventsDao = JSEventsDao(mockECIndexedDbObjectStore, logger = mock(MockMode.autofill))
    }

    @Test
    fun insertEvent_shouldCallPut_onObjectStore_withCorrectParams() = runTest {
        jsEventsDao.insertEvent(testEvent)

        verifySuspend { mockECIndexedDbObjectStore.put(testEvent.id, testEvent) }
    }

    @Test
    fun upsertEvent_shouldCallPut_onObjectStore_withCorrectParams() = runTest {
        jsEventsDao.insertEvent(testEvent)

        verifySuspend { mockECIndexedDbObjectStore.put(testEvent.id, testEvent) }
    }

    @Test
    fun getEvents_shouldReturn_flowOfStoredEvents() = runTest {
        val testEvent2 = TrackingEvent.Custom("testId2", "testName2", timestamp = testTimeStamp)
        val expectedEvents = flowOf(testEvent, testEvent2)

        everySuspend { mockECIndexedDbObjectStore.getAll() } returns expectedEvents

        jsEventsDao.getEvents() shouldBe expectedEvents
    }

    @Test
    fun removeAll_shouldDelegateToObjectStore() = runTest {
        jsEventsDao.removeAll()

        verifySuspend { mockECIndexedDbObjectStore.removeAll() }
    }
}