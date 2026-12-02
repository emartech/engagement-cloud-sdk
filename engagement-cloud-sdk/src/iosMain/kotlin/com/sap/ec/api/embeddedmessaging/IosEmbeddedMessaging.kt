package com.sap.ec.api.embeddedmessaging

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sap.ec.di.SdkKoinIsolationContext.koin
import com.sap.ec.mobileengage.embeddedmessaging.ui.item.CustomMessageItemViewModelApi
import com.sap.ec.mobileengage.embeddedmessaging.ui.list.EmbeddedMessagingCompactView
import com.sap.ec.mobileengage.embeddedmessaging.ui.list.EmbeddedMessagingView
import com.sap.ec.mobileengage.embeddedmessaging.ui.list.ListPageViewModelApi
import com.sap.ec.networking.clients.embedded.messaging.model.Category
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState
import platform.UIKit.UIViewController

class IosEmbeddedMessaging(private val embeddedMessaging: EmbeddedMessagingApi) :
    IosEmbeddedMessagingApi {
    override val categories: List<Category>
        get() = embeddedMessaging.categories

    override val isUnreadFilterActive: Boolean
        get() = embeddedMessaging.isUnreadFilterActive

    override val activeCategoryFilters: List<Category>
        get() = embeddedMessaging.activeCategoryFilters

    override fun filterUnreadOnly(filterUnreadOnly: Boolean) {
        embeddedMessaging.filterUnreadOnly(filterUnreadOnly)
    }

    override fun filterByCategories(categories: List<Category>) {
        embeddedMessaging.filterByCategories(categories)
    }

    override fun ViewController(
        showFilters: Boolean,
        customMessageItem: ((viewModel: CustomMessageItemViewModelApi, isSelected: Boolean) -> UIViewController)?
    ): UIViewController {
        return ComposeUIViewController {
            ClearFiltersOnNavigateAway()
            EmbeddedMessagingView(
                showFilters,
                customMessageItem = customMessageItem?.let { customItem ->
                    @Composable { viewModel: CustomMessageItemViewModelApi, isSelected: Boolean ->
                        mapUIViewControllerToCompose(customItem(viewModel, isSelected))
                    }
                })
        }
    }

    override fun CompactViewController(
        onNavigate: () -> Unit,
        customMessageItem: ((viewModel: CustomMessageItemViewModelApi, isSelected: Boolean) -> UIViewController)?
    ): UIViewController {
        return ComposeUIViewController {
            EmbeddedMessagingCompactView(
                onNavigate = onNavigate,
                customMessageItem = customMessageItem?.let { customItem ->
                    @Composable { viewModel: CustomMessageItemViewModelApi, isSelected: Boolean ->
                        mapUIViewControllerToCompose(customItem(viewModel, isSelected))
                    }
                }
            )
        }
    }

    @Composable
    private fun ClearFiltersOnNavigateAway(
        viewModel: ListPageViewModelApi = koin.get<ListPageViewModelApi>()
    ) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && !isAppInBackground()) {
                    viewModel.clearAllFilters()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    private fun isAppInBackground(): Boolean =
        UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateBackground

    @Composable
    private fun mapUIViewControllerToCompose(uiViewController: UIViewController) {
        UIKitView(
            factory = { uiViewController.view },
            modifier = Modifier.fillMaxSize()
        )
    }
}