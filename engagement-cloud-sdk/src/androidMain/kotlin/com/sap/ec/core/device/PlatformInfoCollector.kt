package com.sap.ec.core.device

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Resources
import android.util.DisplayMetrics

internal class PlatformInfoCollector(private val context: Context) : PlatformInfoCollectorApi {

    override fun displayMetrics(): DisplayMetrics? = Resources.getSystem().displayMetrics

    override fun isDebugMode(): Boolean = 0 != context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE
}
