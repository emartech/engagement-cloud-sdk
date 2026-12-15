package com.sap.ec.core.providers

import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

internal class IosLanguageProvider : LanguageProviderApi {
    override fun provide(): String = NSLocale.preferredLanguages()[0] as String
}
