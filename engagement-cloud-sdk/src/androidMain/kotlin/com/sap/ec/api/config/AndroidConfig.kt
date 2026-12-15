package com.sap.ec.api.config

import com.sap.ec.api.SdkState
import com.sap.ec.core.device.notification.AndroidNotificationSettings
import com.sap.ec.core.device.notification.AndroidNotificationSettingsCollectorApi

internal class AndroidConfig(
    private val configApi: ConfigApi,
    private val androidNotificationSettingsCollector: AndroidNotificationSettingsCollectorApi,
) : AndroidConfigApi {

    override suspend fun getApplicationCode(): String? = configApi.getApplicationCode()

    override suspend fun getClientId(): String = configApi.getClientId()

    override suspend fun getLanguageCode(): String = configApi.getLanguageCode()

    override suspend fun getApplicationVersion(): String = configApi.getApplicationVersion()

    override suspend fun getSdkVersion(): String = configApi.getSdkVersion()

    override suspend fun changeApplicationCode(applicationCode: String): Result<Unit> = configApi.changeApplicationCode(applicationCode)

    override suspend fun setLanguage(language: String): Result<Unit> = configApi.setLanguage(language)

    override suspend fun resetLanguage(): Result<Unit> = configApi.resetLanguage()

    override suspend fun getCurrentSdkState(): SdkState = configApi.getCurrentSdkState()

    override suspend fun getNotificationSettings(): AndroidNotificationSettings = androidNotificationSettingsCollector.collect()
}
