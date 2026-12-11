package com.sap.ec.api.contact.model

internal sealed interface ContactApiEvent {

    data class LinkContact(val contactFieldValue: String) : ContactApiEvent

    data class LinkAuthenticatedContact(val openIdToken: String) : ContactApiEvent

    data object UnlinkContact : ContactApiEvent
}
