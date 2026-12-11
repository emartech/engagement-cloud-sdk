package com.sap.ec.api.deeplink

import io.ktor.http.Url

interface DeepLinkApi {

    fun track(link: Url): Result<Boolean>
    fun canTrack(url: Url): Boolean

}