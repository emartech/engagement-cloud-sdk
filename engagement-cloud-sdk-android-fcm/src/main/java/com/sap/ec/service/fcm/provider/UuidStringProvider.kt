package com.sap.ec.service.fcm.provider

import java.util.UUID

class UuidStringProvider {

    fun provide(): String = UUID.randomUUID().toString()
}
