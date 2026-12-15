package com.sap.ec.sample

import android.util.Log
import com.sap.ec.android.EngagementCloud
import com.sap.ec.api.config.AndroidEngagementCloudSDKConfig
import com.sap.ec.api.event.model.AppEvent
import com.sap.ec.api.event.model.BadgeCountEvent
import com.sap.ec.config.LinkContactData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

actual suspend fun enableTracking() {
    EngagementCloud.setup.enable(
        AndroidEngagementCloudSDKConfig("EMSE3-B4341"),
//        AndroidEngagementCloudSDKConfig("EMS7F-6F32D"), for appCode change test, staging AppCode
        onContactLinkingFailed = {
            LinkContactData.ContactFieldValueData("test1@test.com")
        },
    )
    CoroutineScope(Dispatchers.Default).launch {
        EngagementCloud.events.collect {
            when (it) {
                is AppEvent -> Log.i(
                    "Engagement Cloud SDK",
                    "Received AppEvent: ${it.name} with payload: ${it.payload}",
                )

                is BadgeCountEvent -> Log.i(
                    "Engagement Cloud SDK",
                    "Received BadgeCountEvent with method: ${it.method} and count: ${it.badgeCount}",
                )
            }
        }
    }
}
