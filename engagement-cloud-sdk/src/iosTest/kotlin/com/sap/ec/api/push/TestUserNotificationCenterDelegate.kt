
package com.sap.ec.api.push

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCClass
import objcnames.classes.Protocol
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.NSUInteger

@OptIn(ExperimentalForeignApi::class)
class TestUserNotificationCenterDelegate :
    NSObject(),
    UNUserNotificationCenterDelegateProtocol {
    override fun description(): String? = null

    @OptIn(BetaInteropApi::class)
    override fun `class`(): ObjCClass? = null

    override fun conformsToProtocol(aProtocol: Protocol?): Boolean = true

    override fun hash(): NSUInteger = 0u

    override fun isEqual(`object`: Any?): Boolean = true

    @OptIn(BetaInteropApi::class)
    override fun isKindOfClass(aClass: ObjCClass?): Boolean = true

    @OptIn(BetaInteropApi::class)
    override fun isMemberOfClass(aClass: ObjCClass?): Boolean = true

    override fun isProxy(): Boolean = true

    override fun performSelector(aSelector: COpaquePointer?, withObject: Any?): Any? = null

    override fun performSelector(aSelector: COpaquePointer?): Any? = null

    override fun performSelector(aSelector: COpaquePointer?, withObject: Any?, _withObject: Any?): Any? = null

    override fun respondsToSelector(aSelector: COpaquePointer?): Boolean = true

    @OptIn(BetaInteropApi::class)
    override fun superclass(): ObjCClass? = null
}
