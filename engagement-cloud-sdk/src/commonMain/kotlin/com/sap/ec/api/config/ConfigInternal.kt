package com.sap.ec.api.config

import com.sap.ec.event.ConfigEvent
import com.sap.ec.config.ApplicationCode
import com.sap.ec.config.validate
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.language.LanguageHandlerApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.event.SdkEvent
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
internal class ConfigInternal(
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val threadSafePersistentStore: ThreadSafePersistentStoreApi<ConfigCall>,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider,
    private val sdkLogger: Logger,
    private val languageHandler: LanguageHandlerApi,
    private val sdkContext: SdkContextApi
) : ConfigInstance {

    override suspend fun changeApplicationCode(applicationCode: String) {
        val appCode = ApplicationCode(applicationCode.uppercase())
        appCode.validate(sdkLogger, sdkContext.globalRemoteConfigApplicationCodeValidationRegex)
        if (appCode.value == sdkContext.getSdkConfig()?.applicationCode) {
            sdkLogger.info("The new appcode is the same as the currently used.")
        } else {
            val response = sdkEventDistributor.registerEvent(
                ConfigEvent.ChangeAppCode(
                    id = uuidProvider.provide(),
                    timestamp = timestampProvider.provide(),
                    applicationCode = appCode.value
                )
            ).await<SdkEvent.Internal.Sdk.Answer.Response<Any>>()
            response.result.getOrThrow()
        }
    }

    override suspend fun setLanguage(language: String) {
        languageHandler.handleLanguage(language)
    }

    override suspend fun resetLanguage() {
        languageHandler.handleLanguage(null)
    }

    override suspend fun activate() {
        sdkLogger.debug("ConfigInternal - activate")
        threadSafePersistentStore.dequeue {
            when (it) {
                is ConfigCall.ChangeApplicationCode -> changeApplicationCode(it.applicationCode)
                is ConfigCall.SetLanguage -> setLanguage(it.language)
                is ConfigCall.ResetLanguage -> resetLanguage()
            }
        }
    }
}