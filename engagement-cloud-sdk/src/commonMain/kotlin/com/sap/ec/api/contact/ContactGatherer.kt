package com.sap.ec.api.contact

import com.sap.ec.api.contact.model.ContactCall
import com.sap.ec.api.contact.model.ContactCall.LinkAuthenticatedContact
import com.sap.ec.api.contact.model.ContactCall.LinkContact
import com.sap.ec.api.contact.model.ContactCall.UnlinkContact
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger

internal class ContactGatherer(
    private val sdkContext: SdkContextApi,
    private val threadSafePersistentStore: ThreadSafePersistentStoreApi<ContactCall>,
    private val sdkLogger: Logger
) : ContactInstance {
    override suspend fun link(contactFieldValue: String) {
        sdkLogger.debug("ContactGatherer - linkContact")
        threadSafePersistentStore.add(LinkContact(contactFieldValue))
    }

    override suspend fun linkAuthenticated(openIdToken: String) {
        sdkLogger.debug("ContactGatherer - linkAuthenticatedContact")
        threadSafePersistentStore.add(LinkAuthenticatedContact(openIdToken))
    }

    override suspend fun unlink() {
        sdkLogger.debug("ContactGatherer - unlinkContact")
        threadSafePersistentStore.add(UnlinkContact(sdkContext.getSdkConfig()?.applicationCode))
    }

    override suspend fun activate() {
        sdkLogger.debug("ContactGatherer - activate")
    }

}