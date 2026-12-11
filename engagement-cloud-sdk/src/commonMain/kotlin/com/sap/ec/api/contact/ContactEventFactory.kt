package com.sap.ec.api.contact

import com.sap.ec.api.contact.model.ContactApiEvent
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.crypto.CryptoApi
import com.sap.ec.core.exceptions.SdkException.MissingApplicationCodeException
import com.sap.ec.core.exceptions.SdkException.PreconditionFailedException
import com.sap.ec.core.networking.context.RequestContextApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.url.ECUrlType
import com.sap.ec.core.url.UrlFactoryApi
import com.sap.ec.event.ContactEvent

internal class ContactEventFactory(
    private val urlFactory: UrlFactoryApi,
    private val sdkContext: SdkContextApi,
    private val requestContext: RequestContextApi,
    private val crypto: CryptoApi,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider
) : ContactEventFactoryApi {

    override suspend fun create(event: ContactApiEvent): Result<ContactEvent> =
        when (event) {
            is ContactApiEvent.LinkContact -> createLinkContact(event)
            is ContactApiEvent.LinkAuthenticatedContact -> createLinkAuthenticatedContact(event)
            is ContactApiEvent.UnlinkContact -> createUnlinkContact()
        }

    private suspend fun createLinkContact(event: ContactApiEvent.LinkContact): Result<ContactEvent> {
        if (isAlreadyLinked(event.contactFieldValue)) {
            return Result.failure(PreconditionFailedException("Contact already linked with the same value"))
        }
        return Result.success(
            ContactEvent.LinkContact(
                contactFieldValue = event.contactFieldValue,
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide()
            )
        )
    }

    private suspend fun createLinkAuthenticatedContact(event: ContactApiEvent.LinkAuthenticatedContact): Result<ContactEvent> {
        if (isAlreadyLinked(event.openIdToken)) {
            return Result.failure(PreconditionFailedException("Contact already linked with the same token"))
        }
        return Result.success(
            ContactEvent.LinkAuthenticatedContact(
                openIdToken = event.openIdToken,
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide()
            )
        )
    }

    private suspend fun createUnlinkContact(): Result<ContactEvent> {
        val appCode = sdkContext.getSdkConfig()?.applicationCode
            ?: return Result.failure(MissingApplicationCodeException())
        val url = urlFactory.create(ECUrlType.UnlinkContact(appCode))
        return Result.success(
            ContactEvent.UnlinkContact(
                applicationCode = appCode,
                targetUrl = url,
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide()
            )
        )
    }

    private suspend fun isAlreadyLinked(value: String): Boolean =
        requestContext.isContactLinked == true &&
            crypto.hash(value) == requestContext.linkedContactHash
}
