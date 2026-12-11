package com.sap.ec.config

import com.sap.ec.core.validation.validateNotBlank
import com.sap.ec.event.ContactEvent
import kotlin.time.Instant

sealed interface LinkContactData {
    data class ContactFieldValueData(val contactFieldValue: String) : LinkContactData

    data class OpenIdTokenData(val openIdToken: String) : LinkContactData
}

internal fun LinkContactData.toLinkContactEvent(id: String, timestamp: Instant): ContactEvent.Link =
    when (this) {
        is LinkContactData.ContactFieldValueData -> {
            contactFieldValue.validateNotBlank()
            ContactEvent.LinkContact(id = id, timestamp = timestamp, contactFieldValue = contactFieldValue)
        }

        is LinkContactData.OpenIdTokenData -> {
            openIdToken.validateNotBlank()
            ContactEvent.LinkAuthenticatedContact(id = id, timestamp = timestamp, openIdToken = openIdToken)
        }
    }
