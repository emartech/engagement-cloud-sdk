package com.sap.ec.sample.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sap.ec.mobileengage.inapp.view.InlineInAppView

@Composable
fun SdkTestScreen(viewModel: SdkTestScreenViewModel = getSdkTestScreenViewModel()) {
    val eventName by viewModel.eventName.collectAsState()
    val switchValue by viewModel.switchValue.collectAsState()
    val inlineInAppViewCount by viewModel.inlineInAppViewCount.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Hello Team SDK!")

        Button(onClick = { viewModel.initializeSdk() }) {
            Text("Init SDK")
        }

        Button(onClick = { viewModel.enableSdkAndLinkContact() }) {
            Text("enable SDK & link contact")
        }
        Button(onClick = { viewModel.linkContact() }) {
            Text("link contact (test@test.com)")
        }

        Button(onClick = { viewModel.unLinkContact() }) {
            Text("unlink contact")
        }

        Button(onClick = { viewModel.trackPushToken() }) {
            Text("track Push Token")
        }

        TextField(
            value = eventName,
            onValueChange = { viewModel.updateEventName(it) },
        )

        Button(onClick = { viewModel.trackCustomEvent() }) {
            Text("trackCustomEvent")
        }

        Button(onClick = { viewModel.trackNavigateEvent() }) {
            Text("trackNavigateEvent - only on web")
        }

        Switch(
            checked = switchValue,
            onCheckedChange = { viewModel.toggleInAppDnd(it) },
        )

        Text("InApp DND: $switchValue")

        Button(onClick = { viewModel.disableSdk() }) {
            Text("Disable tracking")
        }

        Button(onClick = { viewModel.addInlineInAppView() }) {
            Text("Add InlineInApp")
        }

        Button(onClick = { viewModel.changeAppCode() }) {
            Text("Change Appcode")
        }

        repeat(inlineInAppViewCount) { index ->
            InlineInAppView(
                viewId = "ia",
                onLoaded = {
                    println("Loaded")
                },
                onClose = { println("Closed") },
            )
        }
    }
}
