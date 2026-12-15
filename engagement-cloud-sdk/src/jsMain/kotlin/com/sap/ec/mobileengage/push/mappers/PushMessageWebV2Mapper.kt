package com.sap.ec.mobileengage.push.mappers

import com.sap.ec.InternalSdkApi
import com.sap.ec.api.event.model.EventSource
import com.sap.ec.core.log.ConsoleLogger
import com.sap.ec.core.log.LogLevel
import com.sap.ec.core.mapper.Mapper
import com.sap.ec.mobileengage.action.models.BasicAppEventActionModel
import com.sap.ec.mobileengage.action.models.PresentableActionModel
import com.sap.ec.mobileengage.action.models.addAppEventSource
import com.sap.ec.mobileengage.action.models.addSource
import com.sap.ec.mobileengage.inapp.networking.models.PushToInAppPayload
import com.sap.ec.mobileengage.push.ActionableData
import com.sap.ec.mobileengage.push.DisplayableData
import com.sap.ec.mobileengage.push.model.JsPlatformData
import com.sap.ec.mobileengage.push.model.JsPushMessage
import com.sap.ec.mobileengage.push.model.v1.RemoteWebPushMessageV2
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive


@InternalSdkApi
class PushMessageWebV2Mapper(private val json: Json, private val logger: ConsoleLogger) : Mapper<String, JsPushMessage> {

    override suspend fun map(from: String): JsPushMessage? {
        return try {
            val remoteMessage = json.decodeFromString<RemoteWebPushMessageV2>(from)

            val defaultTapAction = remoteMessage.notification.defaultAction?.let { action ->
                when (action) {
                    is BasicAppEventActionModel -> action.addSource(EventSource.Push)
                    else -> action
                }
            }
            val actions: List<PresentableActionModel>? = remoteMessage.notification.actions
                ?.addAppEventSource(EventSource.Push)
            val pushToInAppPayload: PushToInAppPayload? = null
            val actionableData =
                if (actions != null || defaultTapAction != null || pushToInAppPayload != null) {
                    ActionableData(
                        actions = actions,
                        defaultTapAction = defaultTapAction,
                    )
                } else {
                    null
                }

            return JsPushMessage(
                trackingInfo = remoteMessage.ems.trackingInfo,
                reporting = remoteMessage.notification.reporting,
                JsPlatformData,
                remoteMessage.notification.badgeCount,
                actionableData,
                DisplayableData(
                    remoteMessage.notification.title,
                    remoteMessage.notification.body,
                    iconUrlString = remoteMessage.notification.icon,
                    imageUrlString = remoteMessage.notification.imageUrl,
                ),
            )
        } catch (exception: Exception) {
            currentCoroutineContext().ensureActive()
            logger.logToConsole(
                "WebPushMessageV2Mapper",
                LogLevel.Error,
                "Error mapping push message",
                exception,
                JsonObject(
                    mapOf(
                        "payload" to JsonPrimitive(from),
                    ),
                ),
            )
            null
        }
    }
}
