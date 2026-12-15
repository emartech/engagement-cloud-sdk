package com.sap.ec.api.config

import com.sap.ec.core.device.notification.WebNotificationSettings
import com.sap.ec.core.device.notification.WebNotificationSettingsCollectorApi

internal class JSConfig(
    private val configApi: ConfigApi,
    private val webNotificationSettingsCollector: WebNotificationSettingsCollectorApi,
) : JSConfigApi {

    override suspend fun getApplicationCode(): String? = configApi.getApplicationCode()

    override suspend fun getClientId(): String = configApi.getClientId()

    override suspend fun getLanguageCode(): String = configApi.getLanguageCode()

    override suspend fun getApplicationVersion(): String = configApi.getApplicationVersion()

    override suspend fun getSdkVersion(): String = configApi.getSdkVersion()

    override suspend fun getCurrentSdkState(): String = configApi.getCurrentSdkState().toJsSdkState()

    override suspend fun changeApplicationCode(applicationCode: String) {
        configApi.changeApplicationCode(applicationCode).getOrThrow()
    }

    override suspend fun setLanguage(language: String) {
        configApi.setLanguage(language).getOrThrow()
    }

    override suspend fun resetLanguage() {
        configApi.resetLanguage().getOrThrow()
    }

    override suspend fun getNotificationSettings(): WebNotificationSettings = webNotificationSettingsCollector.collect()
}
