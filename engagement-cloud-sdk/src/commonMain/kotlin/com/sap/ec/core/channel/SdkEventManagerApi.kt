package com.sap.ec.core.channel

import com.sap.ec.InternalSdkApi

@InternalSdkApi
interface SdkEventManagerApi :
    SdkEventDistributorApi,
    SdkEventEmitterApi
