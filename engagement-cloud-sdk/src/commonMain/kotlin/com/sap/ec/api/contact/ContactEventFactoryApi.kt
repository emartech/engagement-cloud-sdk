package com.sap.ec.api.contact

import com.sap.ec.api.contact.model.ContactApiEvent
import com.sap.ec.event.ContactEvent

internal interface ContactEventFactoryApi {
    suspend fun create(event: ContactApiEvent): Result<ContactEvent>
}
