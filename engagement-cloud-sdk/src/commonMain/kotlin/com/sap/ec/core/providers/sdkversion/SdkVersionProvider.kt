package com.sap.ec.core.providers.sdkversion

import com.sap.ec.core.device.BuildConfig

internal class SdkVersionProvider : SdkVersionProviderApi {
    override fun provide(): String = BuildConfig.VERSION_NAME
}
