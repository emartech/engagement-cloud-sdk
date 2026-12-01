package com.sap.ec

import com.sap.ec.api.config.ConfigApi
import com.sap.ec.api.contact.ContactApi
import com.sap.ec.api.deeplink.DeepLinkApi
import com.sap.ec.api.embeddedmessaging.EmbeddedMessagingApi
import com.sap.ec.api.event.model.EngagementCloudEvent
import com.sap.ec.api.inapp.InAppApi
import com.sap.ec.api.push.PushApi
import com.sap.ec.api.recommendation.RecommendationApi
import com.sap.ec.api.setup.SetupApi
import com.sap.ec.di.EventFlowTypes
import com.sap.ec.di.SdkKoinIsolationContext
import com.sap.ec.di.SdkKoinIsolationContext.koin
import com.sap.ec.init.InitOrganizerApi
import com.sap.ec.tracking.TrackingApi
import com.sap.ec.util.runCatchingWithoutCancellation
import kotlinx.coroutines.flow.Flow
import org.koin.core.qualifier.named
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

@HiddenFromObjC
@OptIn(ExperimentalObjCRefinement::class)
object EngagementCloud {
    init {
        if (currentPlatform == KotlinPlatform.IOS || currentPlatform == KotlinPlatform.JS) {
            SdkKoinIsolationContext.init()
        }
    }

    internal fun initDI() {
        SdkKoinIsolationContext.init()
    }

    internal suspend fun runInitOrganizer() {
        return koin.get<InitOrganizerApi>().init()
    }

    suspend fun initialize(): Result<Unit> {
        return runCatchingWithoutCancellation {
            initDI()
            runInitOrganizer()
        }
    }

    /**
     * Provides access to the Setup API, which allows enabling and disabling the tracking in the SDK.
     */
    val setup: SetupApi
        get() = koin.get<SetupApi>()

    /**
     * Publishes a flow of SDK events that can be observed externally.
     * The following event types are available:
     * - [com.sap.ec.api.event.model.AppEvent] - represents events defined by
     * the SAP Engagement Cloud platform user.
     * - [BadgeCountEvent][com.sap.ec.api.event.model.BadgeCountEvent] - represents changes in the badge count.
     */
    val events: Flow<EngagementCloudEvent>
        get() = koin.get<Flow<EngagementCloudEvent>>(named(EventFlowTypes.Public))

    /**
     * Provides access to the Contact API, which allows managing the contact using the SDK.
     */
    val contact: ContactApi
        get() = koin.get<ContactApi>()

    /**
     * Provides access to the Push API, which handles push token management.
     */
    val push: PushApi
        get() = koin.get<PushApi>()

    /**
     * Provides access to the Event Tracking API, which allows tracking custom events.
     */
    val event: TrackingApi
        get() = koin.get<TrackingApi>()

    /**
     * Provides access to the In-App API, which allows pausing and resuming the in-app messaging functionality.
     */
    val inApp: InAppApi
        get() = koin.get<InAppApi>()

    /**
     * Provides access to the Config API, which allows retrieving, setting and modifying SDK configuration settings.
     */
    val config: ConfigApi
        get() = koin.get<ConfigApi>()

    /**
     * Provides access to the Deep Link API, which allows tracking deep link interactions.
     */
    val deepLink: DeepLinkApi
        get() = koin.get<DeepLinkApi>()

    /**
     * Provides access to the Embedded Messaging API, which allows access to EmbeddedMessaging state.
     */
    val embeddedMessaging: EmbeddedMessagingApi
        get() = koin.get<EmbeddedMessagingApi>()

    /**
     * Provides access to the Recommendation API, which allows access to Recommendation feature.
     */
    val recommendation: RecommendationApi
        get() = koin.get<RecommendationApi>()
}
