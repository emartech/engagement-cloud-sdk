package com.sap.ec.api.inapp

import kotlinx.serialization.Serializable

@Serializable
internal sealed interface InAppCall {

    @Serializable
    class Pause : InAppCall {
        override fun equals(other: Any?): Boolean = other is Pause

        override fun hashCode(): Int = this::class.hashCode()
    }

    @Serializable
    class Resume : InAppCall {
        override fun equals(other: Any?): Boolean = other is Resume

        override fun hashCode(): Int = this::class.hashCode()
    }
}
