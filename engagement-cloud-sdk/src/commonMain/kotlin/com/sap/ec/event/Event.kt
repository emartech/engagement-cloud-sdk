package com.sap.ec.event

import com.sap.ec.InternalSdkApi
import com.sap.ec.KotlinPlatform
import com.sap.ec.SdkConstants
import com.sap.ec.SdkConstants.APPLY_APPCODE_BASED_REMOTE_CONFIG_EVENT_NAME
import com.sap.ec.SdkConstants.APPLY_GLOBAL_REMOTE_CONFIG_EVENT_NAME
import com.sap.ec.SdkConstants.APP_START_EVENT_NAME
import com.sap.ec.SdkConstants.CHANGE_APP_CODE_NAME
import com.sap.ec.SdkConstants.CHANGE_LANGUAGE_EVENT_NAME
import com.sap.ec.SdkConstants.CLEAR_PUSH_TOKEN_EVENT_NAME
import com.sap.ec.SdkConstants.DISMISS_EVENT_NAME
import com.sap.ec.SdkConstants.INAPP_VIEWED_EVENT_NAME
import com.sap.ec.SdkConstants.LINK_AUTHENTICATED_CONTACT_NAME
import com.sap.ec.SdkConstants.LINK_CONTACT_NAME
import com.sap.ec.SdkConstants.LOG_EVENT_NAME
import com.sap.ec.SdkConstants.METRIC_EVENT_NAME
import com.sap.ec.SdkConstants.ON_EVENT_ACTION_ORIGIN
import com.sap.ec.SdkConstants.ON_EVENT_ACTION_REPORTING_EVENT_NAME
import com.sap.ec.SdkConstants.PUSH_CLICKED_EVENT_NAME
import com.sap.ec.SdkConstants.REGISTER_DEVICE_INFO_EVENT_NAME
import com.sap.ec.SdkConstants.REGISTER_PUSH_TOKEN_EVENT_NAME
import com.sap.ec.SdkConstants.REMOTE_CONFIG_UPDATE_REQUIRED_EVENT_NAME
import com.sap.ec.SdkConstants.REREGISTRATION_REQUIRED_EVENT_NAME
import com.sap.ec.SdkConstants.SESSION_END_EVENT_NAME
import com.sap.ec.SdkConstants.SESSION_START_EVENT_NAME
import com.sap.ec.SdkConstants.TRACK_DEEPLINK_NAME
import com.sap.ec.SdkConstants.UNLINK_CONTACT_NAME
import com.sap.ec.SdkConstants.WEBPUSH_CLICKED_EVENT_NAME
import com.sap.ec.SdkConstants.WEB_VIEWED_EVENT_NAME
import com.sap.ec.core.db.events.EventsDaoApi
import com.sap.ec.core.log.LogLevel
import com.sap.ec.core.log.Logger
import com.sap.ec.core.providers.TimestampProvider
import com.sap.ec.core.providers.UUIDProvider
import com.sap.ec.currentPlatform
import com.sap.ec.mobileengage.embeddedmessaging.models.MessageTagUpdate
import com.sap.ec.mobileengage.inapp.InAppMessage
import com.sap.ec.networking.clients.event.model.DeviceEvent
import com.sap.ec.recommendation.models.CartItem
import com.sap.ec.recommendation.models.requestRecommendation.RecommendationOptions
import io.ktor.http.Url
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

sealed interface OnlineSdkEvent : SdkEvent {
    var nackCount: Int

    suspend fun ack(eventsDao: EventsDaoApi, sdkLogger: Logger) {
        try {
            eventsDao.removeEvent(this)
        } catch (exception: Exception) {
            currentCoroutineContext().ensureActive()
            sdkLogger.error(
                "OnlineSdkEvent - ack: error acking OnlineSdkEvent",
                exception,
                buildJsonObject {
                    put("event", this.toString())
                },
                isRemoteLog = this !is SdkEvent.Internal.LogEvent,
            )
        }
    }

    suspend fun nack(eventsDao: EventsDaoApi, sdkLogger: Logger) {
        try {
            this.nackCount++
            if (this.nackCount >= 3) {
                eventsDao.removeEvent(this)
            } else {
                eventsDao.upsertEvent(this)
            }
        } catch (exception: Exception) {
            currentCoroutineContext().ensureActive()
            sdkLogger.error(
                "OnlineSdkEvent - nack: error nack OnlineSdkEvent",
                exception,
                buildJsonObject {
                    put("event", this.toString())
                },
                isRemoteLog = this !is SdkEvent.Internal.LogEvent,
            )
        }
    }
}

sealed interface RecommendationEvent {
    val id: String
}

internal suspend fun List<OnlineSdkEvent>.ack(eventsDao: EventsDaoApi, sdkLogger: Logger) {
    this.forEach {
        it.ack(eventsDao, sdkLogger)
    }
}

