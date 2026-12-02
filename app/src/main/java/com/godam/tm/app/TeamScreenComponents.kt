package com.godam.tm.app

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.godam.tm.R

@Composable
internal fun BrandHeader() {
    val title = remember {
        buildAnnotatedString {
            appendInlineContent("pocket-watch", "o")
            append("nTimeMate")
        }
    }
    val watch = InlineTextContent(Placeholder(0.87.em, 1.05.em, PlaceholderVerticalAlign.AboveBaseline)) {
        Image(painterResource(R.drawable.splash_watch), contentDescription = null,
            modifier = Modifier.fillMaxSize().padding(end = 2.dp))
    }
    val color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White
        else colorResource(R.color.launcher_green)
    Text(title, Modifier.padding(vertical = 12.dp), inlineContent = mapOf("pocket-watch" to watch),
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = color)
}

@Composable
internal fun StateRows(description: String, count: Int = 3) {
    Column(Modifier.fillMaxWidth().semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) {
                    Spacer(Modifier.fillMaxWidth(0.58f).height(12.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)))
                }
            }
        }
    }
}

@Composable
internal fun InlineProblem(message: String, action: String, retry: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
            Button(retry, Modifier.fillMaxWidth()) { Text(action) }
        }
    }
}

@Composable
internal fun rememberNetworkConnected(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    fun online() = manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    var connected by remember(manager) { mutableStateOf(online()) }
    DisposableEffect(manager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
            override fun onLost(network: Network) { connected = online() }
        }
        manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
        connected = online()
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    return connected
}

@Composable
internal fun OfflineNotice(message: String) {
    if (!rememberNetworkConnected()) {
        Surface(shape = MaterialTheme.shapes.small, color = colorResource(R.color.offline_surface)) {
            Text("오프라인 · $message", Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                color = colorResource(R.color.on_offline_surface), style = MaterialTheme.typography.labelMedium)
        }
    }
}
