package com.sap.ec.mobileengage.embeddedmessaging.ui.item

import com.sap.ec.networking.clients.embedded.messaging.model.Category
import io.ktor.http.Url

internal interface MessageItemViewModelApi : CustomMessageItemViewModelApi {
    val id: String
    val isExcludedLocally: Boolean
    val richContentUrl: Url?
    val isDeleted: Boolean
    val isRead: Boolean
    val trackingInfo: String
    fun hasRichContent(): Boolean
    suspend fun fetchImage(): ByteArray
    suspend fun handleDefaultAction()
    suspend fun tagMessageOpened(): Result<Unit>
    suspend fun tagMessageRead(): Result<Unit>
    suspend fun deleteMessage(): Result<Unit>
    fun copyAsExcludedLocally(): MessageItemViewModelApi
    fun copyAsOpenedLocally(): MessageItemViewModelApi
}


interface CustomMessageItemViewModelApi {
    val title: String
    val lead: String
    val imageUrl: String?
    val imageAltText: String?
    val receivedAt: Long
    val isNotOpened: Boolean
    val isPinned: Boolean
    val categories: List<Category>
}