internal suspend fun List<OnlineSdkEvent>.nack(eventsDao: EventsDaoApi, sdkLogger: Logger) {
    this.forEach {
        it.nack(eventsDao, sdkLogger)
    }
}

@InternalSdkApi
@OptIn(ExperimentalSerializationApi::class, ExperimentalTime::class)
@Serializable
@JsonClassDiscriminator("fullClassName")
sealed interface SdkEvent {
    val id: String
    val type: String
    val timestamp: Instant

    @Serializable
    sealed interface DeviceEvent : SdkEvent {
        val name: String

        fun createAttributesMap(): Map<String, String>?

        fun createDeviceEventFromAttributesMap(attributes: Map<String, String>?): com.sap.ec.networking.clients.event.model.DeviceEvent =
            DeviceEvent(
                type = this.type,
                name = this.name,
                timestamp = this.timestamp,
                attributes = attributes,
                trackingInfo = null,
                reporting = null,
            )

        fun toDeviceEvent(
            platformCategory: String = SdkConstants.MOBILE_PLATFORM_CATEGORY,
            pageLocation: String,
        ): com.sap.ec.networking.clients.event.model.DeviceEvent {
            val pageLocation = if (platformCategory == SdkConstants.WEB_PLATFORM_CATEGORY) {
                SdkConstants.PAGE_LOCATION_ATTRIBUTE_KEY to pageLocation
            } else {
                null
            }
            val attributesMap = createAttributesMap()
            val extendedAttributesMap: Map<String, String>? =
                if (attributesMap == null && pageLocation == null) {
                    null
                } else {
                    buildMap {
                        attributesMap?.let { putAll(it) }
                        pageLocation?.let { put(it.first, it.second) }
                    }
                }
            return createDeviceEventFromAttributesMap(extendedAttributesMap)
        }
    }

    sealed interface DeviceEventWithCustomAttributes : DeviceEvent {
        val attributes: JsonObject?

        override fun createAttributesMap(): Map<String, String>? = buildMap {
            attributes?.forEach { (key, value) ->
                put(key, value.jsonPrimitive.content)
            }
        }
    }

    sealed interface External : SdkEvent {

