package com.sap.ec.di

import com.sap.ec.changeappcode.states.ClearLinkedContactState
import com.sap.ec.core.channel.SdkEventEmitterApi
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.state.State
import com.sap.ec.core.state.StateMachine
import com.sap.ec.core.state.StateMachineApi
import com.sap.ec.disable.DisableOrganizer
import com.sap.ec.disable.DisableOrganizerApi
import com.sap.ec.disable.states.ClearDeviceInfoState
import com.sap.ec.disable.states.ClearEventsState
import com.sap.ec.disable.states.ClearPushTokenOnDisableState
import com.sap.ec.disable.states.ClearRecommendationCartState
import com.sap.ec.disable.states.ClearStoredConfigState
import com.sap.ec.disable.states.UnlinkContactOnDisableState
import com.sap.ec.enable.EnableOrganizer
import com.sap.ec.enable.EnableOrganizerApi
import com.sap.ec.enable.states.AppStartState
import com.sap.ec.enable.states.ApplyAppCodeBasedRemoteConfigState
import com.sap.ec.enable.states.CollectDeviceInfoState
import com.sap.ec.enable.states.FetchEmbeddedMessagingMetaState
import com.sap.ec.enable.states.FetchJsBridgeState
import com.sap.ec.enable.states.RegisterClientState
import com.sap.ec.enable.states.RegisterPushTokenState
import com.sap.ec.enable.states.RestoreSavedSdkEventsState
import com.sap.ec.mobileengage.config.FollowUpChangeAppCodeOrganizer
import com.sap.ec.mobileengage.config.FollowUpChangeAppCodeOrganizerApi
import com.sap.ec.networking.clients.EventBasedClientApi
import com.sap.ec.networking.clients.reregistration.ReregistrationClient
import com.sap.ec.recommendation.models.CartItem
import com.sap.ec.reregistration.states.ClearLastSentPushTokenState
import com.sap.ec.reregistration.states.ClearRequestContextTokensState
import com.sap.ec.reregistration.states.LinkContactState
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal object SetupInjection {
    val setupModules = module {
        single<State>(named(StateTypes.CollectDeviceInfo)) {
            CollectDeviceInfoState(
                deviceInfoCollector = get(),
                requestContext = get()
            )
        }
        single<State>(named(StateTypes.RegisterPushToken)) {
            RegisterPushTokenState(
                storage = get(),
                sdkEventDistributor = get(),
            )
        }
        single<State>(named(StateTypes.RegisterClient)) {
            RegisterClientState(
                sdkEventDistributor = get()
            )
        }
        single<State>(named(StateTypes.ApplyAppCodeBasedRemoteConfig)) {
            ApplyAppCodeBasedRemoteConfigState(sdkEventDistributor = get())
        }
        single<State>(named(StateTypes.RestoreSavedSdkEvents)) {
            RestoreSavedSdkEventsState(
                eventsDao = get(),
                sdkEventEmitter = get<SdkEventEmitterApi>(),
                sdkLogger = get { parametersOf(RestoreSavedSdkEventsState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.UnlinkContactOnDisable)) {
            UnlinkContactOnDisableState(
                operationalEventDistributor = get(),
                requestContext = get(),
                sdkContext = get(),
                sdkLogger = get { parametersOf(UnlinkContactOnDisableState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.AppStart)) {
            AppStartState(
                sdkEventDistributor = get(),
                timestampProvider = get(),
                uuidProvider = get()
            )
        }
        single<State>(named(StateTypes.ClearRequestContextTokens)) {
            ClearRequestContextTokensState(
                requestContext = get(),
                sdkLogger = get { parametersOf(ClearRequestContextTokensState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.ClearDeviceInfo)) {
            ClearDeviceInfoState(
                deviceInfoStorage = get()
            )
        }
        single<State>(named(StateTypes.ClearRecommendationCart)) {
            ClearRecommendationCartState(
                cartItemStorage = get<ThreadSafePersistentStoreApi<CartItem>>(
                    named(
                        ThreadSafePersistentStoreTypes.RecommendationCartItems
                    )
                ),
                sdkLogger = get { parametersOf(ClearRecommendationCartState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.ClearPushTokenOnDisable)) {
            ClearPushTokenOnDisableState(
                operationalEventDistributor = get(),
                storage = get(),
                sdkContext = get()
            )
        }
        single<State>(named(StateTypes.ClearLastSentPushToken)) {
            ClearLastSentPushTokenState(
                storage = get()
            )
        }
        single<State>(named(StateTypes.LinkContact)) {
            LinkContactState(
                sdkContext = get(),
                sdkEventDistributor = get(),
                sdkLogger = get { parametersOf(LinkContactState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.ClearLinkedContact)) {
            ClearLinkedContactState(
                requestContext = get(),
                sdkLogger = get { parametersOf(ClearLinkedContactState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.ClearStoredConfig)) {
            ClearStoredConfigState(
                sdkContext = get(),
                sdkLogger = get { parametersOf(ClearStoredConfigState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.ClearEvents)) {
            ClearEventsState(eventsDao = get())
        }
        single<State>(named(StateTypes.FetchEmbeddedMessagingMetaState)) {
            FetchEmbeddedMessagingMetaState(
                sdkEventDistributor = get(),
                sdkContext = get(),
                sdkLogger = get { parametersOf(FetchEmbeddedMessagingMetaState::class.simpleName) }
            )
        }
        single<State>(named(StateTypes.FetchJsBridge)) {
            FetchJsBridgeState(
                jsBridgeClient = get(),
                sdkLogger = get { parametersOf(FetchJsBridgeState::class.simpleName) }
            )
        }
        single<StateMachineApi>(named(StateMachineTypes.MobileEngageEnable)) {
            StateMachine(
                states = listOf(
                    get<State>(named(StateTypes.CollectDeviceInfo)),
                    get<State>(named(StateTypes.ApplyAppCodeBasedRemoteConfig)),
                    get<State>(named(StateTypes.FetchJsBridge)),
                    get<State>(named(StateTypes.RegisterClient)),
                    get<State>(named(StateTypes.RegisterPushToken)),
                    get<State>(named(StateTypes.RestoreSavedSdkEvents)),
                    get<State>(named(StateTypes.AppStart)),
                    get<State>(named(StateTypes.FetchEmbeddedMessagingMetaState)),
                ),
                name = StateMachineTypes.MobileEngageEnable.name,
                logger = get { parametersOf(StateMachineTypes.MobileEngageEnable.name) }
            )
        }
        single<StateMachineApi>(named(StateMachineTypes.MobileEngageReregistration)) {
            StateMachine(
                states = listOf(
                    get<State>(named(StateTypes.ClearLinkedContact)),
                    get<State>(named(StateTypes.ClearLastSentPushToken)),
                    get<State>(named(StateTypes.ClearRequestContextTokens)),
                    get<State>(named(StateTypes.ClearDeviceInfo)),
                    get<State>(named(StateTypes.ApplyAppCodeBasedRemoteConfig)),
                    get<State>(named(StateTypes.RegisterClient)),
                    get<State>(named(StateTypes.RegisterPushToken)),
                    get<State>(named(StateTypes.LinkContact))
                ),
                name = StateMachineTypes.MobileEngageReregistration.name,
                logger = get { parametersOf(StateMachineTypes.MobileEngageReregistration.name) }
            )
        }
        single<StateMachineApi>(named(StateMachineTypes.FollowUpChangeAppCode)) {
            StateMachine(
                states = listOf(
                    get<State>(named(StateTypes.ClearLinkedContact)),
                    get<State>(named(InitStateTypes.ApplySDKDefaultRemoteConfig)),
                    get<State>(named(InitStateTypes.ApplyGlobalRemoteConfig)),
                    get<State>(named(StateTypes.ApplyAppCodeBasedRemoteConfig)),
                    get<State>(named(StateTypes.FetchEmbeddedMessagingMetaState)),
                ),
                name = StateMachineTypes.FollowUpChangeAppCode.name,
                logger = get { parametersOf(StateMachineTypes.FollowUpChangeAppCode.name) }
            )
        }
        single<StateMachineApi>(named(StateMachineTypes.MobileEngageDisable)) {
            StateMachine(
                states = listOf(
                    get<State>(named(StateTypes.UnlinkContactOnDisable)),
                    get<State>(named(StateTypes.ClearPushTokenOnDisable)),
                    get<State>(named(StateTypes.ClearEvents)),
                    get<State>(named(StateTypes.ClearStoredConfig)),
                    get<State>(named(StateTypes.ClearRequestContextTokens)),
                    get<State>(named(StateTypes.ClearDeviceInfo)),
                    get<State>(named(StateTypes.ClearRecommendationCart)),
                    get<State>(named(InitStateTypes.ApplySDKDefaultRemoteConfig)),
                    get<State>(named(InitStateTypes.ApplyGlobalRemoteConfig)),
                ),
                name = StateMachineTypes.MobileEngageDisable.name,
                logger = get { parametersOf(StateMachineTypes.MobileEngageDisable.name) }
            )
        }
        single<StateMachineApi>(named(StateMachineTypes.ResetSdkContext)) {
            StateMachine(
                states = listOf(
                    get<State>(named(StateTypes.ClearStoredConfig)),
                    get<State>(named(StateTypes.ClearRequestContextTokens)),
                    get<State>(named(StateTypes.ClearDeviceInfo)),
                    get<State>(named(InitStateTypes.ApplySDKDefaultRemoteConfig)),
                    get<State>(named(InitStateTypes.ApplyGlobalRemoteConfig)),
                ),
                name = StateMachineTypes.ResetSdkContext.name,
                logger = get { parametersOf(StateMachineTypes.ResetSdkContext.name) }
            )
        }
        single<EnableOrganizerApi> {
            EnableOrganizer(
                mobileEngageEnableStateMachine = get(named(StateMachineTypes.MobileEngageEnable)),
                resetSdkContextStateMachine = get(named(StateMachineTypes.ResetSdkContext)),
                sdkContext = get(),
                ecSdkSession = get(),
                sdkLogger = get { parametersOf(EnableOrganizer::class.simpleName) }
            )
        }
        single<DisableOrganizerApi> {
            DisableOrganizer(
                mobileEngageDisableStateMachine = get(named(StateMachineTypes.MobileEngageDisable)),
                sdkContext = get(),
                ecSdkSession = get(),
                sdkLogger = get { parametersOf(DisableOrganizer::class.simpleName) },
            )
        }
        single<FollowUpChangeAppCodeOrganizerApi> {
            FollowUpChangeAppCodeOrganizer(
                followUpChangeAppCodeStateMachine = get(named(StateMachineTypes.FollowUpChangeAppCode)),
                resetSdkContextStateMachine = get(named(StateMachineTypes.ResetSdkContext)),
                sdkContext = get(),
                ecSdkSession = get(),
                logger = get { parametersOf(FollowUpChangeAppCodeOrganizer::class.simpleName) }
            )
        }
        single<EventBasedClientApi>(named(EventBasedClientTypes.Reregistration)) {
            ReregistrationClient(
                sdkEventManager = get(),
                sdkContext = get(),
                mobileEngageReregistrationStateMachine = get(named(StateMachineTypes.MobileEngageReregistration)),
                applicationScope = get(named(CoroutineScopeTypes.Application)),
                sdkLogger = get { parametersOf(ReregistrationClient::class.simpleName) })
        }
    }
}

internal enum class StateMachineTypes {
    MobileEngageEnable, MobileEngageDisable, Init, MobileEngageReregistration, FollowUpChangeAppCode, ResetSdkContext
}

internal enum class StateTypes {
    CollectDeviceInfo,
    ApplyAppCodeBasedRemoteConfig,
    RegisterClient,
    RegisterPushToken,
    AppStart,
    RestoreSavedSdkEvents,
    ClearRequestContextTokens,
    ClearPushTokenOnDisable,
    ClearLastSentPushToken,
    LinkContact,
    UnlinkContactOnDisable,
    ClearLinkedContact,
    ClearStoredConfig,
    ClearEvents,
    ClearDeviceInfo,
    ClearRecommendationCart,
    FetchEmbeddedMessagingMetaState,
    FetchJsBridge,
}