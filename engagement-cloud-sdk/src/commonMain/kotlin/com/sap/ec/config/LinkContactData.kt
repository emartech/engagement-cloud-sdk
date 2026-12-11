package com.sap.ec.config

import com.sap.ec.core.validation.validateNotBlank
import com.sap.ec.event.SdkEvent

sealed interface LinkContactData {
    fun toLinkContactEvent(): SdkEvent.Internal.Sdk.LinkContactEvent

    data class ContactFieldValueData(val contactFieldValue: String?) : LinkContactData {
        override fun toLinkContactEvent(): SdkEvent.Internal.Sdk.LinkContactEvent {
            val value = requireNotNull(contactFieldValue)
            value.validateNotBlank()

            return SdkEvent.Internal.Sdk.LinkContact(contactFieldValue = value)
        }
    }

    data class OpenIdTokenData(val openIdToken: String) : LinkContactData {
        override fun toLinkContactEvent(): SdkEvent.Internal.Sdk.LinkContactEvent {
            openIdToken.validateNotBlank()

            return SdkEvent.Internal.Sdk.LinkAuthenticatedContact(openIdToken = openIdToken)
        }
    }
}