        sealed interface RecommendationTrackEvent :
            External,
            OnlineSdkEvent,
            RecommendationEvent {
            override val type: String get() = "RecommendationTrackEvent"

            @Serializable
            data class ItemView(
                val itemId: String,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent

            @Serializable
            data class Cart(
                val items: List<CartItem>,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent

            @Serializable
            data class Purchase(
                val orderId: String,
                val items: List<CartItem>,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent

            @Serializable
            data class CategoryView(
                val categoryPath: String,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent

            @Serializable
            data class Search(
                val searchTerm: String,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent

            @Serializable
            data class Tag(
                val tag: String,
                val attributes: Map<String, String>? = null,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : RecommendationTrackEvent
        }

        @Serializable
        data class Custom(
            override val id: String = UUIDProvider().provide(),
            override val name: String,
            override val attributes: JsonObject? = null,
            override val timestamp: Instant = TimestampProvider().provide(),
            override var nackCount: Int = 0,
        ) : External,
            OnlineSdkEvent,
            DeviceEventWithCustomAttributes {
            override val type: String = "custom"
        }

        @Serializable
        data class NavigateEvent(
            override val id: String = UUIDProvider().provide(),
            override val timestamp: Instant,
            val location: String,
            override var nackCount: Int = 0,
        ) : External,
            OnlineSdkEvent,
            DeviceEvent {
            override val type: String = "internal"
            override val name: String = "navigate"

            override fun createAttributesMap(): Map<String, String> = buildMap {
                put("location", location)
            }
        }
    }


    @Serializable
    sealed interface Internal : SdkEvent {

        sealed interface EmbeddedMessaging :
            Internal,
            OnlineSdkEvent {

            @Serializable
            data class FetchBadgeCount(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "fetchBadgeCount",
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int,
            ) : EmbeddedMessaging

            @Serializable
            data class FetchMessages(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "fetchMessages",
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int,
                val offset: Int,
                val filterUnopenedMessages: Boolean = false,
                val categoryIds: List<String> = emptyList(),
            ) : EmbeddedMessaging

            @Serializable
            data class FetchNextPage(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "fetchNextPage",
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int,
                val offset: Int,
                val categoryIds: List<String>,
                val filterUnopenedMessages: Boolean = false,
            ) : EmbeddedMessaging


            @Serializable
            data class TriggerRefresh(
                override val type: String = "triggerRefresh",
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
            ) : Internal

            @Serializable
            data class FetchMeta(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "fetchMeta",
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : EmbeddedMessaging,
                SetupFlowEvent

            @Serializable
            data class UpdateTagsForMessages(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "updateTagsForMessages",
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int,
                val updateData: MessageTagUpdate,
            ) : EmbeddedMessaging
        }

        sealed interface Reporting :
            Internal,
            OnlineSdkEvent,
            DeviceEventWithCustomAttributes {
            val reporting: String?
            val trackingInfo: String

            override fun createDeviceEventFromAttributesMap(
                attributes: Map<String, String>?,
            ): com.sap.ec.networking.clients.event.model.DeviceEvent = DeviceEvent(
                type = this.type,
                name = this.name,
                timestamp = this.timestamp,
                attributes = attributes,
                trackingInfo = this.trackingInfo,
                reporting = this.reporting,
            )
        }

        sealed interface Custom :
            Internal,
            OnlineSdkEvent,
            DeviceEventWithCustomAttributes

        sealed interface LogEvent :
            Internal,
            OnlineSdkEvent {
            val level: LogLevel
            val attributes: JsonObject?
        }

        sealed interface SetupFlowEvent :
            Internal,
            OnlineSdkEvent

        /**
         * Use this interface for events that should be processed even then the SDK is not in at least OnHold state.
         */
        sealed interface OperationalEvent :
            Internal,
            OnlineSdkEvent {
            val applicationCode: String?
            val targetUrl: Url?

            fun withUrl(url: Url): OperationalEvent
        }

        @Serializable
        sealed class Sdk : Internal {
            override val type: String = "internal"

            data class RequestRecommendation(
                override val id: String = UUIDProvider().provide(),
                override val type: String = "internal",
                override val timestamp: Instant = TimestampProvider().provide(),
                val options: RecommendationOptions,
                val contextEvent: External.RecommendationTrackEvent? = null,
            ) : Sdk(),
                RecommendationEvent

            sealed class Answer : Sdk() {

                override val id: String = UUIDProvider().provide()
                abstract val originId: String
                override val timestamp: Instant = TimestampProvider().provide()

                data class Response<T>(override val originId: String, val result: Result<T>) : Answer()
            }

            @Serializable
            data class Log(
                override val level: LogLevel,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                override val attributes: JsonObject? = null,
                val name: String = LOG_EVENT_NAME,
            ) : Sdk(),
                LogEvent

            @Serializable
            data class Metric(
                override val level: LogLevel = LogLevel.Metric,
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                override val attributes: JsonObject? = null,
                val name: String = METRIC_EVENT_NAME,
            ) : Sdk(),
                LogEvent

            @Serializable
            data class Dismiss(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                val name: String = DISMISS_EVENT_NAME,
            ) : Sdk()

            @Serializable
            data class ReregistrationRequired(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                val name: String = REREGISTRATION_REQUIRED_EVENT_NAME,
            ) : Sdk()

            @Serializable
            data class RegisterDeviceInfo(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = REGISTER_DEVICE_INFO_EVENT_NAME,
            ) : Sdk(),
                OnlineSdkEvent,
                SetupFlowEvent

            @Serializable
            data class ChangeLanguage(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = CHANGE_LANGUAGE_EVENT_NAME,
            ) : Sdk(),
                OnlineSdkEvent

            @Serializable
            data class RegisterPushToken(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val pushToken: String,
                val name: String = REGISTER_PUSH_TOKEN_EVENT_NAME,
            ) : Sdk(),
                OnlineSdkEvent,
                SetupFlowEvent

            @Serializable
            data class ClearPushToken(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = CLEAR_PUSH_TOKEN_EVENT_NAME,
                override val applicationCode: String?,
                override val targetUrl: Url? = null,
            ) : Sdk(),
                OnlineSdkEvent,
                OperationalEvent {
                override fun withUrl(url: Url): OperationalEvent = this.copy(targetUrl = url)
            }

            @Serializable
            data class RemoteConfigUpdateRequired(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                val name: String = REMOTE_CONFIG_UPDATE_REQUIRED_EVENT_NAME,
            ) : Sdk()

            @Serializable
            data class ApplyAppCodeBasedRemoteConfig(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = APPLY_APPCODE_BASED_REMOTE_CONFIG_EVENT_NAME,
            ) : Sdk(),
                OnlineSdkEvent,
                SetupFlowEvent

            @Serializable
            data class ApplyGlobalRemoteConfig(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = APPLY_GLOBAL_REMOTE_CONFIG_EVENT_NAME,
                override val applicationCode: String? = null,
                override val targetUrl: Url? = null,
            ) : Sdk(),
                OperationalEvent,
                SetupFlowEvent {
                override fun withUrl(url: Url): OperationalEvent = this
            }

            @Serializable
            data class ChangeAppCode(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val applicationCode: String,
                val name: String = CHANGE_APP_CODE_NAME,
            ) : Sdk(),
                OnlineSdkEvent

            sealed interface LinkContactEvent :
                Internal,
                OnlineSdkEvent,
                SetupFlowEvent

            @Serializable
            data class LinkContact(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val contactFieldValue: String,
                val name: String = LINK_CONTACT_NAME,
            ) : Sdk(),
                OnlineSdkEvent,
                LinkContactEvent

            @Serializable
            data class LinkAuthenticatedContact(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val openIdToken: String,
                val name: String = LINK_AUTHENTICATED_CONTACT_NAME,
            ) : Sdk(),
                OnlineSdkEvent,
                LinkContactEvent

            @Serializable
            data class UnlinkContact(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val name: String = UNLINK_CONTACT_NAME,
                override val applicationCode: String?,
                override val targetUrl: Url? = null,
            ) : Sdk(),
                OnlineSdkEvent,
                OperationalEvent {
                override fun withUrl(url: Url): OperationalEvent = this.copy(targetUrl = url)
            }

            @Serializable
            data class TrackDeepLink(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val trackingId: String,
                val name: String = TRACK_DEEPLINK_NAME,
            ) : Sdk(),
                OnlineSdkEvent

            @Serializable
            data class AppStart(
                override val id: String = UUIDProvider().provide(),
                override val attributes: JsonObject? = null,
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                override val name: String = APP_START_EVENT_NAME,
            ) : Sdk(),
                Custom,
                SetupFlowEvent

            @Serializable
            data class SessionStart(
                override val id: String = UUIDProvider().provide(),
                override val attributes: JsonObject? = null,
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                override val name: String = SESSION_START_EVENT_NAME,
            ) : Sdk(),
                Custom

            @Serializable
            data class SessionEnd(
                override val id: String = UUIDProvider().provide(),
                override val attributes: JsonObject? = null,
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
                val duration: Long,
                override val name: String = SESSION_END_EVENT_NAME,
            ) : Sdk(),
                Custom
        }

        @Serializable
        sealed class Push(val name: String) : Internal {
            override val type: String = "internal"

            @Serializable
            data class Clicked(
                override val id: String = UUIDProvider().provide(),
                override val reporting: String,
                override val trackingInfo: String,
                val origin: String,
                override val attributes: JsonObject? = null,
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : Push(if (currentPlatform == KotlinPlatform.JS) WEBPUSH_CLICKED_EVENT_NAME else PUSH_CLICKED_EVENT_NAME),
                Reporting
        }

        @Serializable
        data class OnEventActionExecuted(
            override val type: String = "internal",
            override val id: String = UUIDProvider().provide(),
            override val reporting: String?,
            override val trackingInfo: String,
            override val attributes: JsonObject? = null,
            override val timestamp: Instant = TimestampProvider().provide(),
            override var nackCount: Int = 0,
            override val name: String = ON_EVENT_ACTION_REPORTING_EVENT_NAME,
            val origin: String = ON_EVENT_ACTION_ORIGIN,
        ) : Internal,
            Reporting

        @Serializable
        sealed class InApp(val name: String) : Internal {
            override val type: String = "internal"

            @Serializable
            data class Viewed(
                override val id: String = UUIDProvider().provide(),
                override val attributes: JsonObject?,
                override val timestamp: Instant = TimestampProvider().provide(),
                override val reporting: String? = null,
                override val trackingInfo: String,
                override var nackCount: Int = 0,
            ) : InApp(if (currentPlatform == KotlinPlatform.JS) WEB_VIEWED_EVENT_NAME else INAPP_VIEWED_EVENT_NAME),
                Reporting

            @Serializable
            data class ButtonClicked(
                override val id: String = UUIDProvider().provide(),
                override val reporting: String,
                override val trackingInfo: String,
                val origin: String,
                val reportingName: String,
                override val attributes: JsonObject? = null,
                override val timestamp: Instant = TimestampProvider().provide(),
                override var nackCount: Int = 0,
            ) : InApp(reportingName),
                Reporting

            @Serializable
            data class Present(
                override val id: String = UUIDProvider().provide(),
                override val timestamp: Instant = TimestampProvider().provide(),
                override val type: String = "inAppPresent",
                val inAppMessage: InAppMessage,
            ) : Internal
        }

        @Serializable
        data class SilentPush(
            override val type: String = "internal",
            override val id: String = UUIDProvider().provide(),
            override val timestamp: Instant,
        ) : Internal

        @Serializable
        data class OnEventAction(
            override val type: String = "internal",
            override val id: String = UUIDProvider().provide(),
            override val timestamp: Instant,
        ) : Internal

        @Serializable
        data class BadgeCount(
            override val type: String = "internal",
            override val id: String = UUIDProvider().provide(),
            override val timestamp: Instant,
        ) : Internal
    }
}
