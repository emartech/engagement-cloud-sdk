package com.sap.ec.api.contact

import com.sap.ec.api.contact.model.ContactApiEvent
import com.sap.ec.api.contact.model.ContactCall
import com.sap.ec.api.contact.model.ContactCall.LinkAuthenticatedContact
import com.sap.ec.api.contact.model.ContactCall.LinkContact
import com.sap.ec.api.contact.model.ContactCall.UnlinkContact
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.context.RequestContextApi
import com.sap.ec.util.runCatchingWithoutCancellation

internal class ContactInternal(
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val contactEventFactory: ContactEventFactoryApi,
    private val threadSafePersistentStore: ThreadSafePersistentStoreApi<ContactCall>,
    private val requestContext: RequestContextApi,
    private val sdkLogger: Logger
) : ContactInstance {

    override suspend fun link(contactFieldValue: String) {
        sdkLogger.debug("link")
        val event = contactEventFactory.create(ContactApiEvent.LinkContact(contactFieldValue)).getOrThrow()
        sdkEventDistributor.registerEvent(event)
    }

    override suspend fun linkAuthenticated(openIdToken: String) {
        sdkLogger.debug("linkAuthenticated")
        val event = contactEventFactory.create(ContactApiEvent.LinkAuthenticatedContact(openIdToken)).getOrThrow()
        sdkEventDistributor.registerEvent(event)
    }

    override suspend fun unlink() {
        sdkLogger.debug("unlink")
        if (requestContext.isContactLinked ?: false) {
            val event = contactEventFactory.create(ContactApiEvent.UnlinkContact).getOrThrow()
            sdkEventDistributor.registerEvent(event)
        }
    }

    override suspend fun activate() {
        sdkLogger.debug("activate")
        threadSafePersistentStore.dequeue {
            runCatchingWithoutCancellation {
                when (it) {
                    is LinkContact -> link(it.contactFieldValue)
                    is LinkAuthenticatedContact -> linkAuthenticated(it.openIdToken)
                    is UnlinkContact -> unlink()
                }
            }
        }
    }
}
