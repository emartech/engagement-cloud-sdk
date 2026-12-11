package com.sap.ec.di

import com.sap.ec.api.contact.Contact
import com.sap.ec.api.contact.ContactApi
import com.sap.ec.api.contact.model.ContactCall
import com.sap.ec.api.contact.ContactEventFactory
import com.sap.ec.api.contact.ContactEventFactoryApi
import com.sap.ec.api.contact.ContactGatherer
import com.sap.ec.api.contact.ContactInstance
import com.sap.ec.api.contact.ContactInternal
import com.sap.ec.api.contact.LoggingContact
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.networking.clients.EventBasedClientApi
import com.sap.ec.networking.clients.contact.ContactClient
import com.sap.ec.networking.clients.contact.ContactTokenHandler
import com.sap.ec.networking.clients.contact.ContactTokenHandlerApi
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal object ContactInjection {
    val contactModules = module {
        single<ContactTokenHandlerApi> {
            ContactTokenHandler(
                requestContext = get(),
                sdkLogger = get { parametersOf(ContactTokenHandler::class.simpleName) }
            )
        }
        single<ContactEventFactoryApi> {
            ContactEventFactory(
                urlFactory = get(),
                sdkContext = get(),
                requestContext = get(),
                crypto = get(),
                uuidProvider = get(),
                timestampProvider = get()
            )
        }
        single<EventBasedClientApi>(named(EventBasedClientTypes.Contact)) {
            ContactClient(
                ecClient = get(named(NetworkClientTypes.EC)),
                clientExceptionHandler = get(),
                sdkEventManager = get(),
                urlFactory = get(),
                contactTokenHandler = get(),
                requestContext = get(),
                crypto = get(),
                ecSdkSession = get(),
                eventsDao = get(),
                json = get(),
                sdkLogger = get { parametersOf(ContactClient::class.simpleName) },
                sdkDispatcher = get(named(DispatcherTypes.Sdk)),
            )
        }
        single<ThreadSafePersistentStoreApi<ContactCall>>(named(ThreadSafePersistentStoreTypes.ContactCall)) {
            ThreadSafePersistentStore(
                id = PersistentStoreIds.CONTACT_CONTEXT_PERSISTENT_ID,
                storage = get(),
                itemSerializer = ContactCall.serializer()
            )
        }
        single<ContactInstance>(named(InstanceType.Logging)) {
            LoggingContact(
                logger = get { parametersOf(LoggingContact::class.simpleName) },
            )
        }
        single<ContactInstance>(named(InstanceType.Gatherer)) {
            ContactGatherer(
                sdkContext = get(),
                threadSafePersistentStore = get(named(ThreadSafePersistentStoreTypes.ContactCall)),
                sdkLogger = get { parametersOf(ContactGatherer::class.simpleName) },
            )
        }
        single<ContactInstance>(named(InstanceType.Internal)) {
            ContactInternal(
                sdkEventDistributor = get(),
                contactEventFactory = get(),
                threadSafePersistentStore = get(named(ThreadSafePersistentStoreTypes.ContactCall)),
                requestContext = get(),
                sdkLogger = get { parametersOf(ContactInternal::class.simpleName) }
            )
        }
        single<ContactApi> {
            Contact(
                loggingApi = get(named(InstanceType.Logging)),
                gathererApi = get(named(InstanceType.Gatherer)),
                internalApi = get(named(InstanceType.Internal)),
                sdkContext = get()
            )
        }
    }
}