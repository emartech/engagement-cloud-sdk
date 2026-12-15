package com.sap.ec.core.url

private const val SCHEME_SEPARATOR = "://"
private const val DEFAULT_SCHEME = "https"
private val LEADING_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*$SCHEME_SEPARATOR")

internal fun String.toNormalizedServiceUrl(): String? {
    val collapsed = trim().collapseRepeatedSchemes()
    val withScheme =
        if (LEADING_SCHEME.containsMatchIn(collapsed)) {
            collapsed
        } else {
            "$DEFAULT_SCHEME$SCHEME_SEPARATOR$collapsed"
        }
    if (withScheme.substringAfter(SCHEME_SEPARATOR).trim('/').isBlank()) return null
    return withScheme.trimEnd('/')
}

private fun String.collapseRepeatedSchemes(): String {
    var result = this
    while (true) {
        val scheme = LEADING_SCHEME.find(result) ?: break
        val rest = result.substring(scheme.value.length)
        if (!LEADING_SCHEME.containsMatchIn(rest)) break
        result = rest
    }
    return result
}
