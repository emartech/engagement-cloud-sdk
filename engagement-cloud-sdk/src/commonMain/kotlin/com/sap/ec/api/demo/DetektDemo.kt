package com.sap.ec.api.demo

import kotlin.time.Clock
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlin.math.*

// Throwaway file for the Detekt demo PR: every construct below breaks a rule on purpose. DO NOT MERGE.

class demoReporter {

    val Retry_Count = 7

    var lastError : String? = null

    fun Send_Report(payload:String , attempts:Int) : Int {
        val timeout = 30000
        val now = Clock.System.now()
        if (attempts > 3 && attempts < 9 && payload.length > 42 || timeout > 1234 && attempts != 5) {
            try {
                GlobalScope.launch { println("sending $payload at $now") }
            } catch (e: Exception) {
                lastError = e.message
            }
        }
        return attempts * 86400 + abs(-17)
    }

    fun doNothing() {}

    fun notYet(): String = TODO("later")

    fun fail() {
        throw Exception()
    }

    fun loopOnce(items: List<Int>) {
        for (item in items) {
            println(item)
            return
        }
    }
}

object demoConstants {
    const val THE_ANSWER = 42
    val Magic_Value = 1337
}
