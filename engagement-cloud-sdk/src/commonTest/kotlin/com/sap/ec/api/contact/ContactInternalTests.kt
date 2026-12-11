package com.sap.ec.api.contact

import com.sap.ec.api.contact.model.ContactApiEvent
import com.sap.ec.api.contact.model.ContactCall
import kotlin.time.Instant
import com.sap.ec.event.ContactEvent
import com.sap.ec.util.runCatchingWithoutCancellation
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.networking.context.RequestContextApi
import com.sap.ec.core.storage.StorageApi
import com.sap.ec.event.SdkEvent
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.SlotCapture
import dev.mokkery.matcher.capture.capture
import dev.mokkery.matcher.capture.get
import dev.mokkery.matcher.capture.isAbsent
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer
import kotlin.test.BeforeTest
import kotlin.test.Test

class ContactInternalTests {
    private companion object {
        const val STORE_ID = "testStoreId"
        const val CONTACT_FIELD_VALUE = "testContactFieldValue"
        const val OPEN_ID_TOKEN = "testOpenIdToken"
        const val APPLICATION_CODE = "testAppCode"
        val linkContact = ContactCall.LinkContact(CONTACT_FIELD_VALUE)
        val linkAuthenticatedContact = ContactCall.LinkAuthenticatedContact(OPEN_ID_TOKEN)
        val unlinkContact = ContactCall.UnlinkContact(APPLICATION_CODE)
        val calls = mutableListOf(linkContact, linkAuthenticatedContact, unlinkContact)
    }

    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockContactEventFactory: ContactEventFactoryApi
    private lateinit var mockRequestContext: RequestContextApi
    private lateinit var threadSafePersistentStore: ThreadSafePersistentStoreApi<ContactCall>
    private lateinit var mockStorage: StorageApi
    private lateinit var eventSlot: SlotCapture<SdkEvent>
    private lateinit var contactInternal: ContactInstance

    @BeforeTest
    fun setUp() {
        eventSlot = slot()
        mockStorage = mock(MockMode.autofill)
        mockRequestContext = mock(MockMode.autofill)
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockContactEventFactory = mock(MockMode.autofill)
        everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mock(MockMode.autofill)
        everySuspend { mockContactEventFactory.create(ContactApiEvent.LinkContact(CONTACT_FIELD_VALUE)) } returns
                Result.success(
                    ContactEvent.LinkContact(
                        id = "linkContact",
                        timestamp = Instant.fromEpochMilliseconds(0),
                        contactFieldValue = CONTACT_FIELD_VALUE
                    )
                )
        everySuspend { mockContactEventFactory.create(ContactApiEvent.LinkAuthenticatedContact(OPEN_ID_TOKEN)) } returns
                Result.success(
                    ContactEvent.LinkAuthenticatedContact(
                        id = "linkAuthenticatedContact",
                        timestamp = Instant.fromEpochMilliseconds(0),
                        openIdToken = OPEN_ID_TOKEN
                    )
                )
        everySuspend { mockContactEventFactory.create(ContactApiEvent.UnlinkContact) } returns
                Result.success(
                    ContactEvent.UnlinkContact(
                        id = "unlinkContact",
                        timestamp = Instant.fromEpochMilliseconds(0),
                        applicationCode = APPLICATION_CODE
                    )
                )
        threadSafePersistentStore = createThreadSafeStore()
        contactInternal = createContactInternal()
    }

    @Test
    fun testLinkContact_should_emit_linkContact_event_into_sdkFlow() = runTest {
        contactInternal.link(CONTACT_FIELD_VALUE)

        val emitted = eventSlot.get()
        (emitted is ContactEvent.LinkContact) shouldBe true
        (emitted as ContactEvent.LinkContact).contactFieldValue shouldBe CONTACT_FIELD_VALUE
    }

    @Test
    fun testLinkAuthenticatedContact_should_emit_linkAuthenticatedContact_event_into_sdkFlow() =
        runTest {
            contactInternal.linkAuthenticated(OPEN_ID_TOKEN)

            val emitted = eventSlot.get()
            (emitted is ContactEvent.LinkAuthenticatedContact) shouldBe true
            (emitted as ContactEvent.LinkAuthenticatedContact).openIdToken shouldBe OPEN_ID_TOKEN
        }

    @Test
    fun testUnlinkContact_should_emit_unlinkContact_event_when_isContactLinked_is_true() =
        runTest {
            every { mockRequestContext.isContactLinked } returns true

            contactInternal.unlink()

            val emitted = eventSlot.get()
            (emitted is ContactEvent.UnlinkContact) shouldBe true
        }

    @Test
    fun testUnlinkContact_should_not_emit_event_when_isContactLinked_is_false() =
        runTest {
            every { mockRequestContext.isContactLinked } returns false

            contactInternal.unlink()

            eventSlot.isAbsent shouldBe true
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventDistributor.registerEvent(any()) }
        }

    @Test
    fun testLinkContact_should_not_register_event_when_factory_returns_failure() = runTest {
        everySuspend { mockContactEventFactory.create(ContactApiEvent.LinkContact(CONTACT_FIELD_VALUE)) } returns
                Result.failure(Exception("testException"))

        val result = runCatchingWithoutCancellation { contactInternal.link(CONTACT_FIELD_VALUE) }

        result.isFailure shouldBe true

        eventSlot.isAbsent shouldBe true
        verifySuspend(VerifyMode.exactly(0)) { mockSdkEventDistributor.registerEvent(any()) }
    }

    @Test
    fun testActivate_should_register_events_created_by_factory_for_stored_calls() = runTest {
        every { mockRequestContext.isContactLinked } returns true
        every { mockStorage.get(STORE_ID, any<KSerializer<List<Any>>>()) } returns calls
        val safeStore = createThreadSafeStore(mockStorage)
        val testInternal = createContactInternal(safeStore)

        testInternal.activate()

        verifySuspend(VerifyMode.exactly(3)) { mockSdkEventDistributor.registerEvent(any()) }
    }

    private fun createContactInternal(
        persistentStore: ThreadSafePersistentStoreApi<ContactCall> = threadSafePersistentStore
    ): ContactInternal =
        ContactInternal(
            sdkEventDistributor = mockSdkEventDistributor,
            contactEventFactory = mockContactEventFactory,
            threadSafePersistentStore = persistentStore,
            requestContext = mockRequestContext,
            sdkLogger = mock(MockMode.autofill)
        )

    private fun createThreadSafeStore(
        storage: StorageApi = mockStorage
    ): ThreadSafePersistentStoreApi<ContactCall> =
        ThreadSafePersistentStore(STORE_ID, storage, ContactCall.serializer())
}
